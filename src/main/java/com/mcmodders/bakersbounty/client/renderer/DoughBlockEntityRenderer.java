package com.mcmodders.bakersbounty.client.renderer;

import com.mcmodders.bakersbounty.BakersBounty;
import com.mcmodders.bakersbounty.blockentities.DoughBlockEntity;
import com.mcmodders.bakersbounty.blockentities.DoughBlockEntity.Action;
import com.mcmodders.bakersbounty.dough.DoughShape;
import com.mcmodders.foodways.client.IngredientColors;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.Item;

import java.util.List;

/**
 * Draws dough being made on a block. Everything is built from boxes around the middle of the block, and each step
 * moves from how it looked before: flour heaps up, water rises, kneading presses and folds, shaping spreads out.
 */
public class DoughBlockEntityRenderer implements BlockEntityRenderer<DoughBlockEntity> {

    // By number of balls
    private static final float[] HEAP_RADIUS = {0, 0.22F, 0.28F, 0.33F, 0.37F};
    private static final float[] HEAP_HEIGHT = {0, 0.13F, 0.18F, 0.22F, 0.26F};
    private static final float[] DOUGH_RADIUS = {0, 0.15F, 0.19F, 0.22F, 0.25F};
    private static final float[] DOUGH_HEIGHT = {0, 0.17F, 0.21F, 0.24F, 0.27F};

    // The heap is a stack of ever smaller layers. Water opens a hole in the middle, down to the lowest one
    private static final float[] HEAP_LAYERS = {1, 0.8F, 0.58F, 0.32F};
    private static final float WELL_RADIUS = 0.55F;

    private static final float POUR_TICKS = 7;
    private static final float DROP_TICKS = 8;
    private static final float DROP_HEIGHT = 0.35F;
    private static final int PIECES_IN_WELL = 7;
    private static final float KNEAD_TICKS = 10;
    private static final float SHAPE_TICKS = 12;

    private static final int WHITE = 0xFFFFFFFF;

    // Bits of ingredients in the dough, for each ingredient
    private static final int FLECKS = 6;
    private static final int FLECKS_ON_LUMP = 9;
    private static final float FLECK_HEIGHT = 0.007F;

