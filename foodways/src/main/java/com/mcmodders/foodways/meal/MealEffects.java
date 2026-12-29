package com.mcmodders.foodways.meal;

import com.mcmodders.foodways.Foodways;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The effect of each kind of meal. Only a meal gives these: food on its own just feeds. */
public final class MealEffects {

    private static final int TICKS_PER_MINUTE = 60 * 20;
    private static final int HEAL_INTERVAL = 200;

    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, Foodways.MODID);

    /** No freezing, and half a heart back every 10 seconds, however hungry. */
    public static final DeferredHolder<MobEffect, MobEffect> HOT_SUPPER = EFFECTS.register("hot_supper", () -> new MealEffect(0xE8853A) {
        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            return true;
        }

        @Override
        public boolean applyEffectTick(LivingEntity entity, int amplifier) {
            entity.setTicksFrozen(0);
            if (entity.tickCount % HEAL_INTERVAL == 0 && entity.getHealth() < entity.getMaxHealth()) {
                entity.heal(1);
            }
            return true;
        }
    });

    /** Hunger drains at half speed (see PlayerMixin). */
    public static final DeferredHolder<MobEffect, MobEffect> COLD_MEAL = EFFECTS.register("cold_meal", () -> new MealEffect(0x8FBF5A));

    private MealEffects() {
    }

    /** Gives the effect of this meal in place of any other kind. It never shortens the same kind. */
    public static void give(LivingEntity eater, MealReading meal) {
        if (meal.minutes() == 0) {
            return;
        }
        for (MealKind kind : MealKind.values()) {
            if (kind != meal.kind()) {
                eater.removeEffect(kind.getEffect());
            }
        }
        eater.addEffect(new MobEffectInstance(meal.kind().getEffect(), meal.minutes() * TICKS_PER_MINUTE, 0, false, false, true));
    }

    private static class MealEffect extends MobEffect {
        MealEffect(int color) {
            super(MobEffectCategory.BENEFICIAL, color);
        }
    }
}
