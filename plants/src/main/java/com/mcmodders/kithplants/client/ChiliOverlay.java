package com.mcmodders.kithplants.client;

import com.mcmodders.foodways.client.OverlayPanel;
import com.mcmodders.kithplants.KithPlants;
import com.mcmodders.kithplants.chili.ChiliBlock;
import com.mcmodders.kithplants.chili.ChiliBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.ArrayList;
import java.util.List;

/** Shows how often a plant can still be picked, and when its chilies can be picked green. How well it does is there to be seen on the plant itself. */
@EventBusSubscriber(modid = KithPlants.MODID, value = Dist.CLIENT)
public class ChiliOverlay {

    @SubscribeEvent
    public static void register(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, KithPlants.id("chili"), ChiliOverlay::render);
    }

    private static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!OverlayPanel.isAvailable(minecraft) || !(minecraft.hitResult instanceof BlockHitResult hit)) {
            return;
        }
        BlockState state = minecraft.level.getBlockState(hit.getBlockPos());
        if (state.is(KithPlants.CHILI_PLANT.get()) && state.getValue(ChiliBlock.AGE) >= ChiliBlock.BUDDING
                && minecraft.level.getBlockEntity(ChiliBlock.getRoot(hit.getBlockPos(), state)) instanceof ChiliBlockEntity plant) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("overlay.kithplants.harvests", plant.getHarvests() - plant.getPicked(), plant.getHarvests()));
            if (state.getValue(ChiliBlock.AGE) == ChiliBlock.GREEN) {
                lines.add(Component.translatable("overlay.kithplants.green", Component.keybind("key.sneak"), Component.keybind("key.use"))
                        .withStyle(ChatFormatting.GRAY));
            }
            OverlayPanel.drawBelow(graphics, lines);
        }
    }
}
