package com.mcmodders.bakersbounty.client;

import com.mcmodders.bakersbounty.BakersBounty;
import com.mcmodders.bakersbounty.blockentities.DoughBlockEntity;
import com.mcmodders.bakersbounty.dough.DoughTraits;
import com.mcmodders.foodways.Dish;
import com.mcmodders.foodways.DishText;
import com.mcmodders.foodways.FoodIngredient;
import com.mcmodders.foodways.client.OverlayPanel;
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

    @SubscribeEvent
    public static void register(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR,
                ResourceLocation.fromNamespaceAndPath(BakersBounty.MODID, "dough"), DoughOverlay::render);
    }

    private static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!OverlayPanel.isAvailable(minecraft)
                || !(minecraft.hitResult instanceof BlockHitResult hit)
                || !(minecraft.level.getBlockEntity(hit.getBlockPos()) instanceof DoughBlockEntity dough) || dough.getKneads() > 0) {
            return;
        }

        OverlayPanel.draw(graphics, getLines(dough, minecraft.player.getMainHandItem()));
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
