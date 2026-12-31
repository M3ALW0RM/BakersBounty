package com.mcmodders.kithplants.thyme;

import com.mcmodders.foodways.breeding.Looks;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Optional;

/**
 * One of the four sides of a thyme bush, which is trimmed by itself. Trimmed lightly, only its full length, it branches
 * and gives more the next time. Left alone, it turns into bare wood with leaves at the tips, and only cutting it all the
 * way back brings it round. It never dies.
 *
 * @param length  from 0, cut back to stubs
 * @param bushy   how often it branched, up to {@link #MOST_BUSHY}
 * @param neglect how long it has stood at its full length
 * @param odd     what the odd branch on it is like, if it has one
 */
public record ThymeSide(int length, int bushy, int neglect, Optional<Looks> odd) {

    public static final int LONGEST = 3;
    public static final int MOST_BUSHY = 2;
    /** The shortest that is left when trimming, so that only cutting back takes it all. */
    public static final int SHORTEST_TRIMMED = 1;

    /** From here on it shows, but a trim still helps. */
    private static final int THINNING = 4;
    private static final int WOODY = 8;

    /** A cutting. */
    static final ThymeSide NEW = new ThymeSide(SHORTEST_TRIMMED, 0, 0, Optional.empty());
    private static final ThymeSide STUBS = new ThymeSide(0, 0, 0, Optional.empty());

    public static final Codec<ThymeSide> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(0, LONGEST).fieldOf("length").forGetter(ThymeSide::length),
            Codec.intRange(0, MOST_BUSHY).optionalFieldOf("bushy", 0).forGetter(ThymeSide::bushy),
            Codec.intRange(0, WOODY).optionalFieldOf("neglect", 0).forGetter(ThymeSide::neglect),
            Looks.CODEC.optionalFieldOf("odd").forGetter(ThymeSide::odd)
    ).apply(instance, ThymeSide::new));

    /** Nobody has ever trimmed it. */
    static ThymeSide wild(int length, int wood) {
        return new ThymeSide(length, 0, length == LONGEST ? wood * THINNING : 0, Optional.empty());
    }

    /** 0 while it is green, 1 while it thins out, 2 when it is bare wood. */
    public int wood() {
        return neglect / THINNING;
    }

    boolean isWoody() {
        return neglect >= WOODY;
    }

    ThymeSide grow() {
        return new ThymeSide(length + 1, bushy, neglect, odd);
    }

    ThymeSide withOdd(Looks looks) {
        return new ThymeSide(length, bushy, neglect, Optional.of(looks));
    }

    /** Another while at its full length. */
    ThymeSide age() {
        int older = Math.min(neglect + 1, WOODY);
        return new ThymeSide(length, older == WOODY ? 0 : older == THINNING ? Math.max(bushy - 1, 0) : bushy, older, odd);
    }

    // Trimming

    public boolean canTrim() {
        return length > SHORTEST_TRIMMED;
    }

    /** Sprigs from one trim, besides the odd branch. */
    int trimmings(int longest) {
        return length == longest ? 1 + bushy : 1;
    }

    ThymeSide trim(int longest, int mostBushy) {
        if (isWoody()) {
            return new ThymeSide(length - 1, 0, neglect, Optional.empty());
        }
        int branched = length == longest ? Math.min(bushy + 1, mostBushy) : Math.max(bushy - 1, 0);
        return new ThymeSide(length - 1, branched, 0, Optional.empty());
    }

    /** Sprigs from all of it, besides the odd branch. */
    int sprigs() {
        return canTrim() ? length - SHORTEST_TRIMMED + bushy : 0;
    }

    ThymeSide cutBack() {
        return STUBS;
    }
}
