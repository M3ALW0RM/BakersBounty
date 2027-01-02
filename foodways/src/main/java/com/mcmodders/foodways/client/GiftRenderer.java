package com.mcmodders.foodways.client;

import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.feast.GiftBlockEntity;
import com.mcmodders.foodways.meal.SettingBlockEntity;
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

/** Small parcels in colored paper, with a ribbon and a bow. */
public class GiftRenderer implements BlockEntityRenderer<GiftBlockEntity> {

    private static final ResourceLocation PAPER = Foodways.id("block/wrapping_paper");
    private static final ResourceLocation RIBBON = ResourceLocation.withDefaultNamespace("block/white_wool");
    private static final int[] PAPERS = {0xFFC95A4A, 0xFF5E8F6B, 0xFF5B7FB5};
    private static final int[] RIBBONS = {0xFFF2DFA0, 0xFFF4EDE0, 0xFFE8B65A};
    private static final float HALF = 2.5F;
    private static final float HEIGHT = 3.8F;
    private static final float BAND = 0.5F;
    private static final float OUT = 0.1F;

    public GiftRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(GiftBlockEntity gifts, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        TextureAtlasSprite paper = atlas.apply(PAPER);
        TextureAtlasSprite wool = atlas.apply(RIBBON);
        for (int spot = 0; spot < GiftBlockEntity.SPOTS; spot++) {
            GiftBlockEntity.Gift gift = gifts.getGift(spot);
            if (gift == null) {
                continue;
            }
            int kind = Math.floorMod(gift.paper(), PAPERS.length);
            pose.pushPose();
            pose.translate(SettingBlockEntity.getX(spot), 0, SettingBlockEntity.getZ(spot));
            pose.mulPose(Axis.YP.rotationDegrees(Math.floorMod(gifts.getBlockPos().hashCode() * 11 + spot * 53, 50) - 25));
            Boxes.draw(pose, buffer, paper, PAPERS[kind], light, -HALF, 0, -HALF, HALF, HEIGHT, HALF);
            Boxes.draw(pose, buffer, wool, RIBBONS[kind], light, -BAND, 0, -HALF - OUT, BAND, HEIGHT + OUT, HALF + OUT);
            Boxes.draw(pose, buffer, wool, RIBBONS[kind], light, -HALF - OUT, 0, -BAND, HALF + OUT, HEIGHT + OUT * 1.5F, BAND);
            for (int side = -1; side <= 1; side += 2) {
                pose.pushPose();
                pose.translate(0, HEIGHT / 16, 0);
                pose.mulPose(Axis.YP.rotationDegrees(45));
                pose.mulPose(Axis.ZP.rotationDegrees(side * 32));
                Boxes.draw(pose, buffer, wool, RIBBONS[kind], light, side < 0 ? 0 : -1.7F, 0, -0.55F, side < 0 ? 1.7F : 0, 0.8F, 0.55F);
                pose.popPose();
            }
            pose.popPose();
        }
    }
}
