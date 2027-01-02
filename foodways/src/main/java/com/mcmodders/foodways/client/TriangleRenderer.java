package com.mcmodders.foodways.client;

import com.mcmodders.foodways.feast.TriangleBlock;
import com.mcmodders.foodways.feast.TriangleBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;

/** A bent copper bar on a string, which swings when it is struck. */
public class TriangleRenderer implements BlockEntityRenderer<TriangleBlockEntity> {

    private static final ResourceLocation COPPER = ResourceLocation.withDefaultNamespace("block/copper_block");
    private static final ResourceLocation STRING = ResourceLocation.withDefaultNamespace("block/white_wool");
    private static final ResourceLocation WOOD = ResourceLocation.withDefaultNamespace("block/stripped_spruce_log");
    /** In pixels. */
    private static final float SIDE = 9.5F;
    private static final float THICK = 0.6F;
    private static final float TOP = 10.5F;
    private static final float FROM_WALL = 5;
    private static final float GAP = 1.6F;
    private static final float SWING_TICKS = 50;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int STRING_COLOR = 0xFFD8CBB0;

    public TriangleRenderer(BlockEntityRendererProvider.Context context) {
    }

    private static TextureAtlasSprite sprite(ResourceLocation id) {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(id);
    }

    @Override
    public void render(TriangleBlockEntity triangle, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = triangle.getBlockState();
        boolean hanging = state.getValue(TriangleBlock.HANGING);
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));

        pose.pushPose();
        pose.translate(0.5F, 0, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(-state.getValue(TriangleBlock.FACING).toYRot()));
        // The wall is at -z now
        float top = hanging ? 16 : 14;
        if (!hanging) {
            Boxes.draw(pose, buffer, sprite(WOOD), WHITE, light, -2, 11, -8, 2, 15.5F, -7);
            Boxes.draw(pose, buffer, sprite(WOOD), WHITE, light, -0.75F, top - 0.5F, -7, 0.75F, top + 1, -8 + FROM_WALL + 1.2F);
            pose.translate(0, 0, (-8 + FROM_WALL) / 16);
        }

        pose.translate(0, top / 16, 0);
        float struck = triangle.getTicksSinceStruck(partialTick);
        if (struck >= 0 && struck < SWING_TICKS) {
            float left = 1 - struck / SWING_TICKS;
            pose.mulPose(Axis.ZP.rotationDegrees((float) Math.sin(struck * 0.55F) * 14 * left * left));
            pose.mulPose(Axis.YP.rotationDegrees((float) Math.sin(struck * 0.4F) * 22 * left * left));
        }
        float string = top - TOP;
        Boxes.draw(pose, buffer, sprite(STRING), STRING_COLOR, light, -0.25F, -string - 0.8F, -0.25F, 0.25F, 0, 0.25F);

        pose.translate(0, -string / 16, 0);
        TextureAtlasSprite copper = sprite(COPPER);
        for (int side = -1; side <= 1; side += 2) {
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(side * 30));
            // One corner at the bottom is open
            Boxes.draw(pose, buffer, copper, WHITE, light, -THICK, -SIDE - (side < 0 ? THICK : 0), -THICK, THICK, 0, THICK);
            pose.popPose();
        }
        float bottom = -SIDE * (float) Math.cos(Math.toRadians(30));
        Boxes.draw(pose, buffer, copper, WHITE, light, -SIDE / 2, bottom - THICK, -THICK + 0.02F, SIDE / 2 - GAP, bottom + THICK, THICK - 0.02F);
        pose.popPose();
    }
}
