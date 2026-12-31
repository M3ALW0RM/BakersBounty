package com.mcmodders.bakersbounty.client.renderer;

import com.mcmodders.bakersbounty.blockentities.StoneOvenBlockEntity;
import com.mcmodders.bakersbounty.blocks.StoneOvenBlock;
import com.mcmodders.bakersbounty.dough.DoughShape;
import com.mcmodders.bakersbounty.dough.DoughTraits;
import com.mcmodders.bakersbounty.registry.ModItems;
import com.mcmodders.foodways.client.RoastRenderer;
import com.mcmodders.foodways.client.SettingRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;

import java.util.List;

/**
 * Draws what is in the oven: the fuel, the flames, the glow on the walls and the bread, which rises and browns.
 * Everything is measured from the middle of the block, with the mouth at -z and the fire at +z.
 */
public class StoneOvenRenderer implements BlockEntityRenderer<StoneOvenBlockEntity> {

    private static final float FLOOR = (float) StoneOvenBlock.FLOOR;
    private static final float CEILING = (float) StoneOvenBlock.CEILING;
    private static final float HALF_WIDTH = 6 / 16F;
    private static final float BACK = 7 / 16F;
    private static final float FIRE_Z = 0.345F;
    private static final float SLIDE_TICKS = 6;
    /** Buns that share a spot touch once they are baked. */
    private static final float BUN_DISTANCE = 0.172F;
    private static final int GLOW = 0xFF6A18;

    public StoneOvenRenderer(BlockEntityRendererProvider.Context context) {
    }

    /** Every bread lies on the table as it was baked, and gets smaller as it is eaten. */
    public static void registerBreads() {
        SettingRenderer.register(ModItems.GRITTY_LOAF.get(), Breads::renderLoaf);
        SettingRenderer.register(ModItems.COARSE_LOAF.get(), Breads::renderLoaf);
        SettingRenderer.register(ModItems.GRITTY_LONG_LOAF.get(), Breads::renderLoaf);
        SettingRenderer.register(ModItems.COARSE_LONG_LOAF.get(), Breads::renderLoaf);
        SettingRenderer.register(ModItems.GRITTY_BUN.get(), Breads::renderLoaf);
        SettingRenderer.register(ModItems.COARSE_BUN.get(), Breads::renderLoaf);
        SettingRenderer.register(ModItems.SMALL_GRITTY_FLATBREAD.get(), Breads::renderFlatbread);
        SettingRenderer.register(ModItems.SMALL_COARSE_FLATBREAD.get(), Breads::renderFlatbread);
        SettingRenderer.register(ModItems.GRITTY_FLATBREAD.get(), Breads::renderFlatbread);
        SettingRenderer.register(ModItems.COARSE_FLATBREAD.get(), Breads::renderFlatbread);
        SettingRenderer.register(ModItems.GRITTY_TWIST.get(), Breads::renderTwist);
        SettingRenderer.register(ModItems.COARSE_TWIST.get(), Breads::renderTwist);
    }

    @Override
    public void render(StoneOvenBlockEntity oven, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        float time = (oven.getLevel().getGameTime() % 24000) + partialTick;
        pose.pushPose();
        pose.translate(0.5F, FLOOR, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(180 - oven.getBlockState().getValue(StoneOvenBlock.FACING).toYRot()));

        VertexConsumer solid = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
        Boxes boxes = new Boxes(pose, solid, light);
        for (int spot = 0; spot < StoneOvenBlockEntity.SPOTS; spot++) {
            StoneOvenBlockEntity.Loaf loaf = oven.getLoaf(spot);
            if (loaf != null && !loaf.isRoast()) {
                pose.pushPose();
                slideIn(oven, spot, partialTick, pose);
                renderLoaf(loaf, boxes, spot);
                pose.popPose();
            }
        }
        renderFuel(oven, boxes);
        float flames = oven.getFlames();
        if (flames > 0) {
            renderFlames(pose, solid, flames, time);
        }

        // These last, since they need other buffers
        for (int spot = 0; spot < StoneOvenBlockEntity.SPOTS; spot++) {
            StoneOvenBlockEntity.Loaf loaf = oven.getLoaf(spot);
            if (loaf != null && loaf.isRoast()) {
                pose.pushPose();
                slideIn(oven, spot, partialTick, pose);
                pose.mulPose(Axis.YP.rotationDegrees(spot * 50));
                RoastRenderer.draw(loaf.getDough(), loaf.getItem(), loaf.getBaked(), pose, buffers, light);
                pose.popPose();
            }
        }
        float heat = oven.getHeat() * (oven.isLit() ? 0.65F + 0.35F * flames : 0.55F);
        if (heat > 0) {
            float flicker = oven.isLit() ? 0.92F + 0.05F * Mth.sin(time * 0.31F) + 0.03F * Mth.sin(time * 0.83F) : 1;
            renderGlow(pose, buffers.getBuffer(RenderType.lightning()), heat * flicker);
        }
        pose.popPose();
    }

    private static void slideIn(StoneOvenBlockEntity oven, int spot, float partialTick, PoseStack pose) {
        float slide = 1 - Math.min(oven.getTicksSincePlaced(spot, partialTick) / SLIDE_TICKS, 1);
        pose.translate(oven.getSpotX(spot), 0.02F * slide, oven.getSpotZ(spot) - 0.35F * slide * slide);
    }

