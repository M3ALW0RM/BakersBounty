package com.mcmodders.kithplants.bean;

import com.mcmodders.foodways.breeding.Looks;
import com.mcmodders.foodways.breeding.Strain;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

/**
 * Two copies of every trait of a bean, after Gregor Mendel: one from each parent, and a plant passes on either of them by
 * chance, for each trait anew. Which copy came from which parent makes no difference, so they are kept in order and beans
 * with the same genes stack.
 *
 * <ul>
 * <li>Shape and height: one copy hides the other. That of the wild bean hides any, so wild beans look alike and still carry
 * something.
 * <li>Color is five genes (Benji's idea). Two pick one of four gradients, and the wild copy hides the other. Three say how far
 * along it the bean is, and there both copies add up.
 * <li>Size and roots: neither hides the other, and the plant is in between.
 * <li>Four spots, each a gene for where it is and how big. The bigger one hides the other, and a spot hides none.
 * </ul>
 *
 * @param first  a number for each of the genes below. 0 is the wild one
 * @param second the other copies
 */
public record Genes(List<Integer> first, List<Integer> second) {

    private static final int SIZE = 0;
    private static final int SHAPE = 1;
    /** All five, as bits that are set where a copy is not the wild one. */
    private static final int COLOR = 2;
    private static final int HEIGHT = 3;
    private static final int ROOTS = 4;
    /** From here on. */
    private static final int SPOT = 5;
    private static final int COUNT = SPOT + BeanLooks.SPOTS;

    /** Shapes, the one that hides the others first. */
    private static final List<Integer> SHAPE_ORDER = List.of(0, 3, 1, 2);

    /** That a copy is passed on with a mistake, for each trait. */
    private static final float CHANGE_CHANCE = 0.01F;
    /** That a wild bean carries something else in one of its two copies, for each trait, and for each gene of the color. */
    private static final float CARRY_CHANCE = 0.3F;
    private static final float CARRY_COLOR_CHANCE = 0.15F;
    private static final float NO_SPOT_CHANCE = 0.3F;

    private static final Codec<List<Integer>> COPY_CODEC = ExtraCodecs.NON_NEGATIVE_INT.listOf(COUNT, COUNT);

    public static final Codec<Genes> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            COPY_CODEC.fieldOf("first").forGetter(Genes::first),
            COPY_CODEC.fieldOf("second").forGetter(Genes::second)
    ).apply(instance, Genes::new));

    private static final StreamCodec<ByteBuf, List<Integer>> COPY_STREAM_CODEC = ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(COUNT));

    public static final StreamCodec<ByteBuf, Genes> STREAM_CODEC = StreamCodec.composite(
            COPY_STREAM_CODEC, Genes::first,
            COPY_STREAM_CODEC, Genes::second,
            Genes::new);

    private static Genes of(List<Integer> one, List<Integer> other) {
        List<Integer> first = new ArrayList<>();
        List<Integer> second = new ArrayList<>();
        for (int gene = 0; gene < COUNT; gene++) {
            int a = one.get(gene);
            int b = other.get(gene);
            first.add(gene == COLOR ? a & b : Math.min(a, b));
            second.add(gene == COLOR ? a | b : Math.max(a, b));
        }
        return new Genes(List.copyOf(first), List.copyOf(second));
    }

    /** The same copies twice, so its offspring by itself is always like it. Only every other shade can be that pure. */
    static Genes pure(Strain strain) {
        Looks looks = strain.looks();
        List<Integer> copy = new ArrayList<>(List.of(BeanLooks.size(looks), BeanLooks.shape(looks), BeanLooks.colorCopy(looks, false),
                BeanLooks.TALLEST - BeanLooks.height(looks), BeanLooks.roots(strain)));
        for (int spot = 0; spot < BeanLooks.SPOTS; spot++) {
            copy.add(BeanLooks.spot(looks, spot));
        }
        List<Integer> other = new ArrayList<>(copy);
        other.set(COLOR, BeanLooks.colorCopy(looks, true));
        return of(copy, other);
    }

    // What shows

    private int hidingOne(int gene) {
        return Math.min(first.get(gene), second.get(gene));
    }

    /** From 0 to 2, and 1 only if the copies balance out. */
    private int inBetween(int gene) {
        int sum = first.get(gene) + second.get(gene);
        return sum < 2 ? 0 : sum == 2 ? 1 : 2;
    }

    Looks getLooks(String name) {
        int shape = SHAPE_ORDER.stream().filter(one -> first.get(SHAPE).equals(one) || second.get(SHAPE).equals(one)).findFirst().orElse(0);
        int[] spots = new int[BeanLooks.SPOTS];
        for (int spot = 0; spot < spots.length; spot++) {
            spots[spot] = Math.max(first.get(SPOT + spot), second.get(SPOT + spot));
        }
        return new Looks(inBetween(SIZE), shape, BeanLooks.mixColor(first.get(COLOR), second.get(COLOR)), hidingOne(HEIGHT), BeanLooks.pattern(spots), name);
    }

    int getRoots() {
        return inBetween(ROOTS);
    }

    // Passing them on

    /** The genes of a bean from these two, which can be the same plant. */
    static Genes cross(RandomSource random, Genes mother, Genes father) {
        return of(mother.passOn(random), father.passOn(random));
    }

    private List<Integer> passOn(RandomSource random) {
        List<Integer> copy = new ArrayList<>();
        for (int gene = 0; gene < COUNT; gene++) {
            int passed;
            if (gene == COLOR) {
                int fromFirst = random.nextInt(BeanLooks.COLOR_COPIES);
                passed = first.get(gene) & fromFirst | second.get(gene) & ~fromFirst;
            } else {
                passed = (random.nextBoolean() ? first : second).get(gene);
            }
            copy.add(random.nextFloat() < CHANGE_CHANCE ? change(random, gene, passed) : passed);
        }
        return copy;
    }

    private static int change(RandomSource random, int gene, int from) {
        return switch (gene) {
            case SIZE, HEIGHT, ROOTS -> from == 1 ? random.nextInt(2) * 2 : 1;
            case SHAPE -> (from + 1 + random.nextInt(BeanLooks.SHAPES.length - 1)) % BeanLooks.SHAPES.length;
            case COLOR -> from ^ 1 << random.nextInt(BeanLooks.COLOR_GENES);
            default -> BeanLooks.randomSpot(random);
        };
    }

    /** One that looks like the wild bean, apart from its own spots and a lighter or darker brown. Now and then it is medium, or its roots are. */
    static Genes wild(RandomSource random) {
        List<Integer> one = new ArrayList<>();
        List<Integer> other = new ArrayList<>();
        for (int gene = 0; gene < COUNT; gene++) {
            int carried = 0;
            if (gene == COLOR) {
                for (int bit = 0; bit < BeanLooks.COLOR_GENES; bit++) {
                    carried |= random.nextFloat() < CARRY_COLOR_CHANCE ? 1 << bit : 0;
                }
            } else if (gene >= SPOT) {
                carried = wildSpot(random);
            } else if (random.nextFloat() < CARRY_CHANCE) {
                carried = 1 + random.nextInt(gene == SHAPE ? BeanLooks.SHAPES.length - 1 : 2);
            }
            one.add(gene >= SPOT ? wildSpot(random) : 0);
            other.add(carried);
        }
        return of(one, other);
    }

    private static int wildSpot(RandomSource random) {
        return random.nextFloat() < NO_SPOT_CHANCE ? 0 : BeanLooks.randomSpot(random);
    }
}
