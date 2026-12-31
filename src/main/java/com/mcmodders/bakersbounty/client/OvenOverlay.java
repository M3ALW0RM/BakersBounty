package com.mcmodders.bakersbounty.client;

import com.mcmodders.bakersbounty.BakersBounty;
import com.mcmodders.bakersbounty.blockentities.StoneOvenBlockEntity;
import com.mcmodders.bakersbounty.blocks.StoneOvenBlock;
import com.mcmodders.bakersbounty.dough.DoughItem;
import com.mcmodders.foodways.Roastable;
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

/** Shows what the bread being looked at would be if it was taken out now, where held dough would go, or how the fire is. */
@EventBusSubscriber(modid = BakersBounty.MODID, value = Dist.CLIENT)
public class OvenOverlay {

    private static final float HOT = 0.95F;

    @SubscribeEvent
    public static void register(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR,
                ResourceLocation.fromNamespaceAndPath(BakersBounty.MODID, "oven"), OvenOverlay::render);
    }

    private static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (OverlayPanel.isAvailable(minecraft) && minecraft.hitResult instanceof BlockHitResult hit
                && minecraft.level.getBlockEntity(hit.getBlockPos()) instanceof StoneOvenBlockEntity oven
                && StoneOvenBlock.isInside(oven.getBlockState(), hit)) {
            OverlayPanel.drawBelow(graphics, getLines(oven, hit, minecraft.player.getMainHandItem()));
        }
    }

    private static List<Component> getLines(StoneOvenBlockEntity oven, BlockHitResult hit, ItemStack held) {
        List<Component> lines = new ArrayList<>();
        int spot = held.getItem() instanceof DoughItem || Roastable.is(held) ? oven.getSpotFor(held, hit.getLocation()) : -1;
        int loaf = oven.getLoafAt(hit.getLocation());
        if (spot >= 0) {
            lines.add(Component.translatable("overlay.bakersbounty.oven." + (held.getItem() instanceof DoughItem dough && dough.isBig() ? "whole_floor"
                    : StoneOvenBlockEntity.isByFire(spot) ? "near_fire" : "near_mouth")));
        } else if (loaf >= 0 && !held.is(StoneOvenBlockEntity.FUEL) && !StoneOvenBlockEntity.isLighter(held)) {
            lines.add(oven.getLoaf(loaf).getItem().getHoverName());
        } else {
            return List.of(getFire(oven));
        }
        if (!oven.isHotEnough()) {
            lines.add(getFire(oven).copy().withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    private static Component getFire(StoneOvenBlockEntity oven) {
        String state = oven.isLit() ? oven.getHeat() >= HOT ? "hot" : "heating" : oven.isHotEnough() ? "cooling" : "unlit";
        return Component.translatable("overlay.bakersbounty.oven." + state, oven.getFuel().size(), StoneOvenBlockEntity.MAX_FUEL);
    }
}
