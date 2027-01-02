package com.mcmodders.kithplants.client;

import com.mcmodders.foodways.client.OverlayPanel;
import com.mcmodders.kithplants.KithPlants;
import com.mcmodders.kithplants.bean.BeanBagItem;
import com.mcmodders.kithplants.bean.BeanBlockEntity;
import com.mcmodders.kithplants.bean.BeanItem;
import com.mcmodders.kithplants.bean.BeanPart;
import com.mcmodders.kithplants.bean.BeanPlantBlock;
import com.mcmodders.kithplants.bean.Pods;
import com.mcmodders.kithplants.bean.PollenFeatherItem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.ArrayList;
import java.util.List;

/** Shows how far a bean plant has climbed, how far the pods are on the block that the player aims at, and why beans can't be planted somewhere. */
@EventBusSubscriber(modid = KithPlants.MODID, value = Dist.CLIENT)
public class BeanOverlay {

    @SubscribeEvent
    public static void register(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, KithPlants.id("bean"), BeanOverlay::render);
    }

    private static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!OverlayPanel.isAvailable(minecraft) || !(minecraft.hitResult instanceof BlockHitResult hit)) {
            return;
        }
        BlockPos pos = hit.getBlockPos();
        ItemStack held = minecraft.player.getMainHandItem();
        List<Component> lines = new ArrayList<>();
        BeanBlockEntity plant = BeanPart.getPlant(minecraft.level, pos);
        if (plant == null) {
            Component problem = held.getItem() instanceof BeanItem ? BeanItem.getProblemPlanting(minecraft.level, pos, hit.getDirection(), held)
                    : held.getItem() instanceof BeanBagItem ? BeanBagItem.getProblemPlanting(minecraft.level, pos, hit.getDirection(), held) : null;
            if (problem != null) {
                OverlayPanel.drawBelow(graphics, List.of(problem));
            }
            return;
        }

        BlockState state = minecraft.level.getBlockState(pos);
        Pods pods = plant.getPods(state.getValue(BeanPart.SECTION));
        boolean open = state.getBlock() instanceof BeanPlantBlock && !state.getValue(BeanPlantBlock.ON_SAPLING);
        if (plant.isGrown() && !plant.isWithered() && plant.getHeight() < plant.getBredHeight()) {
            lines.add(open ? Component.translatable("overlay.kithplants.bean.no_post", plant.getBredHeight())
                    : Component.translatable("overlay.kithplants.bean.climbing", plant.getHeight(), plant.getBredHeight()));
        }
        int stage = lines.size();
        if (!pods.isEmpty()) {
            lines.add(Component.translatable("overlay.kithplants.bean." + (pods.isFlowering() ? "flowering"
                    : pods.stage() == Pods.YOUNG ? "young" : pods.isGreen() ? "green" : "dry")));
        }
        if (pods.canPick()) {
            lines.add(Component.translatable("overlay.kithplants.bean.pick", Component.keybind("key.use")).withStyle(ChatFormatting.GRAY));
        } else if (BeanPart.canPollinate(held, minecraft.level, pos, state)) {
            lines.add(Component.translatable("overlay.kithplants.bean." + (held.getItem() instanceof PollenFeatherItem ? "pollinate" : "take_pollen"),
                    Component.keybind("key.use")).withStyle(ChatFormatting.GRAY));
        } else if (BeanPlantBlock.canPutPost(held, minecraft.level, pos, state)) {
            lines.add(Component.translatable("overlay.kithplants.bean.put_post", Component.keybind("key.use")).withStyle(ChatFormatting.GRAY));
        }
        OverlayPanel.drawBelow(graphics, lines, pods.isGreen() ? stage : -1, pods.getDryness());
    }
}
