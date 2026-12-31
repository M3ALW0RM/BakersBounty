package com.mcmodders.kithplants.client;

import com.mcmodders.foodways.client.OverlayPanel;
import com.mcmodders.kithplants.KithPlants;
import com.mcmodders.kithplants.thyme.ThymeBlockEntity;
import com.mcmodders.kithplants.thyme.ThymeBunchBlock;
import com.mcmodders.kithplants.thyme.ThymeBunchBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.ArrayList;
import java.util.List;

/**
 * Shows how to trim a thyme bush, and whether a bunch is dry. What trimming does to the bush, what turns it woody and
 * that a branch is odd is for players to find out (Benji's call).
 */
@EventBusSubscriber(modid = KithPlants.MODID, value = Dist.CLIENT)
public class ThymeOverlay {

    @SubscribeEvent
    public static void register(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, KithPlants.id("thyme"), ThymeOverlay::render);
    }

    private static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!OverlayPanel.isAvailable(minecraft) || !(minecraft.hitResult instanceof BlockHitResult hit)) {
            return;
        }
        List<Component> lines = new ArrayList<>();
        BlockEntity aimed = minecraft.level.getBlockEntity(hit.getBlockPos());
        if (aimed instanceof ThymeBunchBlockEntity bunch) {
            lines.add(Component.translatable(bunch.getBlockState().getValue(ThymeBunchBlock.DRY) ? "overlay.kithplants.thyme.dry" : "overlay.kithplants.thyme.drying"));
        } else if (aimed instanceof ThymeBlockEntity bush) {
            if (bush.get(bush.getAimed(hit.getLocation())).canTrim()) {
                lines.add(Component.translatable("overlay.kithplants.thyme.trim", Component.keybind("key.use")));
            }
            if (bush.canCutBack()) {
                lines.add(Component.translatable("overlay.kithplants.thyme.cut_back", Component.keybind("key.sneak"), Component.keybind("key.use"))
                        .withStyle(ChatFormatting.GRAY));
            }
        }
        OverlayPanel.drawBelow(graphics, lines);
    }
}
