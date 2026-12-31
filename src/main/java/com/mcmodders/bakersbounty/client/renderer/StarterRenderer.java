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
    /** The hollow that a bubble leaves behind. */
    private static final int HOLLOW_COLOR = 0xFFC9B98F;
    /** Each bubble has a spot of its own, so that they never run into each other. In the order in which they appear. */
    private static final int[] SPOTS = {4, 0, 5, 6, 2, 7, 3, 8, 1};
    private static final int SPOTS_ACROSS = 3;
    private static final float SPOT = INSIDE / SPOTS_ACROSS;
    private static final int MIN_GROW_TICKS = 160;
    private static final int MORE_GROW_TICKS = 160;
    private static final int POP_TICKS = 10;
    private static final int REST_TICKS = 30;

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
            float time = (bowl.getLevel().getGameTime() % 24000) + partialTick;
            float bubbles = lively * SPOTS.length;
            for (int i = 0; i < bubbles; i++) {
                // The newest one starts out small, so that none appears out of nowhere
                bubble(boxes, i, time, surface, Math.min(bubbles - i, 1));
            }
        }
        boxes.color = Boxes.WHITE;
        pose.popPose();
    }

    private static void fill(Boxes boxes, float surface) {
        boxes.box(-INSIDE, 0.07F, -INSIDE, INSIDE, surface, INSIDE);
    }

    /** Swells up slowly, pops, and after a moment another one of a different size comes up nearby. */
    private static void bubble(Boxes boxes, int number, float time, float surface, float scale) {
        float growTicks = MIN_GROW_TICKS + MORE_GROW_TICKS * Boxes.random(number + 50);
        float allTicks = growTicks + POP_TICKS + REST_TICKS;
        float turns = time / allTicks + Boxes.random(number);
        float age = Mth.frac(turns) * allTicks;
        if (age >= growTicks + POP_TICKS) {
            return;
        }
        int seed = number * 31 + Mth.floor(turns) % 100;
        // More small ones than big ones
        float size = Mth.lerp(Mth.square(Boxes.random(seed)), 0.45F, 0.95F) * SPOT * scale;
        int spot = SPOTS[number];
        float x = middleOf(spot % SPOTS_ACROSS) + (Boxes.random(seed + 7) * 2 - 1) * (SPOT - size);
        float z = middleOf(spot / SPOTS_ACROSS) + (Boxes.random(seed + 13) * 2 - 1) * (SPOT - size);
        boxes.pose.pushPose();
        boxes.pose.translate(x, surface, z);
        if (age < growTicks) {
            dome(boxes, size, age / growTicks);
        } else {
            burst(boxes, size, (age - growTicks) / POP_TICKS, seed);
        }
        boxes.pose.popPose();
    }

    private static float middleOf(int spot) {
        return (2 * spot + 1) * SPOT - INSIDE;
    }

    /** Starts as a flat bump and gets rounder as it fills up. */
    private static void dome(Boxes boxes, float fullSize, float grown) {
        float size = fullSize * Mth.lerp(grown, 0.15F, 1);
        float height = size * Mth.lerp(grown, 0.4F, 1.1F);
        boxes.color = LIVELY_COLOR;
        boxes.round(size, -0.01F, height * 0.65F);
        boxes.color = Boxes.WHITE;
        boxes.round(size * 0.68F, 0, height);
    }

    /** The skin tears open into a rim around a hollow, which sinks back while a few drops fly off. */
    private static void burst(Boxes boxes, float size, float done, int seed) {
        float rim = size * Mth.lerp(done, 1, 1.15F);
        boxes.color = HOLLOW_COLOR;
        boxes.round(rim * 0.75F, 0, 0.001F);
        boxes.color = LIVELY_COLOR;
        boxes.ring(rim, rim * 0.6F, 0, Mth.lerp(done, size * 0.5F, 0.002F));
        boxes.color = Boxes.WHITE;
        for (int i = 0; i < 3; i++) {
            float angle = Mth.TWO_PI * (i + Boxes.random(seed + i)) / 3;
            float x = Mth.cos(angle) * rim * done;
            float z = Mth.sin(angle) * rim * done;
            float y = size * (0.9F + 3 * done * (1 - done) - 0.9F * done);
            float drop = 0.005F * (1 - 0.5F * done);
            boxes.box(x - drop, y - drop, z - drop, x + drop, y + drop, z + drop);
        }
    }
}
