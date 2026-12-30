package com.mcmodders.kithplants.chili;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

/**
 * How a chili plant is put together: a base, one to three fruiting sections, and a top. Each section has up to two
 * stems with a chili on each. The model draws exactly this and picking gives exactly this, so what you see is what you get.
 *
 * @param stems the fruit stems on each section, from the ground up
 */
public record ChiliShape(List<Integer> stems) {

    /** Heights in pixels. The tallest plant comes to two blocks, and one with a single section to one. */
    public static final int BASE_HEIGHT = 4;
    public static final int SECTION_HEIGHT = 8;
    public static final int TOP_HEIGHT = 4;

    /** Without room for a second block. */
    private static final int SECTIONS_IN_ONE_BLOCK = 1;
    private static final int MAX_STEMS = 2;

    // By how many steps the climate is off
    private static final int[] SECTIONS = {3, 3, 3, 2, 2, 1};
    private static final int[] CHILIES = {6, 5, 4, 3, 2, 1};

    // How often it can be picked before it withers
    private static final int[] HARVESTS = {6, 5, 4, 3, 2, 2};

    /** The worst a plant can do. Being further off makes no difference. */
    public static final int WORST = CHILIES.length - 1;

    /**
     * @param tall whether it has the block above
     * @param off  how many steps the climate is off from what the plant likes
     * @param seed the same number for the same plant, so that it doesn't rearrange itself
     */
    public static ChiliShape of(int age, boolean tall, int off, long seed) {
        int[] stems = new int[SECTIONS[Mth.clamp(off, 0, WORST)]];
        // The lowest section always has one, in case it is the only one there is room for
        stems[0] = 1;
        RandomSource random = RandomSource.create(seed);
        for (int left = CHILIES[Mth.clamp(off, 0, WORST)] - 1; left > 0; ) {
            int section = random.nextInt(stems.length);
            if (stems[section] < MAX_STEMS) {
                stems[section]++;
                left--;
            }
        }
        int grown = Math.min(Math.min(age, stems.length), tall ? stems.length : SECTIONS_IN_ONE_BLOCK);
        List<Integer> shown = new ArrayList<>();
        for (int i = 0; i < grown; i++) {
            shown.add(age >= ChiliBlock.BUDDING ? stems[i] : 0);
        }
        return new ChiliShape(List.copyOf(shown));
    }

    public static int harvests(int off) {
        return HARVESTS[Mth.clamp(off, 0, WORST)];
    }

    /** Whether a plant this far off grows into a second block at this age. */
    static boolean wantsSecondBlock(int age, int off) {
        return of(age, true, off, 0).stems.size() > SECTIONS_IN_ONE_BLOCK;
    }

    public int chilies() {
        return stems.stream().mapToInt(Integer::intValue).sum();
    }

    public int sectionBottom(int section) {
        return BASE_HEIGHT + section * SECTION_HEIGHT;
    }

    public int topBottom() {
        return sectionBottom(stems.size());
    }

    public int height() {
        return topBottom() + TOP_HEIGHT;
    }
}
