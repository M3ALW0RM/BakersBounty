package com.mcmodders.kithplants.client;

import com.mcmodders.foodways.client.OverlayPanel;
import com.mcmodders.kithplants.KithPlants;
import com.mcmodders.kithplants.tree.Branch;
import com.mcmodders.kithplants.tree.TreeBlockEntity;
import com.mcmodders.kithplants.tree.TreeItem;
import com.mcmodders.kithplants.tree.TreeLooks;
import com.mcmodders.kithplants.tree.TreePart;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.Tags;

import java.util.ArrayList;
import java.util.List;

/**
 * Shows what a branch is, how far its fruit is and what can be done to it. How strong the trunk is can be seen, and what
 * that means for the fruit is for players to find out (Benji's call).
 */
@EventBusSubscriber(modid = KithPlants.MODID, value = Dist.CLIENT)
public class TreeOverlay {

    @SubscribeEvent
    public static void register(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, KithPlants.id("tree"), TreeOverlay::render);
    }

    private static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!OverlayPanel.isAvailable(minecraft) || !(minecraft.hitResult instanceof BlockHitResult hit)) {
            return;
        }
        TreePart.Found found = TreePart.find(minecraft.level, hit.getBlockPos());
        if (found == null) {
            return;
        }
        List<Component> lines = new ArrayList<>();
        Branch branch = found.tree().getBranch(found.branch());
        if (branch != null) {
            describe(lines, found.tree(), found.branch(), branch, minecraft.player.getMainHandItem());
        } else if (found.tree().hasRipe()) {
            lines.add(Component.translatable("overlay.kithplants.tree.shake", Component.keybind("key.attack"), Component.keybind("key.use")));
        }
        OverlayPanel.drawBelow(graphics, lines);
    }

    private static void describe(List<Component> lines, TreeBlockEntity tree, int slot, Branch branch, ItemStack held) {
        Component use = Component.keybind("key.use");
        if (branch.isStub()) {
            lines.add(held.getItem() instanceof TreeItem.Cutting ? Component.translatable("overlay.kithplants.tree.graft", use)
                    : Component.translatable("overlay.kithplants.tree.stub"));
            return;
        }
        // What is in the hand does nothing here, and this says why
        if (held.getItem() instanceof TreeItem.Cutting) {
            lines.add(Component.translatable("overlay.kithplants.tree.needs_stub"));
        } else if (!branch.isGrown()) {
            lines.add(Component.translatable(held.is(Tags.Items.TOOLS_SHEAR) ? "overlay.kithplants.tree.young" : "overlay.kithplants.tree.growing"));
        } else {
            lines.add(switch (branch.fruit()) {
                case Branch.BARE -> Component.translatable("overlay.kithplants.tree.bare");
                case Branch.IN_FLOWER -> Component.translatable("overlay.kithplants.tree.flower");
                case Branch.UNRIPE -> Component.translatable("overlay.kithplants.tree.unripe");
                default -> Component.translatable("overlay.kithplants.tree.ripe", use);
            });
        }
        // Not before the tree has borne, as with everything else that would tell what it became
        if (tree.canCut(slot) && held.is(Tags.Items.TOOLS_SHEAR)) {
            lines.clear();
            lines.add(Component.translatable("overlay.kithplants.tree.cut", use));
        }
        if (branch.isGrown() && tree.isProven(slot)) {
            String name = branch.strain().looks().name();
            Component kind = name.isEmpty() ? Component.translatable("tree.kithplants.kind." + branch.kind().key()) : Component.literal(name);
            lines.add(Component.translatable("overlay.kithplants.tree.variety", kind, TreeLooks.describe(branch.kind(), branch.strain().looks()))
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
