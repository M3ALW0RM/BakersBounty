package com.mcmodders.bakersbounty.client;

import com.mcmodders.bakersbounty.BakersBounty;
import com.mcmodders.bakersbounty.blockentities.StarterBlockEntity;
import com.mcmodders.foodways.client.OverlayPanel;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.List;

/** Shows how the starter in a bowl is doing. */
@EventBusSubscriber(modid = BakersBounty.MODID, value = Dist.CLIENT)
public class StarterOverlay {

    @SubscribeEvent
    public static void register(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR,
                ResourceLocation.fromNamespaceAndPath(BakersBounty.MODID, "starter"), StarterOverlay::render);
    }

    private static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (OverlayPanel.isAvailable(minecraft) && minecraft.hitResult instanceof BlockHitResult hit
                && minecraft.level.getBlockEntity(hit.getBlockPos()) instanceof StarterBlockEntity bowl) {
            OverlayPanel.drawBelow(graphics, List.of(bowl.describe()));
        }
    }
}