    public DoughBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(DoughBlockEntity dough, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        int balls = dough.getBalls();
        if (balls <= 0) {
            return;
        }
        Boxes boxes = new Boxes(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS)), light);
        float ticks = dough.getTicksSinceAction(partialTick);

        pose.pushPose();
        pose.translate(0.5F, 0, 0.5F);
        if (dough.isShaped()) {
            renderShaped(dough, boxes, progress(dough, Action.SHAPE, ticks, SHAPE_TICKS));
        } else if (dough.getKneads() > 0) {
            renderKneaded(dough, boxes, progress(dough, Action.KNEAD, ticks, KNEAD_TICKS));
        } else {
            renderHeap(dough, boxes, ticks);
        }
        pose.popPose();
    }

    /** How far the animation of this action has come, from 0 to 1. Also 1 if something else happened last. */
    private static float progress(DoughBlockEntity dough, Action action, float ticks, float duration) {
        return dough.getLastAction() == action ? Mth.clamp(ticks / duration, 0, 1) : 1;
    }

    private static TextureAtlasSprite sprite(ResourceLocation texture) {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(texture);
    }

    private static TextureAtlasSprite sprite(DoughBlockEntity dough, String part) {
        return sprite(ResourceLocation.fromNamespaceAndPath(BakersBounty.MODID, "block/" + dough.getFlour().key() + "_" + part));
    }

    // Flour and water

    private static void renderHeap(DoughBlockEntity dough, Boxes boxes, float ticks) {
        int balls = dough.getBalls();
        float added = smooth(progress(dough, Action.FLOUR, ticks, POUR_TICKS));
        float radius = Mth.lerp(added, HEAP_RADIUS[balls - 1], HEAP_RADIUS[balls]);
        float layer = Mth.lerp(added, HEAP_HEIGHT[balls - 1], HEAP_HEIGHT[balls]) / HEAP_LAYERS.length;
        float poured = smooth(progress(dough, Action.WATER, ticks, POUR_TICKS));
        float water = Mth.lerp(poured, dough.getWaterBeforePour(), dough.getWater()) / balls;
        // The first pour pushes the flour aside, up into a rim
        float opened = dough.getWater() == 0 ? 0 : dough.getWaterBeforePour() > 0 ? 1 : poured;
        float well = radius * WELL_RADIUS * opened;
        layer *= 1 + 0.5F * opened;

        boxes.sprite = sprite(dough, "flour");
        for (int i = 0; i < HEAP_LAYERS.length; i++) {
            float outer = radius * HEAP_LAYERS[i];
            if (i == 0 || well == 0) {
                boxes.round(outer, i * layer, (i + 1) * layer);
            } else if (outer > well + 0.02F) {
                boxes.ring(outer, well, i * layer, (i + 1) * layer);
            }
        }

        if (well > 0) {
            boxes.sprite = sprite(ResourceLocation.withDefaultNamespace("block/water_still"));
            // Lightened, since it is drawn solid and real water lets light through
            boxes.color = FastColor.ARGB32.lerp(0.4F,
                    0xFF000000 | BiomeColors.getAverageWaterColor(dough.getLevel(), dough.getBlockPos()), WHITE);
            float depth = layer * (0.15F + 0.65F * water);
            boxes.box(-well, layer, -well, well, layer + depth, well);
            boxes.color = WHITE;
            renderPieces(dough, boxes, well, layer + depth, ticks);
        }
    }

    /** Ingredients floating in the well. The newest one drops in, piece by piece. */
    private static void renderPieces(DoughBlockEntity dough, Boxes boxes, float well, float surface, float ticks) {
        List<Item> additions = dough.getAdditions();
        for (int i = 0; i < additions.size(); i++) {
            for (int piece = 0; piece < PIECES_IN_WELL; piece++) {
                int seed = i * 50 + piece;
                // Both kinds take turns around the well
                float angle = (piece * additions.size() + i) * 2.4F;
                float distance = well * 0.8F * Mth.sqrt((piece * additions.size() + i + 0.5F) / (PIECES_IN_WELL * additions.size()));
                float size = 0.022F + 0.012F * random(seed);
                float fall = i < additions.size() - 1 ? 1 : progress(dough, Action.ADD, ticks - piece * 0.5F, DROP_TICKS);
                float y = surface - size * 0.8F + DROP_HEIGHT * (1 - fall * fall);
                boxes.fleck(additions.get(i), seed, Mth.cos(angle) * distance, y, Mth.sin(angle) * distance, size, size * 1.6F);
            }
        }
    }

    // Kneading

    private static void renderKneaded(DoughBlockEntity dough, Boxes boxes, float progress) {
        int balls = dough.getBalls();
        float radius = DOUGH_RADIUS[balls];
        float height = DOUGH_HEIGHT[balls];
        float rough = 1 - (float) dough.getKneads() / DoughBlockEntity.KNEADS_TO_SMOOTH;

        // Flour that isn't worked in yet
        if (rough > 0.3F) {
            boxes.sprite = sprite(dough, "flour");
            for (int i = 0; i < 9; i++) {
                float angle = i * 2.4F;
                float distance = radius * (1.15F + 0.35F * random(i));
                float size = 0.05F * rough * (0.6F + random(i + 20));
                float x = Mth.cos(angle) * distance;
                float z = Mth.sin(angle) * distance;
                boxes.box(x - size, 0, z - size, x + size, 0.015F, z + size);
            }
        }

        boxes.sprite = sprite(dough, dough.getKneads() <= 3 ? "dough_shaggy" : "dough_smooth");
        PoseStack pose = boxes.pose;
        pose.pushPose();
        // Away from the player who pressed it is +z from here on
        pose.mulPose(Axis.YP.rotationDegrees(-dough.getKneadDirection().toYRot()));

        // The far half ends up on top of the near one, so the hinge starts ahead of the middle
        float hinge = radius * 0.35F;
        float stretch = 1.5F;
        if (progress < 0.35F) {
            float press = smooth(progress / 0.35F);
            pose.translate(0, 0, hinge * press);
            pose.scale(1 + 0.1F * press, 1 - 0.5F * press, 1 + (stretch - 1) * press);
            lump(dough, boxes, radius, height, rough);
        } else if (progress < 0.8F) {
            float fold = smooth((progress - 0.35F) / 0.45F);
            float half = radius * stretch;
            pose.translate(0, 0, hinge);
            boxes.box(-radius * 1.1F, 0, -half, radius * 1.1F, height * 0.5F, 0);
            TextureAtlasSprite texture = boxes.sprite;
            flecks(dough, boxes, 0, -half / 2, half * 0.45F, height * 0.5F, 0);
            boxes.sprite = texture;
            pose.translate(0, height * 0.5F, 0);
            pose.mulPose(Axis.XP.rotationDegrees(-180 * fold));
            boxes.box(-radius * 1.09F, -height * 0.5F, 0, radius * 1.09F, 0, half * 0.98F);
            // The underside, which comes out on top
            flecks(dough, boxes, 0, half / 2, half * 0.45F, -height * 0.5F - FLECK_HEIGHT, 10);
        } else {
            float settle = smooth((progress - 0.8F) / 0.2F);
            pose.translate(0, 0, Mth.lerp(settle, hinge - radius * stretch / 2, 0));
            pose.scale(Mth.lerp(settle, 1.1F, 1), 1, Mth.lerp(settle, stretch / 2, 1));
            lump(dough, boxes, radius, height, rough);
        }
        pose.popPose();
    }

    /** Bits of each ingredient on a round, flat piece of dough. */
    private static void flecks(DoughBlockEntity dough, Boxes boxes, float x, float z, float radius, float y, int seed) {
        List<Item> additions = dough.getAdditions();
        int count = additions.size() * FLECKS;
        for (int i = 0; i < count; i++) {
            float angle = (seed + i) * 2.4F;
            float distance = radius * Mth.sqrt((i + 0.5F) / count);
            boxes.fleck(additions.get(i % additions.size()), seed + i, x + Mth.cos(angle) * distance, y, z + Mth.sin(angle) * distance,
                    fleckSize(seed + i), FLECK_HEIGHT);
        }
    }

    private static float fleckSize(int seed) {
        return 0.013F + 0.009F * random(seed);
    }

    /** A rounded lump, with bits sticking out as long as it is rough. */
    private static void lump(DoughBlockEntity dough, Boxes boxes, float radius, float height, float rough) {
        boxes.round(radius * 0.92F, 0, height * 0.2F);
        boxes.round(radius, height * 0.2F, height * 0.65F);
        boxes.round(radius * 0.8F, height * 0.65F, height * 0.88F);
        boxes.round(radius * 0.5F, height * 0.88F, height);
        if (rough > 0) {
            for (int i = 0; i < 12; i++) {
                float angle = i * 2.4F;
                float distance = radius * (0.35F + 0.65F * random(i));
                float size = 0.06F * rough * (0.6F + 0.8F * random(i + 40));
                float x = Mth.cos(angle) * distance;
                float z = Mth.sin(angle) * distance;
                float y = height * (1.05F - 0.6F * distance / radius);
                boxes.box(x - size, y - size, z - size, x + size, y + size * 0.6F, z + size);
            }
        }

        // On each of the steps, and different ones after every press
        List<Item> additions = dough.getAdditions();
        int count = additions.size() * FLECKS_ON_LUMP;
        for (int i = 0; i < count; i++) {
            int seed = dough.getKneads() * 30 + i;
            float angle = seed * 2.4F;
            float distance = 0.95F * Mth.sqrt((i + 0.5F) / count);
            float y = distance < 0.46F ? 1 : distance < 0.74F ? 0.88F : 0.65F;
            boxes.fleck(additions.get(i % additions.size()), seed, Mth.cos(angle) * distance * radius, y * height,
                    Mth.sin(angle) * distance * radius, fleckSize(seed), FLECK_HEIGHT);
        }
    }

    // Shaping

    private static void renderShaped(DoughBlockEntity dough, Boxes boxes, float progress) {
        float spread = smooth(progress);
        int balls = dough.getBalls();
        TextureAtlasSprite texture = sprite(dough, dough.isSmooth() ? "dough_smooth" : "dough_shaggy");
        boxes.sprite = texture;

        if (dough.isBig()) {
            flatten(boxes, 0, 0, DOUGH_RADIUS[balls], DOUGH_HEIGHT[balls], 0.4F, 0.08F, spread);
            // The same pieces as on the small ones, over four times the room
            for (int i = 0; i < 4; i++) {
                float angle = Mth.PI * 0.25F + i * Mth.HALF_PI;
                flecks(dough, boxes, Mth.cos(angle) * 0.18F * spread, Mth.sin(angle) * 0.18F * spread,
                        Mth.lerp(spread, 0.08F, 0.17F), Mth.lerp(spread, DOUGH_HEIGHT[balls], 0.08F), i * 20);
            }
            return;
        }

        // Each piece starts as its share of the lump, near the middle
        float startRadius = DOUGH_RADIUS[1];
        float startHeight = DOUGH_HEIGHT[1];
        for (int i = 0; i < balls; i++) {
            if (dough.getShape() == DoughShape.TWIST) {
                float x = (i - (balls - 1) / 2F) * 0.2F * spread;
                boxes.pose.pushPose();
                boxes.pose.translate(x, 0, 0);
                boxes.sprite = texture;
                twist(dough, boxes, startRadius, startHeight, spread, i * 20);
                // The stick slides in from the near end
                boxes.sprite = sprite(ResourceLocation.withDefaultNamespace("block/spruce_planks"));
                float slide = (1 - spread) * 0.2F;
                boxes.box(-0.022F, 0.04F, -0.1F, 0.022F, 0.084F, 0.44F - slide);
                boxes.pose.popPose();
            } else {
                float angle = Mth.PI * (balls == 4 ? 0.25F : 0) + i * Mth.TWO_PI / balls;
                float distance = balls == 1 ? 0 : balls == 2 ? 0.2F : balls == 3 ? 0.235F : 0.29F;
                float x = Mth.cos(angle) * distance * spread;
                float z = Mth.sin(angle) * distance * spread;
                boxes.sprite = texture;
                flatten(boxes, x, z, startRadius, startHeight, 0.18F, 0.055F, spread);
                flecks(dough, boxes, x, z, Mth.lerp(spread, startRadius, 0.18F) * 0.75F, Mth.lerp(spread, startHeight, 0.055F), i * 20);
            }
        }
    }

    private static void flatten(Boxes boxes, float x, float z, float fromRadius, float fromHeight,
                                float toRadius, float toHeight, float spread) {
        boxes.pose.pushPose();
        boxes.pose.translate(x, 0, z);
        float radius = Mth.lerp(spread, fromRadius, toRadius);
        float height = Mth.lerp(spread, fromHeight, toHeight);
        boxes.round(radius, 0, height * 0.7F);
        boxes.round(radius * 0.86F, height * 0.7F, height);
        boxes.pose.popPose();
    }

    /** A rope of dough wound round the stick, drawn as slanted turns that slide apart. */
    private static void twist(DoughBlockEntity dough, Boxes boxes, float fromRadius, float fromHeight, float spread, int seed) {
        List<Item> additions = dough.getAdditions();
        TextureAtlasSprite texture = boxes.sprite;
        int turns = 5;
        float width = Mth.lerp(spread, fromRadius, 0.07F);
        float height = Mth.lerp(spread, fromHeight, 0.125F);
        for (int i = 0; i < turns; i++) {
            float z = -0.14F + (i - (turns - 1) / 2F) * 0.115F * spread;
            boxes.pose.pushPose();
            boxes.pose.translate(0, 0, z);
            boxes.pose.mulPose(Axis.YP.rotationDegrees(28 * spread));
            float length = Mth.lerp(spread, fromRadius, 0.05F);
            boxes.sprite = texture;
            boxes.box(-width, height * 0.12F, -length, width, height * 0.88F, length);
            boxes.box(-width * 0.7F, 0, -length * 0.98F, width * 0.7F, height, length * 0.98F);
            for (int fleck = 0; fleck < additions.size() * 2; fleck++) {
                int number = seed + i * 4 + fleck;
                boxes.fleck(additions.get(fleck % additions.size()), number, width * 0.6F * (fleck / 1.5F - 1 + 0.6F * random(number)),
                        height, length * (random(number + 9) - 0.5F), fleckSize(number) * 0.8F, FLECK_HEIGHT);
            }
            boxes.pose.popPose();
        }
    }

    private static float smooth(float t) {
        return t * t * (3 - 2 * t);
    }

    /** A fixed number from 0 to 1 for each seed, so nothing jumps around between frames. */
    private static float random(int seed) {
        return Mth.frac(Mth.sin(seed * 12.9898F + 4.1F) * 43758.547F);
    }

    /** Draws boxes centered on the block. The texture follows the position, so boxes that overlap still match. */
    private static class Boxes {
        final PoseStack pose;
        private final VertexConsumer buffer;
        private final int light;
        TextureAtlasSprite sprite;
        int color = WHITE;

        Boxes(PoseStack pose, VertexConsumer buffer, int light) {
            this.pose = pose;
            this.buffer = buffer;
            this.light = light;
        }

        /** A bit of an ingredient, standing on y. Changes the sprite. */
        void fleck(Item ingredient, int seed, float x, float y, float z, float size, float height) {
            // Plain white, so that only the color shows
            sprite = DoughBlockEntityRenderer.sprite(ResourceLocation.withDefaultNamespace("block/snow"));
            color = IngredientColors.get(ingredient, seed);
            box(x - size, y, z - size, x + size, y + height, z + size);
            color = WHITE;
        }

        /** A slab with stepped corners, as round as it gets with boxes. */
        void round(float radius, float bottom, float top) {
            ring(radius, 0, bottom, top);
        }

        /** The same slab with a square hole. */
        void ring(float radius, float hole, float bottom, float top) {
            float inner = Math.max(radius * 0.42F, hole);
            float middle = Math.max(radius * 0.78F, hole);
            // The two sides with the full length, then what is left at the ends between them
            for (int side = -1; side <= 1; side += 2) {
                strip(side * hole, side * middle, -middle, middle, bottom, top);
                strip(side * middle, side * radius, -inner, inner, bottom, top);
                box(-inner, bottom, Math.min(side * middle, side * radius), inner, top, Math.max(side * middle, side * radius));
                if (hole > 0) {
                    box(-hole, bottom, Math.min(side * hole, side * middle), hole, top, Math.max(side * hole, side * middle));
                }
            }
        }

        private void strip(float xa, float xb, float z0, float z1, float bottom, float top) {
            box(Math.min(xa, xb), bottom, z0, Math.max(xa, xb), top, z1);
        }

        void box(float x0, float y0, float z0, float x1, float y1, float z1) {
            // top, bottom, then the four sides
            quad(0, 1, 0, x0, y1, z0, x0, z0, x0, y1, z1, x0, z1, x1, y1, z1, x1, z1, x1, y1, z0, x1, z0);
            quad(0, -1, 0, x0, y0, z1, x0, z1, x0, y0, z0, x0, z0, x1, y0, z0, x1, z0, x1, y0, z1, x1, z1);
            quad(0, 0, -1, x1, y1, z0, x1, -y1, x1, y0, z0, x1, -y0, x0, y0, z0, x0, -y0, x0, y1, z0, x0, -y1);
            quad(0, 0, 1, x0, y1, z1, x0, -y1, x0, y0, z1, x0, -y0, x1, y0, z1, x1, -y0, x1, y1, z1, x1, -y1);
            quad(-1, 0, 0, x0, y1, z0, z0, -y1, x0, y0, z0, z0, -y0, x0, y0, z1, z1, -y0, x0, y1, z1, z1, -y1);
            quad(1, 0, 0, x1, y1, z1, z1, -y1, x1, y0, z1, z1, -y0, x1, y0, z0, z0, -y0, x1, y1, z0, z0, -y1);
        }

        /** Four corners, each as x, y, z, u, v. */
        private void quad(float normalX, float normalY, float normalZ, float... corners) {
            for (int i = 0; i < corners.length; i += 5) {
                buffer.addVertex(pose.last(), corners[i], corners[i + 1], corners[i + 2])
                        .setColor(color)
                        .setUv(sprite.getU(Mth.clamp(corners[i + 3] + 0.5F, 0, 1)), sprite.getV(Mth.clamp(corners[i + 4] + 0.5F, 0, 1)))
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(light)
                        .setNormal(pose.last(), normalX, normalY, normalZ);
            }
        }
    }
}
