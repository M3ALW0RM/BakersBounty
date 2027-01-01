package com.mcmodders.bakersbounty.client.renderer;

import com.mcmodders.foodways.client.IngredientColors;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.mcmodders.bakersbounty.blockentities.QuernBlockEntity;
import com.mcmodders.bakersbounty.blocks.QuernBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.model.data.ModelData;

public class QuernBlockEntityRenderer implements BlockEntityRenderer<QuernBlockEntity> {

    private static final ResourceLocation MILLSTONE_TOP_RL =
            ResourceLocation.fromNamespaceAndPath("bakersbounty", "block/quern_millstone_top");

    // The hole through the top stone, in pixels: how high it starts and ends, and half its width
    private static final float HOLE_BOTTOM = 5;
    private static final float HOLE_TOP = 8;
    private static final float HOLE = 2;
    /** How high a full load heaps above the stone. */
    private static final float HEAP = 0.9F;
    private static final int GRAINS_PER_LAYER = 14;

    private final BlockRenderDispatcher blockRenderer;

    public QuernBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        this.blockRenderer = context.getBlockRenderDispatcher();
    }

    @Override
    public void render(QuernBlockEntity blockEntity, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {

        Direction facing = blockEntity.getBlockState().getValue(QuernBlock.FACING);

        if (blockEntity.hasMillstone()) {
            renderMillstoneTop(blockEntity, facing, partialTick, poseStack, buffer, packedLight, packedOverlay);
        }
    }

    private void renderMillstoneTop(QuernBlockEntity blockEntity, Direction facing, float partialTick,
                                    PoseStack poseStack, MultiBufferSource buffer,
                                    int packedLight, int packedOverlay) {
        BakedModel millstoneModel = Minecraft.getInstance().getModelManager()
                .getModel(ModelResourceLocation.standalone(MILLSTONE_TOP_RL));

        // Blockstates turn models clockwise and the pose stack turns them counterclockwise
        float facingAngle = 180f - facing.toYRot();

        // Once around per click
        float spinAngle = blockEntity.getTurn(partialTick) * 360f;

        // The millstone body center in model space is at (x=8, z=10) pixels = (0.5, 0.625) in block coords.
        // To rotate around that point we: rotate to face, then offset 0.125 along the (now-facing) Z axis
        // to reach the stone center, spin, then translate back to block origin.
        // Matrix: T(0.5,0,0.5) * R(facing) * T(0,0,0.125) * R(spin) * T(-0.5,0,-0.625)
        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(facingAngle));
        poseStack.translate(0.0, 0.0, 0.125);
        poseStack.mulPose(Axis.YP.rotationDegrees(spinAngle));

        // The hole is in the middle of the stone, so the seeds turn with it
        float seeds = blockEntity.getSeedsLeft(partialTick);
        if (seeds > 0) {
            renderSeeds(blockEntity.getInputItem(), seeds / QuernBlockEntity.CAPACITY, poseStack, buffer, packedLight);
        }
        poseStack.translate(-0.5, 0.0, -0.625);

        VertexConsumer consumer = buffer.getBuffer(RenderType.cutout());
        blockRenderer.getModelRenderer().renderModel(
                poseStack.last(), consumer, null, millstoneModel,
                1.0f, 1.0f, 1.0f, packedLight, packedOverlay,
                ModelData.EMPTY, RenderType.cutout()
        );

        poseStack.popPose();
    }

    /** Loose seeds in the hole, higher the fuller it is. Centered on the hole. */
    private static void renderSeeds(ItemStack seeds, float full, PoseStack poseStack, MultiBufferSource buffer, int light) {
        Boxes boxes = new Boxes(poseStack, buffer.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS)), light);
        // Plain white, so that only the color shows
        boxes.sprite = Boxes.sprite(ResourceLocation.withDefaultNamespace("block/snow"));
        float top = HOLE_BOTTOM + (HOLE_TOP - HOLE_BOTTOM) * full;
        if (full > 0.15F) {
            // Darker than the seeds on top, so that they stand out
            boxes.color = FastColor.ARGB32.multiply(IngredientColors.getWhole(seeds, 1), 0xFFA0A0A0);
            box(boxes, -HOLE + 0.02F, HOLE_BOTTOM, -HOLE + 0.02F, HOLE - 0.02F, top - 0.3F, HOLE - 0.02F);
        }
        // Seeds on top, in layers that get narrower. Few seeds leave gaps, and a full load makes a heap.
        int layers = full > 0.8F ? 3 : 1;
        int number = Math.min(GRAINS_PER_LAYER, Math.max(2, Math.round(GRAINS_PER_LAYER * full * 2.5F)));
        for (int layer = 0; layer < layers; layer++) {
            float reach = HOLE - 0.45F * (layer + 1);
            float y = top + HEAP * (layer - 1) / 3F;
            for (int i = 0; i < number - layer * 4; i++) {
                int seed = layer * 50 + i * 4;
                boolean across = Boxes.random(seed) < 0.5F;
                float halfX = across ? 0.45F : 0.25F;
                float halfZ = across ? 0.25F : 0.45F;
                float x = (Boxes.random(seed + 1) * 2 - 1) * (reach + 0.4F - halfX);
                float z = (Boxes.random(seed + 2) * 2 - 1) * (reach + 0.4F - halfZ);
                float lift = 0.2F * Boxes.random(seed + 3);
                // The first shade is the icon's brightest, which is too loud here
                boxes.color = IngredientColors.getWhole(seeds, 1 + i % (IngredientColors.SHADES - 1));
                box(boxes, x - halfX, y - 0.3F + lift, z - halfZ, x + halfX, y + 0.15F + lift, z + halfZ);
            }
        }
    }

    /** A box measured in pixels. */
    private static void box(Boxes boxes, float x0, float y0, float z0, float x1, float y1, float z1) {
        boxes.box(x0 / 16, y0 / 16, z0 / 16, x1 / 16, y1 / 16, z1 / 16);
    }
}
