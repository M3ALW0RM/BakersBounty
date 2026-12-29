package com.mcmodders.bakersbounty.client;

import com.mcmodders.bakersbounty.BakersBounty;
import com.mcmodders.bakersbounty.blockentities.DoughBlockEntity;
import com.mcmodders.bakersbounty.dough.DoughTraits;
import com.mcmodders.foodways.Dish;
import com.mcmodders.foodways.DishText;
import com.mcmodders.foodways.FoodIngredient;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.ArrayList;
import java.util.List;

/**
 * Shows above the crosshair how the dough being looked at would taste and feed, with the held ingredient in it.
 * That way the result is known before anything is used up.
 */
@EventBusSubscriber(modid = BakersBounty.MODID, value = Dist.CLIENT)
public class DoughOverlay {

    // Clear of the dough itself, and of the messages above the hotbar
    private static final int ABOVE_CROSSHAIR = 22;
    private static final int LINE_HEIGHT = 10;
    private static final int PADDING = 3;
    private static final int BACKGROUND = 0x90100C08;

    @SubscribeEvent
    public static void register(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR,
                ResourceLocation.fromNamespaceAndPath(BakersBounty.MODID, "dough"), DoughOverlay::render);
    }

    private static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.hideGui || minecraft.screen != null || minecraft.player == null || minecraft.player.isSpectator()
                || !(minecraft.hitResult instanceof BlockHitResult hit)
                || !(minecraft.level.getBlockEntity(hit.getBlockPos()) instanceof DoughBlockEntity dough) || dough.getKneads() > 0) {
            return;
        }

        List<Component> lines = getLines(dough, minecraft.player.getMainHandItem());
        if (lines.isEmpty()) {
            return;
        }
        int width = lines.stream().mapToInt(minecraft.font::width).max().orElse(0);
        int x = graphics.guiWidth() / 2;
        int y = graphics.guiHeight() / 2 - ABOVE_CROSSHAIR - lines.size() * LINE_HEIGHT;
        graphics.fill(x - width / 2 - PADDING, y - PADDING, x + width / 2 + PADDING, y + lines.size() * LINE_HEIGHT + PADDING - 1, BACKGROUND);
        for (Component line : lines) {
            graphics.drawCenteredString(minecraft.font, line, x, y, 0xFFFFFFFF);
            y += LINE_HEIGHT;
        }
    }

    private static List<Component> getLines(DoughBlockEntity dough, ItemStack held) {
        List<Component> lines = new ArrayList<>();
        Dish dish = dough.getDish();
        if (DoughBlockEntity.isAddition(held) && !dough.hasAddition(held.getItem())) {
            Component problem = dough.getProblemAdding(Minecraft.getInstance().player, held);
            if (problem != null) {
                lines.add(problem.copy().withStyle(ChatFormatting.RED));
            } else {
                int count = FoodIngredient.get(held.getItem()).countFor(dough.getBalls());
                lines.add(Component.translatable("overlay.bakersbounty.dough.add", count, held.getHoverName()));
                dish = dough.getDishWith(held.getItem());
            }
        }
        if (dish != null) {
            lines.add(DishText.describe(dish));
            lines.add(Component.translatable("overlay.bakersbounty.dough.hunger", DoughTraits.getAddedHunger(dish)).withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }
}