    private static void renderLoaf(StoneOvenBlockEntity.Loaf loaf, Boxes boxes, int spot) {
        float baked = loaf.getBaked();
        DoughTraits traits = DoughTraits.of(loaf.getDough());
        boxes.sprite = Boxes.sprite(loaf.getDoughItem().getGrind(), traits.rustic() ? "dough_shaggy" : "dough_smooth");
        DoughShape shape = loaf.getDoughItem().getShape();
        if (shape.isLoaf()) {
            Breads.Look look = Breads.Look.of(shape, traits);
            Breads.Size size = look.getSize(Breads.getGrown(baked));
            int count = loaf.getDough().getCount();
            for (int i = 0; i < count; i++) {
                boxes.pose.pushPose();
                if (shape == DoughShape.BUN && count > 1) {
                    boxes.pose.translate(((i & 1) - 0.5F) * BUN_DISTANCE, 0, ((i >> 1) - 0.5F) * BUN_DISTANCE);
                } else if (shape == DoughShape.LONG_LOAF) {
                    // There is more room from the mouth to the fire than across
                    boxes.pose.mulPose(Axis.YP.rotationDegrees(90));
                }
                Breads.loaf(look, boxes, size, baked, (spot * 4 + i) * 20);
                boxes.pose.popPose();
            }
        } else {
            boolean big = loaf.getDoughItem().isBig();
            Breads.flatbread(DoughTraits.getAdditions(traits.dish()), boxes, Breads.FLAT_OVEN_RADIUS[big ? 1 : 0], big, traits.getRisen(), baked, traits.blend(), spot * 20);
        }
        boxes.color = Boxes.WHITE;
    }

    /** Two pieces side by side, and two on top. */
    private static void renderFuel(StoneOvenBlockEntity oven, Boxes boxes) {
        List<StoneOvenBlockEntity.Fuel> fuel = oven.getFuel();
        for (int i = 0; i < fuel.size(); i++) {
            // The burning piece is first and lies on top, so the others don't move when it is gone
            int place = fuel.size() - 1 - i;
            float half = 0.042F;
            float length = 0.3F - 0.03F * (place % 3);
            float z = FIRE_Z + (place % 2 == 0 ? -half : half);
            float y = place < 2 ? 0 : half * 2;
            boxes.sprite = Minecraft.getInstance().getItemRenderer().getItemModelShaper()
                    .getItemModel(fuel.get(i).getItem()).getParticleIcon();
            if (fuel.get(i).getItem().is(ItemTags.COALS)) {
                boxes.sprite = Boxes.sprite(ResourceLocation.withDefaultNamespace("block/coal_block"));
            }
            boxes.box(-length, y, z - half, length, y + half * 2, z + half);
        }
        if (fuel.isEmpty() && oven.isHotEnough()) {
            // Embers
            boxes.sprite = Boxes.sprite(ResourceLocation.withDefaultNamespace("block/magma"));
            boxes.box(-0.26F, 0, FIRE_Z - 0.07F, 0.26F, 0.03F, FIRE_Z + 0.07F);
        }
    }

    private static void renderFlames(PoseStack pose, VertexConsumer buffer, float size, float time) {
        TextureAtlasSprite fire = Boxes.sprite(ResourceLocation.withDefaultNamespace("block/campfire_fire"));
        for (int i = 0; i < 3; i++) {
            float x = (i - 1) * 0.2F;
            float height = size * (0.36F + 0.05F * Mth.sin(time * 0.2F + i * 2)) * (i == 1 ? 1.15F : 1);
            float half = 0.09F + 0.09F * size;
            for (int side = -1; side <= 1; side += 2) {
                float z = side * half * 0.4F;
                corner(pose, buffer, fire, x - half, height, FIRE_Z + z, 0, 0);
                corner(pose, buffer, fire, x - half, 0, FIRE_Z + z, 0, 1);
                corner(pose, buffer, fire, x + half, 0, FIRE_Z - z, 1, 1);
                corner(pose, buffer, fire, x + half, height, FIRE_Z - z, 1, 0);
            }
        }
    }

    private static void corner(PoseStack pose, VertexConsumer buffer, TextureAtlasSprite sprite, float x, float y, float z, float u, float v) {
        buffer.addVertex(pose.last(), x, y, z).setColor(Boxes.WHITE).setUv(sprite.getU(u), sprite.getV(v))
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(), 0, 1, 0);
    }

    /** Firelight on the inside, strongest at the back. */
    private static void renderGlow(PoseStack pose, VertexConsumer buffer, float strength) {
        float off = 0.004F;
        float top = CEILING - FLOOR - off;
        float side = HALF_WIDTH - off;
        float back = BACK - off;
        float front = -0.45F;
        int near = (int) (strength * 150) << 24 | GLOW;
        int far = (int) (strength * 25) << 24 | GLOW;
        // Back wall, floor, ceiling and the two sides
        glow(pose, buffer, near, near, -side, top, back, -side, 0, back, side, 0, back, side, top, back);
        glow(pose, buffer, far, near, -side, off, front, side, off, front, side, off, back, -side, off, back);
        glow(pose, buffer, far, near, -side, top, front, side, top, front, side, top, back, -side, top, back);
        for (int i = -1; i <= 1; i += 2) {
            glow(pose, buffer, far, near, i * side, 0, front, i * side, top, front, i * side, top, back, i * side, 0, back);
        }
    }

    /** Four corners, of which the first two have the first color. Seen from both sides. */
    private static void glow(PoseStack pose, VertexConsumer buffer, int first, int second, float... corners) {
        for (int i = 0; i < 4; i++) {
            glowCorner(pose, buffer, i < 2 ? first : second, corners, i);
        }
        for (int i = 3; i >= 0; i--) {
            glowCorner(pose, buffer, i < 2 ? first : second, corners, i);
        }
    }

    private static void glowCorner(PoseStack pose, VertexConsumer buffer, int color, float[] corners, int i) {
        buffer.addVertex(pose.last(), corners[i * 3], corners[i * 3 + 1], corners[i * 3 + 2]).setColor(color);
    }
}
