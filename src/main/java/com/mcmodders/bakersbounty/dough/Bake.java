package com.mcmodders.bakersbounty.dough;

import com.mcmodders.foodways.Foodways;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/**
 * How far bread is baked, which is also its color. None is better: a meal counts them as different foods. How far
 * something is baked is measured in the time it takes to turn golden, so 1 is golden.
 */
public enum Bake {
    SOFT(0.6F, 0.8F, 0x58FFF2CF),
    /** Plain bread, as from a campfire. */
    GOLDEN(1, 1.25F, 0),
    CRUSTY(1.6F, 1.9F, 0x78602A0C);

    /** From here on it doesn't change any more. Nothing burns. */
    public static final float DONE = 2;

    private final float from;
    private final float typical;
    private final int tint;

    Bake(float from, float typical, int tint) {
        this.from = from;
        this.typical = typical;
        this.tint = tint;
    }

    /** Where it starts. Anything less than soft is still dough. */
    public float getFrom() {
        return from;
    }

    /** Somewhere in the middle, for bread that is no longer in the oven. */
    public float getTypical() {
        return typical;
    }

    /** The color laid over the icon, as ARGB. */
    public int getTint() {
        return tint;
    }

    public static boolean isDough(float baked) {
        return baked < SOFT.from;
    }

    public static Bake at(float baked) {
        return baked >= CRUSTY.from ? CRUSTY : baked >= GOLDEN.from ? GOLDEN : SOFT;
    }

    public static Bake of(ItemStack bread) {
        String variety = bread.get(Foodways.VARIETY);
        return SOFT.key().equals(variety) ? SOFT : CRUSTY.key().equals(variety) ? CRUSTY : GOLDEN;
    }

    public ItemStack applyTo(ItemStack bread) {
        if (this == GOLDEN) {
            bread.remove(Foodways.VARIETY);
        } else {
            bread.set(Foodways.VARIETY, key());
        }
        return bread;
    }

    /** Adds this to the name of the bread. */
    public Component describe(Component name) {
        return this == GOLDEN ? name : Component.translatable("bake.bakersbounty." + key(), name);
    }

    private String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
