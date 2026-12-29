package com.mcmodders.foodways.mixin;

import com.mcmodders.foodways.Comforts;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Player.class)
public class PlayerMixin {

    /** Heartiness. There is no event for hunger draining. */
    @ModifyVariable(method = "causeFoodExhaustion", at = @At("HEAD"), argsOnly = true)
    private float foodways$drainSlower(float exhaustion) {
        return ((Player) (Object) this).hasEffect(Comforts.HEARTINESS) ? exhaustion / 2 : exhaustion;
    }
}
