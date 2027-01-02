package com.mcmodders.foodways.client;

import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.meal.MealReading;
import com.mcmodders.foodways.meal.Meals;
import com.mcmodders.foodways.meal.SettingBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.ArrayList;
import java.util.List;

/** Draws food on the table, and shows what a meal would do before it starts. */
@EventBusSubscriber(modid = Foodways.MODID, value = Dist.CLIENT)
public class MealClient {

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(Foodways.SETTING_ENTITY.get(), SettingRenderer::new);
    }

    @SubscribeEvent
    public static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, Foodways.id("meal"), MealClient::render);
    }

    private static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (OverlayPanel.isAvailable(minecraft) && !FeastClient.isMarking(minecraft.player) && minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            OverlayPanel.draw(graphics, getLines(minecraft, hit));
        }
    }

    private static List<Component> getLines(Minecraft minecraft, BlockHitResult hit) {
        Level level = minecraft.level;
        SettingBlockEntity setting = level.getBlockEntity(hit.getBlockPos()) instanceof SettingBlockEntity found ? found : null;
        if (setting != null) {
            int spot = setting.getFoodNear(hit.getLocation());
            if (spot >= 0 && setting.canBite(spot)) {
                List<Component> lines = new ArrayList<>(List.of(setting.getFood(spot).getHoverName(), Component.translatable(
                        setting.getFood(spot).has(Foodways.SLICES) ? "overlay.foodways.meal.slices" : "overlay.foodways.meal.bites",
                        setting.getMaxBites(spot) - setting.getBites(spot), setting.getMaxBites(spot))));
                if (!setting.canFeed(minecraft.player, spot)) {
                    lines.add(Component.translatable(setting.isInMeal() ? "overlay.foodways.meal.snack" : "overlay.foodways.meal.full").withStyle(ChatFormatting.GRAY));
                }
                return lines;
            }
            if (spot >= 0) {
                List<Component> lines = new ArrayList<>();
                lines.add(setting.getFood(spot).getHoverName());
                lines.addAll(getPreview(minecraft, hit));
                return lines;
            }
        }
        return getPreview(minecraft, hit);
    }

    /** What the meal around here would do, if it can still be started. */
    private static List<Component> getPreview(Minecraft minecraft, BlockHitResult hit) {
        Level level = minecraft.level;
        ItemStack held = minecraft.player.getMainHandItem();
        BlockPos place = Meals.getPlaceFor(minecraft.player, held, hit);
        BlockPos pos = place != null ? place : hit.getBlockPos();
        if (place == null && !level.getBlockState(pos).is(Foodways.SETTING) && !Meals.isHost(level.getBlockState(pos))) {
            return List.of();
        }
        BlockPos host = Meals.findHost(level, pos);
        if (host == null || Meals.isInMeal(level, host) || place == null && StewClient.isAbove(level, pos, held)) {
            return List.of();
        }
        List<ItemStack> spread = new ArrayList<>();
        Meals.findSettings(level, host).forEach(near -> spread.addAll(near.getFoods()));
        if (place != null) {
            spread.add(held);
        }
        if (spread.isEmpty()) {
            return List.of();
        }
        boolean full = !minecraft.player.canEat(false);
        List<Component> lines = new ArrayList<>(Meals.preview(MealReading.of(spread, 1).withSnack(full)));
        if (full) {
            lines.add(Component.translatable("overlay.foodways.meal.full").withStyle(ChatFormatting.GRAY));
        }
        if (Meals.isCampfire(level.getBlockState(host))) {
            lines.add(Component.translatable("overlay.foodways.meal.campfire").withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }
}
