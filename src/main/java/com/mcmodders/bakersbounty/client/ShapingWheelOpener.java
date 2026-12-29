package com.mcmodders.bakersbounty.client;

import com.mcmodders.bakersbounty.BakersBounty;
import com.mcmodders.bakersbounty.blockentities.DoughBlockEntity;
import com.mcmodders.bakersbounty.client.screen.ShapingTarget;
import com.mcmodders.bakersbounty.client.screen.ShapingWheelScreen;
import com.mcmodders.bakersbounty.dough.DoughItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import javax.annotation.Nullable;

/** Opens the shaping wheel once use has been held for a moment, on dough in the hand or on a block. */
@EventBusSubscriber(modid = BakersBounty.MODID, value = Dist.CLIENT)
public class ShapingWheelOpener {

    /** How long use has been held with empty hands on the same dough on a block. */
    private static int ticksHeldOnBlock;
    @Nullable
    private static BlockPos heldOn;

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.gameMode == null || minecraft.screen != null) {
            ticksHeldOnBlock = 0;
            return;
        }

        if (player.isUsingItem() && player.getUseItem().getItem() instanceof DoughItem) {
            if (player.getTicksUsingItem() >= DoughItem.HOLD_TICKS) {
                InteractionHand hand = player.getUsedItemHand();
                // Stop using the dough, or the player stays slowed down while the wheel is open
                minecraft.gameMode.releaseUsingItem(player);
                open(minecraft, new ShapingTarget.InHand(player, hand));
            }
            return;
        }

        BlockPos pos = minecraft.options.keyUse.isDown() ? findShapeableDough(minecraft) : null;
        if (pos == null || !pos.equals(heldOn)) {
            ticksHeldOnBlock = 0;
            heldOn = pos;
        }
        if (pos != null && ++ticksHeldOnBlock > DoughItem.HOLD_TICKS) {
            open(minecraft, new ShapingTarget.OnBlock(player, pos));
        }
    }

    private static void open(Minecraft minecraft, ShapingTarget target) {
        // A message above the hotbar would show through the wheel
        minecraft.gui.setOverlayMessage(Component.empty(), false);
        minecraft.setScreen(new ShapingWheelScreen(target));
    }

    /** Holding use repeats it. On dough that can be shaped only the first press should knead. */
    @SubscribeEvent
    public static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
        if (event.isUseItem() && ticksHeldOnBlock > 0 && findShapeableDough(Minecraft.getInstance()) != null) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    /** The dough on a block that the player is looking at with an empty hand, if it can be shaped. */
    @Nullable
    private static BlockPos findShapeableDough(Minecraft minecraft) {
        return minecraft.player != null && minecraft.player.getMainHandItem().isEmpty()
                && minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && minecraft.level.getBlockEntity(hit.getBlockPos()) instanceof DoughBlockEntity dough && dough.canShape()
                ? hit.getBlockPos() : null;
    }

    /** The crosshair would show through the middle of the wheel. */
    @SubscribeEvent
    public static void onRenderGuiLayer(RenderGuiLayerEvent.Pre event) {
        if (event.getName().equals(VanillaGuiLayers.CROSSHAIR) && Minecraft.getInstance().screen instanceof ShapingWheelScreen) {
            event.setCanceled(true);
        }
    }
}
