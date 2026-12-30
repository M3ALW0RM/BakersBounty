package com.mcmodders.bakersbounty.dough;

import com.mcmodders.bakersbounty.items.BreadItem;
import com.mcmodders.bakersbounty.registry.ModDataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.Locale;

/**
 * How far dough with starter in it has risen. How much is measured in the time its grain takes to rise fully, so 1 is risen.
 * None is worse: each makes a different bread, and all of them feed the same.
 */
public enum Rise {
    /** Baked before it had risen. Only a loaf shows it. Flatbread like this is just flatbread. */
    DENSE(0, 4, 0, 0),
    RISEN(1, 8, 4, 6),
    /** Left so long that it spread out flat and turned sour. */
    TANGY(3, 6, 0, 0);

    /** How many times faster it rises near a warm oven. */
    public static final int WARM_SPEED = 3;

    /** A long loaf is cut into this many times as many slices as a round one. They are smaller, so it feeds the same. */
    private static final float LONG_LOAF_SLICES = 1.5F;

    private final int from;
    private final int loafSlices;
    private final int smallSlices;
    private final int bigSlices;

    Rise(int from, int loafSlices, int smallSlices, int bigSlices) {
        this.from = from;
        this.loafSlices = loafSlices;
        this.smallSlices = smallSlices;
        this.bigSlices = bigSlices;
    }

    public int getFrom() {
        return from;
    }

    /** Where this starts, as it is kept on items. */
    public int getPercent() {
        return from * 100;
    }

    /**
     * How many slices bread is cut into at a meal, or 0 if it is eaten in bites like any other food.
     *
     * @param lift how well its grain climbs (see Grain), which only matters for a loaf
     */
    public int getSlices(DoughShape shape, boolean big, float lift) {
        return switch (shape) {
            case LOAF -> Math.round(loafSlices * lift);
            case LONG_LOAF -> Math.round(loafSlices * LONG_LOAF_SLICES * lift);
            case BUN -> 0;
            default -> big ? bigSlices : smallSlices;
        };
    }

    public static Rise at(float risen) {
        return risen >= TANGY.from ? TANGY : risen >= RISEN.from ? RISEN : DENSE;
    }

    /** What this dough or bread is, or null if there is no starter in it. */
    @Nullable
    public static Rise of(ItemStack stack) {
        Integer percent = stack.get(ModDataComponents.RISEN.get());
        return percent == null ? null : at(percent / 100F);
    }

    public static boolean hasStarter(ItemStack stack) {
        return stack.has(ModDataComponents.RISEN.get());
    }

    /** For dough that is picked up. In steps, so that pieces left for about as long still stack. */
    public static int toPercent(float risen) {
        return risen < 1 ? (int) (risen * 4) * 25 : Math.min((int) risen, TANGY.from) * 100;
    }

    /** What makes a meal count this bread as a different one, or nothing for bread that is as flat as without starter. */
    public String getVariety() {
        return this == DENSE ? "" : name().toLowerCase(Locale.ROOT);
    }

    /** Adds this to the name of dough or bread. Loaves always have starter in them, so there only the unusual is named. */
    static Component describe(ItemStack stack, Component name) {
        Rise rise = of(stack);
        if (rise == null) {
            return name;
        }
        boolean bread = stack.getItem() instanceof BreadItem;
        boolean loaf = stack.getItem() instanceof BreadItem item ? item.getShape().isLoaf()
                : stack.getItem() instanceof DoughItem dough && dough.getShape().isLoaf();
        String key = switch (rise) {
            case TANGY -> "tangy";
            case RISEN -> !bread ? "risen" : loaf ? null : "puffy";
            case DENSE -> loaf ? bread ? "dense" : null : "with_starter";
        };
        return key == null ? name : Component.translatable("rise.bakersbounty." + key, name);
    }
}
