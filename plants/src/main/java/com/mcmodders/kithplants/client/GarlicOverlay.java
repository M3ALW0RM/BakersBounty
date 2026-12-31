package com.mcmodders.kithplants.client;

import com.mcmodders.foodways.breeding.Strain;
import com.mcmodders.foodways.client.OverlayPanel;
import com.mcmodders.kithplants.KithPlants;
import com.mcmodders.kithplants.garlic.GarlicBlockEntity;
import com.mcmodders.kithplants.garlic.GarlicLooks;
import com.mcmodders.kithplants.garlic.GarlicPlant;
import com.mcmodders.kithplants.garlic.GarlicPlantingItem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.ArrayList;
import java.util.List;

/** Shows when a scape can be cut, how far a garlic plant is once it is ripe, and what planting another one next to it does. */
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
            describe(lines, bed.get(spot), bed.getCloves(spot));
        }
        ItemStack held = minecraft.player.getMainHandItem();
        Strain strain = Strain.of(held);
        if (strain != null && held.getItem() instanceof GarlicPlantingItem) {
            int count = bed.count();
            lines.add(Component.translatable("overlay.kithplants.garlic.planted", count, GarlicBlockEntity.SPOTS));
            if (bed.hasRoom()) {
                int off = strain.suits().distance(bed.getClimate());
                lines.add(Component.translatable("overlay.kithplants.garlic.one_more", GarlicLooks.cloves(strain.looks(), off, count + 1, false, false)));
                lines.add(Component.translatable("overlay.kithplants.garlic.alone", GarlicLooks.cloves(strain.looks(), off, 1, false, false)).withStyle(ChatFormatting.GRAY));
            }
        }
        OverlayPanel.drawBelow(graphics, lines);
    }

    private static void describe(List<Component> lines, GarlicPlant plant, int cloves) {
        if (plant.isRipe()) {
            lines.add(describeRipe(plant, cloves));
        }
        if (plant.canCut()) {
            Component cut = Component.translatable("overlay.kithplants.garlic.scape", Component.keybind("key.sneak"), Component.keybind("key.use"));
            // Without numbers before it is ripe, which would tell what a plant from seed turned out to be
            if (plant.isRipe()) {
                lines.add(cut.copy().withStyle(ChatFormatting.GRAY));
            } else {
                lines.add(cut);
                lines.add(Component.translatable("overlay.kithplants.garlic.cut").withStyle(ChatFormatting.GRAY));
            }
        }
        if (plant.age() == GarlicPlant.WITHERED) {
            lines.add(Component.translatable("overlay.kithplants.garlic.next").withStyle(ChatFormatting.GRAY));
        } else if (plant.old()) {
            lines.add(Component.translatable("overlay.kithplants.garlic.old").withStyle(ChatFormatting.GRAY));
        }
    }

    private static Component describeRipe(GarlicPlant plant, int cloves) {
        if (plant.age() == GarlicPlant.WITHERED) {
            return plant.isCut() ? Component.translatable("overlay.kithplants.garlic.withered", cloves)
                    : Component.translatable("overlay.kithplants.garlic.withered_seed", GarlicPlant.SEEDS, cloves);
        }
        return switch (plant.isCut() ? GarlicPlant.RIPE : plant.age()) {
            case GarlicPlant.RIPE -> Component.translatable("overlay.kithplants.garlic.ripe", cloves);
            case GarlicPlant.IN_BUD -> Component.translatable("overlay.kithplants.garlic.bud", cloves);
            case GarlicPlant.IN_FLOWER -> Component.translatable("overlay.kithplants.garlic.flower", cloves);
            default -> Component.translatable("overlay.kithplants.garlic.seed", GarlicPlant.SEEDS, cloves);
        };
    }
}
