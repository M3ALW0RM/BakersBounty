package com.mcmodders.bakersbounty.client;

import com.mcmodders.bakersbounty.BakersBounty;
import com.mcmodders.bakersbounty.client.screen.ShapingWheelScreen;
import com.mcmodders.bakersbounty.dough.DoughItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** Opens the shaping wheel once use has been held on dough for a moment. */
@EventBusSubscriber(modid = BakersBounty.MODID, value = Dist.CLIENT)
public class ShapingWheelOpener {

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.gameMode == null || minecraft.screen != null
                || !player.isUsingItem() || !(player.getUseItem().getItem() instanceof DoughItem)
                || player.getTicksUsingItem() < DoughItem.HOLD_TICKS) {
            return;
        }

        InteractionHand hand = player.getUsedItemHand();
        // Stop using the dough, or the player stays slowed down while the wheel is open
        minecraft.gameMode.releaseUsingItem(player);
        minecraft.setScreen(new ShapingWheelScreen(hand));
    }

    /** The crosshair would show through the middle of the wheel. */
    @SubscribeEvent
    public static void onRenderGuiLayer(RenderGuiLayerEvent.Pre event) {
        if (event.getName().equals(VanillaGuiLayers.CROSSHAIR) && Minecraft.getInstance().screen instanceof ShapingWheelScreen) {
            event.setCanceled(true);
        }
    }
}
