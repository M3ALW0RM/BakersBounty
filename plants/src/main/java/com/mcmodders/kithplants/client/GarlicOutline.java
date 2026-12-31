package com.mcmodders.kithplants.client;

import com.mcmodders.kithplants.KithPlants;
import com.mcmodders.kithplants.garlic.GarlicBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;

/** Outlines the one garlic plant that would be pulled up, not all of those in the block. */
@EventBusSubscriber(modid = KithPlants.MODID, value = Dist.CLIENT)
public class GarlicOutline {

    /** As opaque as Minecraft's own. */
    private static final float ALPHA = 0.4F;

    @SubscribeEvent
    public static void onHighlight(RenderHighlightEvent.Block event) {
        BlockPos pos = event.getTarget().getBlockPos();
        if (!(Minecraft.getInstance().level.getBlockEntity(pos) instanceof GarlicBlockEntity bed)) {
            return;
        }
        int spot = bed.getAimed(event.getTarget().getLocation());
        if (spot >= 0) {
            Vec3 camera = event.getCamera().getPosition();
            LevelRenderer.renderLineBox(event.getPoseStack(), event.getMultiBufferSource().getBuffer(RenderType.lines()),
                    bed.getBox(spot).move(pos).move(camera.reverse()), 0, 0, 0, ALPHA);
            event.setCanceled(true);
        }
    }
}
