package com.mcmodders.kithplants.bean;

import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.breeding.Climate;
import com.mcmodders.foodways.breeding.Looks;
import com.mcmodders.foodways.breeding.Strain;
import com.mcmodders.kithplants.KithPlants;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/**
 * All that is in a bean, and in the plant that grows from it. Nothing changes as it is planted: what a bean will be is
 * settled when a flower is pollinated, and every bean from that flower is the same (Benji's rule).
 *
 * @param name by its breeder, or empty
 */
public record Bean(Genes genes, Climate suits, String name) {

    private static final int MAX_NAME_LENGTH = 50;
    /** The climate doesn't depend on these, see {@link Strain#vary}. */
    private static final Looks.Kinds ONLY_CLIMATE = new Looks.Kinds(1, 1, 1, 1, 1);

    public static final Codec<Bean> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Genes.CODEC.fieldOf("genes").forGetter(Bean::genes),
            Climate.CODEC.fieldOf("suits").forGetter(Bean::suits),
            Codec.string(0, MAX_NAME_LENGTH).optionalFieldOf("name", "").forGetter(Bean::name)
    ).apply(instance, Bean::new));

    public static final StreamCodec<ByteBuf, Bean> STREAM_CODEC = StreamCodec.composite(
            Genes.STREAM_CODEC, Bean::genes,
            Climate.STREAM_CODEC, Bean::suits,
            ByteBufCodecs.stringUtf8(MAX_NAME_LENGTH), Bean::name,
            Bean::new);

    /** One that hides nothing. */
    public static Bean pure(Strain strain) {
        return new Bean(Genes.pure(strain), strain.suits(), strain.looks().name());
    }

    static Bean wild(RandomSource random) {
        return new Bean(Genes.wild(random), BeanLooks.WILD.suits(), "");
    }

    public static Bean of(ItemStack beans) {
        Strain strain = BeanLooks.of(beans);
        Genes genes = beans.get(KithPlants.GENES);
        return genes == null ? pure(strain) : new Bean(genes, strain.suits(), strain.looks().name());
    }

    /** What shows of it, for everything that only asks for that. */
    public Strain strain() {
        return new Strain(suits, genes.getLooks(name), genes.getRoots());
    }

    /**
     * What a flower makes of pollen from another plant, or from its own. The climate has no second copy: warmth and moisture
     * come from either parent, and then it can take a step toward the place, as with other plants.
     */
    static Bean cross(RandomSource random, Bean mother, Bean father, Climate here) {
        Climate mixed = new Climate((random.nextBoolean() ? mother : father).suits.warmth(), (random.nextBoolean() ? mother : father).suits.moisture());
        Bean child = new Bean(Genes.cross(random, mother.genes, father.genes),
                new Strain(mixed, Looks.WILD).vary(random, here, ONLY_CLIMATE).suits(), mother.name);
        // Only the same variety keeps the name
        return mother.name.equals(father.name) && child.strain().equals(mother.strain()) ? child : new Bean(child.genes, child.suits, "");
    }
}
