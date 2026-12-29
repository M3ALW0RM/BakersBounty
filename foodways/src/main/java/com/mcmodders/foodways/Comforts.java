package com.mcmodders.foodways;

import com.mcmodders.foodways.mixin.MobEffectInstanceAccessor;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

/** The effects of eating flavored food, one for each flavor. Better food makes them last longer, never stronger. */
@EventBusSubscriber(modid = Foodways.MODID)
public final class Comforts {

    /** How many a player can have. */
    private static final int MAX_ACTIVE = 2;

    private static final int WARMTH_INTERVAL = 20;
    /** Extra ticks a harmful effect loses each interval, which makes it pass half again as fast. */
    private static final int WARMTH_SHORTENS = 10;
    private static final int RICHNESS_INTERVAL = 200;

    static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, Foodways.MODID);

    /** Sweet: moves and mines a little faster. */
    public static final DeferredHolder<MobEffect, MobEffect> VITALITY = register("vitality", () -> new Comfort(Flavor.SWEET)
            .addAttributeModifier(Attributes.MOVEMENT_SPEED, Foodways.id("comfort.vitality"), 0.1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
            .addAttributeModifier(Attributes.BLOCK_BREAK_SPEED, Foodways.id("comfort.vitality"), 0.1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    /** Salty: hunger drains at half speed (see PlayerMixin). */
    public static final DeferredHolder<MobEffect, MobEffect> HEARTINESS = register("heartiness", () -> new Comfort(Flavor.SALTY));

    /** Sour: harder to knock back, and falls hurt less. */
    public static final DeferredHolder<MobEffect, MobEffect> FERMENT = register("ferment", () -> new Comfort(Flavor.SOUR)
            .addAttributeModifier(Attributes.KNOCKBACK_RESISTANCE, Foodways.id("comfort.ferment"), 0.3, AttributeModifier.Operation.ADD_VALUE)
            .addAttributeModifier(Attributes.FALL_DAMAGE_MULTIPLIER, Foodways.id("comfort.ferment"), -0.3, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    /** Spicy: no freezing, and harmful effects pass sooner. */
    public static final DeferredHolder<MobEffect, MobEffect> WARMTH = register("warmth", () -> new Comfort(Flavor.SPICY) {
        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            return true;
        }

        @Override
        public boolean applyEffectTick(LivingEntity entity, int amplifier) {
            entity.setTicksFrozen(0);
            if (entity.tickCount % WARMTH_INTERVAL == 0) {
                shortenHarmfulEffects(entity);
            }
            return true;
        }
    });

    /** Bitter: heals slowly, however hungry. */
    public static final DeferredHolder<MobEffect, MobEffect> RICHNESS = register("richness", () -> new Comfort(Flavor.BITTER) {
        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            return duration % RICHNESS_INTERVAL == 0;
        }

        @Override
        public boolean applyEffectTick(LivingEntity entity, int amplifier) {
            if (entity.getHealth() < entity.getMaxHealth()) {
                entity.heal(1);
            }
            return true;
        }
    });

    private Comforts() {
    }

    private static DeferredHolder<MobEffect, MobEffect> register(String name, Supplier<MobEffect> effect) {
        return EFFECTS.register(name, effect);
    }

    private static class Comfort extends MobEffect {
        Comfort(Flavor flavor) {
            super(MobEffectCategory.BENEFICIAL, flavor.getColor());
        }
    }

    private static void shortenHarmfulEffects(LivingEntity entity) {
        for (MobEffectInstance effect : entity.getActiveEffects()) {
            if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL
                    && !effect.isInfiniteDuration() && effect.getDuration() > WARMTH_SHORTENS) {
                ((MobEffectInstanceAccessor) effect).foodways$setDuration(effect.getDuration() - WARMTH_SHORTENS);
                if (entity instanceof ServerPlayer player) {
                    player.connection.send(new ClientboundUpdateMobEffectPacket(player.getId(), effect, false));
                }
            }
        }
    }

    @SubscribeEvent
    public static void onFinishEating(LivingEntityUseItemEvent.Finish event) {
        Dish dish = event.getItem().get(Foodways.DISH);
        if (dish != null && !event.getEntity().level().isClientSide) {
            give(event.getEntity(), dish);
        }
    }

    /** Gives the comforts of this dish. One that already lasts longer is left alone. */
    public static void give(LivingEntity eater, Dish dish) {
        Dish.Reading reading = dish.read();
        List<Flavor> fresh = reading.comforting();
        for (Flavor flavor : fresh) {
            eater.addEffect(new MobEffectInstance(flavor.getComfort(), reading.minutes() * 60 * 20, 0, false, false, true));
        }

        // When that makes too many, the ones closest to running out give way
        List<Holder<MobEffect>> others = Arrays.stream(Flavor.values())
                .filter(flavor -> !fresh.contains(flavor))
                .map(Flavor::getComfort)
                .filter(eater::hasEffect)
                .sorted(Comparator.comparingInt(effect -> eater.getEffect(effect).getDuration()))
                .toList();
        if (!fresh.isEmpty()) {
            others.stream().limit(Math.max(0, fresh.size() + others.size() - MAX_ACTIVE)).forEach(eater::removeEffect);
        }
    }
}
