package com.mcmodders.bakersbounty.client.renderer;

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
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.model.data.ModelData;

public class QuernBlockEntityRenderer implements BlockEntityRenderer<QuernBlockEntity> {

    private static final ResourceLocation MILLSTONE_TOP_RL =
            ResourceLocation.fromNamespaceAndPath("bakersbounty", "block/quern_millstone_top");
    // Ticks for the millstone to complete one full 360° rotation after each right-click
    private static final float SPIN_DURATION_TICKS = 20f;

    private final ItemRenderer itemRenderer;
    private final BlockRenderDispatcher blockRenderer;

    public QuernBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        this.itemRenderer = context.getItemRenderer();
        this.blockRenderer = context.getBlockRenderDispatcher();
    }

    @Override
    public void render(QuernBlockEntity blockEntity, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {

        Direction facing = blockEntity.getBlockState().getValue(QuernBlock.FACING);

        if (blockEntity.hasMillstone()) {
            renderMillstoneTop(blockEntity, facing, partialTick, poseStack, buffer, packedLight, packedOverlay);
        }

        ItemStack inputItem = blockEntity.getInputItem();
        if (!inputItem.isEmpty()) {
            renderInputItem(blockEntity, inputItem, poseStack, buffer, packedLight, packedOverlay, partialTick, facing);
        }
    }

    private void renderMillstoneTop(QuernBlockEntity blockEntity, Direction facing, float partialTick,
                                    PoseStack poseStack, MultiBufferSource buffer,
                                    int packedLight, int packedOverlay) {
        BakedModel millstoneModel = Minecraft.getInstance().getModelManager()
                .getModel(ModelResourceLocation.standalone(MILLSTONE_TOP_RL));

        float facingAngle = switch (facing) {
            case SOUTH -> 180f;
            case WEST -> 270f;
            case EAST -> 90f;
            default -> 0f;
        };

        // One 360° rotation per click, driven by how long ago the last grind happened
        float spinAngle = 0f;
        long lastGrind = blockEntity.getLastGrindGameTime();
        if (lastGrind >= 0 && blockEntity.getLevel() != null) {
            float ticksElapsed = (blockEntity.getLevel().getGameTime() - lastGrind) + partialTick;
            if (ticksElapsed >= 0 && ticksElapsed < SPIN_DURATION_TICKS) {
                spinAngle = (ticksElapsed / SPIN_DURATION_TICKS) * 360f;
            }
        }

        // The millstone body center in model space is at (x=8, z=10) pixels = (0.5, 0.625) in block coords.
        // To rotate around that point we: rotate to face, then offset 0.125 along the (now-facing) Z axis
        // to reach the stone center, spin, then translate back to block origin.
        // Matrix: T(0.5,0,0.5) * R(facing) * T(0,0,0.125) * R(spin) * T(-0.5,0,-0.625)
        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(facingAngle));
        poseStack.translate(0.0, 0.0, 0.125);
        poseStack.mulPose(Axis.YP.rotationDegrees(spinAngle));
        poseStack.translate(-0.5, 0.0, -0.625);

        VertexConsumer consumer = buffer.getBuffer(RenderType.cutout());
        blockRenderer.getModelRenderer().renderModel(
                poseStack.last(), consumer, null, millstoneModel,
                1.0f, 1.0f, 1.0f, packedLight, packedOverlay,
                ModelData.EMPTY, RenderType.cutout()
        );

        poseStack.popPose();
    }

    private void renderInputItem(QuernBlockEntity blockEntity, ItemStack item, PoseStack poseStack,
                                 MultiBufferSource buffer, int packedLight, int packedOverlay,
                                 float partialTick, Direction facing) {
        poseStack.pushPose();

        double offsetX = 0.5D;
        double offsetZ = 0.4D;
        float rotationOffset = 180F;

        switch (facing) {
            case NORTH -> { offsetZ = 0.6D; rotationOffset = 0F; }
            case SOUTH -> { offsetZ = 0.4D; }
            case WEST  -> { offsetX = 0.6D; offsetZ = 0.5D; rotationOffset = 270F; }
            case EAST  -> { offsetX = 0.4D; offsetZ = 0.5D; rotationOffset = 90F; }
        }

        // Shrink as grinding progresses (full size at 0%, gone at 100%)
        float scale = 0.5F * (1.0F - blockEntity.getGrindingProgressPercent());
        poseStack.translate(offsetX, 0.5D, offsetZ);
        poseStack.scale(scale, scale, scale);
        poseStack.mulPose(Axis.XP.rotationDegrees(90));
        poseStack.mulPose(Axis.ZP.rotationDegrees(rotationOffset));

        itemRenderer.renderStatic(item, ItemDisplayContext.GROUND,
                packedLight, packedOverlay, poseStack, buffer,
                blockEntity.getLevel(), 0);

        poseStack.popPose();
    }
}
