package com.mcmodders.kithplants.client;

import com.mcmodders.kithplants.KithPlants;
import com.mcmodders.kithplants.Spots;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;

/** Outlines only what a player aims at: one garlic plant of those in the block, or one side of a thyme bush. */
@EventBusSubscriber(modid = KithPlants.MODID, value = Dist.CLIENT)
public class SpotOutline {

    /** As opaque as Minecraft's own. */
    private static final float ALPHA = 0.4F;

    @SubscribeEvent
    public static void onHighlight(RenderHighlightEvent.Block event) {
        BlockPos pos = event.getTarget().getBlockPos();
        if (!(Minecraft.getInstance().level.getBlockEntity(pos) instanceof Spots spots)) {
            return;
        }
        int spot = spots.getAimed(event.getTarget().getLocation());
        if (spot >= 0) {
            Vec3 camera = event.getCamera().getPosition();
            LevelRenderer.renderLineBox(event.getPoseStack(), event.getMultiBufferSource().getBuffer(RenderType.lines()),
                    spots.getBox(spot).move(pos).move(camera.reverse()), 0, 0, 0, ALPHA);
            event.setCanceled(true);
        }
    }
}
