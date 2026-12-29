package com.mcmodders.bakersbounty.client.renderer;

import com.mcmodders.bakersbounty.blockentities.StarterBlockEntity;
import com.mcmodders.bakersbounty.dough.Grind;
import com.mcmodders.bakersbounty.dough.Starter;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;

/** Draws the bowl and what is in it. The livelier the starter, the more it bubbles. */
public class StarterRenderer implements BlockEntityRenderer<StarterBlockEntity> {

    private static final float BOTTOM = 0.03F;
    private static final float RIM = 0.2F;
    private static final float INSIDE = 0.145F;
    private static final int MIXED_COLOR = 0xFFE2D9C2;
    private static final int LIVELY_COLOR = 0xFFFFF0CC;
    /** The thin gray water on top of a starter without flour. */
    private static final int QUIET_COLOR = 0xFFA79F8C;
    private static final int MAX_BUBBLES = 12;
    private static final float BUBBLE_TICKS = 45;

    public StarterRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(StarterBlockEntity bowl, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Boxes boxes = new Boxes(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS)), light);
        pose.pushPose();
        pose.translate(0.5F, 0, 0.5F);
        boxes.sprite = Boxes.sprite(ResourceLocation.withDefaultNamespace("block/spruce_planks"));
        boxes.round(0.12F, 0, BOTTOM);
        boxes.round(0.17F, BOTTOM, 0.07F);
        boxes.ring(0.205F, INSIDE, 0.07F, RIM);

        Starter starter = bowl.getStarter();
        if (starter == null) {
            boxes.sprite = Boxes.sprite(ResourceLocation.withDefaultNamespace("block/water_still"));
            boxes.color = FastColor.ARGB32.lerp(0.4F,
                    0xFF000000 | BiomeColors.getAverageWaterColor(bowl.getLevel(), bowl.getBlockPos()), Boxes.WHITE);
            fill(boxes, 0.1F + 0.07F * bowl.getWater());
        } else {
            boxes.sprite = Boxes.sprite(Grind.GRITTY, "dough_smooth");
            boolean quiet = starter.getStage() == Starter.Stage.QUIET;
            float lively = bowl.getLiveliness();
            float surface = starter.catching() > 0 ? 0.14F : quiet ? 0.125F : 0.13F + 0.055F * starter.getFullness();
            boxes.color = quiet ? QUIET_COLOR : FastColor.ARGB32.lerp(lively, MIXED_COLOR, LIVELY_COLOR);
            fill(boxes, surface);
            boxes.color = LIVELY_COLOR;
            float time = (bowl.getLevel().getGameTime() % 24000) + partialTick;
            for (int i = 0; i < Math.round(lively * MAX_BUBBLES); i++) {
                bubble(boxes, i, time / BUBBLE_TICKS + Boxes.random(i), surface);
            }
        }
        boxes.color = Boxes.WHITE;
        pose.popPose();
    }

    private static void fill(Boxes boxes, float surface) {
        boxes.box(-INSIDE, 0.07F, -INSIDE, INSIDE, surface, INSIDE);
    }

    /** Swells up, pops and comes back somewhere else. */
    private static void bubble(Boxes boxes, int number, float turns, float surface) {
        int seed = number * 31 + Mth.floor(turns) % 100;
        float size = Mth.lerp(Mth.sqrt(Mth.frac(turns)), 0.004F, 0.014F + 0.014F * Boxes.random(seed));
        float x = (Boxes.random(seed + 7) - 0.5F) * 2 * (INSIDE - size);
        float z = (Boxes.random(seed + 13) - 0.5F) * 2 * (INSIDE - size);
        boxes.box(x - size, surface - 0.01F, z - size, x + size, surface + size * 0.8F, z + size);
    }
}
