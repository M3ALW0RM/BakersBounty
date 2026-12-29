package com.mcmodders.foodways.mixin;

import com.mcmodders.foodways.playtest.PlaytestEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public class ServerPlayerMixin {

    /** For the playtest log. There is no event for text above the hotbar. */
    @Inject(method = "sendSystemMessage(Lnet/minecraft/network/chat/Component;Z)V", at = @At("HEAD"))
    private void foodways$recordMessage(Component message, boolean aboveHotbar, CallbackInfo info) {
        if (aboveHotbar) {
            PlaytestEvents.onMessage((ServerPlayer) (Object) this, message);
        }
    }
}
