package com.mcmodders.kithplants.client;

import com.mcmodders.foodways.client.OverlayPanel;
import com.mcmodders.kithplants.KithPlants;
import com.mcmodders.kithplants.garlic.GarlicBlockEntity;
import com.mcmodders.kithplants.garlic.GarlicPlant;
import com.mcmodders.kithplants.garlic.GarlicPlantingItem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.ArrayList;
import java.util.List;

/**
 * Shows when a scape can be cut, how far a garlic plant is once it is ripe, and how many share the block. What follows
 * from that, such as how many cloves there are in the bulb, is for players to find out (Benji's call).
 */
@EventBusSubscriber(modid = KithPlants.MODID, value = Dist.CLIENT)
public class GarlicOverlay {

    @SubscribeEvent
    public static void register(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, KithPlants.id("garlic"), GarlicOverlay::render);
    }

    private static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!OverlayPanel.isAvailable(minecraft) || !(minecraft.hitResult instanceof BlockHitResult hit)) {
            return;
        }
        // Between the plants, the player aims at the soil
        BlockPos pos = hit.getBlockPos();
        boolean atSoil = hit.getDirection() == Direction.UP && !minecraft.level.getBlockState(pos).is(KithPlants.GARLIC_PLANT);
        if (!(minecraft.level.getBlockEntity(atSoil ? pos.above() : pos) instanceof GarlicBlockEntity bed)) {
            return;
        }
        List<Component> lines = new ArrayList<>();
        int spot = atSoil ? -1 : bed.getAimed(hit.getLocation());
        if (spot >= 0) {
            describe(lines, bed.get(spot));
        }
        if (minecraft.player.getMainHandItem().getItem() instanceof GarlicPlantingItem) {
            lines.add(Component.translatable("overlay.kithplants.garlic.planted", bed.count(), GarlicBlockEntity.SPOTS));
        }
        OverlayPanel.drawBelow(graphics, lines);
    }

    private static void describe(List<Component> lines, GarlicPlant plant) {
        if (plant.isRipe()) {
            lines.add(Component.translatable("overlay.kithplants.garlic." + getStage(plant)));
        }
        if (plant.canCut()) {
            MutableComponent cut = Component.translatable("overlay.kithplants.garlic.scape", Component.keybind("key.sneak"), Component.keybind("key.use"));
            lines.add(plant.isRipe() ? cut.withStyle(ChatFormatting.GRAY) : cut);
        }
    }

    private static String getStage(GarlicPlant plant) {
        if (plant.age() == GarlicPlant.WITHERED) {
            return "withered";
        }
        return switch (plant.isCut() ? GarlicPlant.RIPE : plant.age()) {
            case GarlicPlant.RIPE -> "ripe";
            case GarlicPlant.IN_BUD -> "bud";
            case GarlicPlant.IN_FLOWER -> "flower";
            default -> "seed";
        };
    }
}
