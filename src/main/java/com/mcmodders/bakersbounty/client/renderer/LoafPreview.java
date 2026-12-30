package com.mcmodders.bakersbounty.client.renderer;

import com.mcmodders.bakersbounty.blockentities.DoughBlockEntity;
import com.mcmodders.bakersbounty.dough.Bake;
import com.mcmodders.bakersbounty.dough.Rise;
import com.mcmodders.bakersbounty.dough.Scoring;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.Mth;

import javax.annotation.Nullable;

/** Draws the golden bread that dough on a block bakes into, tilted towards the player on a screen. */
public final class LoafPreview {

    private static final float HALF_WIDTH = 42;
    private static final float HALF_HEIGHT = 23;
    private static final float TILT = 55;

    private LoafPreview() {
    }

    /** It is shown risen even if the dough isn't yet, since the pattern is cut for how it will look then. */
    public static void render(GuiGraphics graphics, DoughBlockEntity dough, @Nullable Scoring scoring, int x, int y) {
        Breads.Look look = new Breads.Look(dough.getShape(), dough.getBlend(), !dough.isSmooth(), dough.getAdditions(),
                Math.max(dough.getRisen(), Rise.RISEN.getFrom()), scoring);
        Breads.Size size = look.getSize(1);
        float tilt = TILT * Mth.DEG_TO_RAD;
        float scale = Math.min(HALF_WIDTH / size.radiusX(), HALF_HEIGHT / (size.radiusZ() * Mth.sin(tilt) + size.height() / 2 * Mth.cos(tilt)));
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y, 100);
        pose.scale(scale, -scale, scale);
        pose.mulPose(Axis.XP.rotationDegrees(TILT));
        pose.translate(0, -size.height() / 2, 0);
        // Lit from the front, or the crust is too dark to see the pattern
        graphics.flush();
        Lighting.setupForEntityInInventory();
        Breads.renderLoaf(look, dough.getGrind(), Bake.GOLDEN.getTypical(), 0, pose, graphics.bufferSource(), LightTexture.FULL_BRIGHT);
        graphics.flush();
        Lighting.setupFor3DItems();
        pose.popPose();
    }
}
