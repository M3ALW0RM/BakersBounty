package com.mcmodders.foodways.meal;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;

import java.util.function.Supplier;

/** The kinds of meal, each with its own effect. */
public enum MealKind {
    /** Something on the table is hot. */
    HOT_SUPPER(() -> MealEffects.HOT_SUPPER),
    COLD_MEAL(() -> MealEffects.COLD_MEAL);

    private final Supplier<Holder<MobEffect>> effect;

    MealKind(Supplier<Holder<MobEffect>> effect) {
        this.effect = effect;
    }

    public Holder<MobEffect> getEffect() {
        return effect.get();
    }

    public Component getName() {
        return getEffect().value().getDisplayName();
    }

    /** What the effect does, in a few words. */
    public Component getDescription() {
        return Component.translatable(getEffect().value().getDescriptionId() + ".description");
    }

    public int getColor() {
        return getEffect().value().getColor();
    }
}
