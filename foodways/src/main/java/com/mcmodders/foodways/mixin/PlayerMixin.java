package com.mcmodders.foodways.mixin;

import com.mcmodders.foodways.meal.MealEffects;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Player.class)
public class PlayerMixin {

    /** The effect of a cold meal. There is no event for hunger draining. */
    @ModifyVariable(method = "causeFoodExhaustion", at = @At("HEAD"), argsOnly = true)
    private float foodways$drainSlower(float exhaustion) {
        return ((Player) (Object) this).hasEffect(MealEffects.COLD_MEAL) ? exhaustion / 2 : exhaustion;
    }
}
