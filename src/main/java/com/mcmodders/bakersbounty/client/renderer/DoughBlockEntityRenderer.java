package com.mcmodders.bakersbounty.client.renderer;

import com.mcmodders.bakersbounty.BakersBounty;
import com.mcmodders.bakersbounty.blockentities.DoughBlockEntity;
import com.mcmodders.bakersbounty.blockentities.DoughBlockEntity.Action;
import com.mcmodders.bakersbounty.dough.DoughShape;
import com.mcmodders.bakersbounty.dough.Grain;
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
    // Kneaded dough is one too, bulging in the middle
    private static final int LUMP_LAYERS = 4;
    private static final float[] LUMP_LAYER_RADIUS = {0.92F, 1, 0.8F, 0.5F};
    private static final float[] LUMP_LAYER_TOP = {0, 0.2F, 0.65F, 0.88F, 1};

    private static final float POUR_TICKS = 7;
    private static final float STARTER_TICKS = 14;
    private static final float DROP_TICKS = 8;
    private static final float DROP_HEIGHT = 0.35F;
    private static final int PIECES_IN_WELL = 7;
    private static final float KNEAD_TICKS = 10;
    private static final float SHAPE_TICKS = 12;

    // Bits of ingredients in the dough, for each ingredient
    private static final int FLECKS_ON_LUMP = 9;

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

        boxes.sprite = Boxes.sprite(dough.getGrind(), "flour");
        for (int i = 0; i < HEAP_LAYERS.length; i++) {
            // The well takes away the upper layers, so what is left shows the whole blend
            boxes.color = FastColor.ARGB32.lerp(opened, getHeapedColor(dough, i, HEAP_LAYERS.length), dough.getBlend().getColor());
            float outer = radius * HEAP_LAYERS[i];
            if (i == 0 || well == 0) {
                boxes.round(outer, i * layer, (i + 1) * layer);
            } else if (outer > well + 0.02F) {
                boxes.ring(outer, well, i * layer, (i + 1) * layer);
            }
        }

        boxes.color = Boxes.WHITE;

        if (well > 0) {
            boxes.sprite = Boxes.sprite(ResourceLocation.withDefaultNamespace("block/water_still"));
            // Lightened, since it is drawn solid and real water lets light through
            boxes.color = FastColor.ARGB32.lerp(0.4F,
                    0xFF000000 | BiomeColors.getAverageWaterColor(dough.getLevel(), dough.getBlockPos()), Boxes.WHITE);
            float depth = layer * (0.15F + 0.65F * water);
            if (dough.hasStarter()) {
                boxes.sprite = Boxes.sprite(dough.getGrind(), "dough_smooth");
                boxes.color = FastColor.ARGB32.lerp(smooth(progress(dough, Action.STARTER, ticks, STARTER_TICKS)), boxes.color, Boxes.WHITE);
            }
            boxes.box(-well, layer, -well, well, layer + depth, well);
            boxes.color = Boxes.WHITE;
            renderPieces(dough, boxes, well, layer + depth, ticks);
        }
    }

    /** The color of one of so many layers, lowest first, by what was heaped up first. */
    private static int getHeapedColor(DoughBlockEntity dough, int layer, int layers) {
        List<Grain> heaped = dough.getHeaped();
        return heaped.isEmpty() ? dough.getBlend().getColor() : heaped.get(layer * heaped.size() / layers).getColor();
    }

    /** The same in dough, where kneading works the flours into one. */
    private static int getKneadedColor(DoughBlockEntity dough, int layer, float rough) {
        return FastColor.ARGB32.lerp(1 - rough, getHeapedColor(dough, layer, LUMP_LAYERS), dough.getBlend().getColor());
    }

    /** Soft dough sags, so it is wider and lower. */
    private static float getLumpRadius(DoughBlockEntity dough, int balls) {
        return DOUGH_RADIUS[balls] * (1 + 0.14F * dough.getBlend().getSoftness());
    }

    private static float getLumpHeight(DoughBlockEntity dough, int balls) {
        return DOUGH_HEIGHT[balls] * (1 - 0.24F * dough.getBlend().getSoftness());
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
                float size = 0.022F + 0.012F * Boxes.random(seed);
                float fall = i < additions.size() - 1 ? 1 : progress(dough, Action.ADD, ticks - piece * 0.5F, DROP_TICKS);
                float y = surface - size * 0.8F + DROP_HEIGHT * (1 - fall * fall);
                boxes.fleck(additions.get(i), seed, Mth.cos(angle) * distance, y, Mth.sin(angle) * distance, size, size * 1.6F);
            }
        }
    }

    // Kneading

    private static void renderKneaded(DoughBlockEntity dough, Boxes boxes, float progress) {
        int balls = dough.getBalls();
        float radius = getLumpRadius(dough, balls);
        float height = getLumpHeight(dough, balls);
        float rough = 1 - (float) dough.getKneads() / dough.getBlend().getKneads();

        // Flour that isn't worked in yet
        if (rough > 0.3F) {
            boxes.sprite = Boxes.sprite(dough.getGrind(), "flour");
            for (int i = 0; i < 9; i++) {
                boxes.color = getHeapedColor(dough, i % LUMP_LAYERS, LUMP_LAYERS);
                float angle = i * 2.4F;
                float distance = radius * (1.15F + 0.35F * Boxes.random(i));
                float size = 0.05F * rough * (0.6F + Boxes.random(i + 20));
                float x = Mth.cos(angle) * distance;
                float z = Mth.sin(angle) * distance;
                boxes.box(x - size, 0, z - size, x + size, 0.015F, z + size);
            }
        }

        boxes.sprite = Boxes.sprite(dough.getGrind(), rough >= 0.5F ? "dough_shaggy" : "dough_smooth");
        PoseStack pose = boxes.pose;
        pose.pushPose();
        // Away from the player who pressed it is +z from here on
        pose.mulPose(Axis.YP.rotationDegrees(-dough.getKneadDirection().toYRot()));

        // The far half ends up on top of the near one, so the hinge starts ahead of the middle
        float hinge = radius * 0.35F;
        // Soft dough smears where stretchy dough stretches
        float stretch = 1.5F - 0.22F * dough.getBlend().getSoftness();
        if (progress < 0.35F) {
            float press = smooth(progress / 0.35F);
            pose.translate(0, 0, hinge * press);
            pose.scale(1 + 0.1F * press, 1 - 0.5F * press, 1 + (stretch - 1) * press);
            lump(dough, boxes, radius, height, rough);
        } else if (progress < 0.8F) {
            float fold = smooth((progress - 0.35F) / 0.45F);
            float half = radius * stretch;
            pose.translate(0, 0, hinge);
            boxes.color = getKneadedColor(dough, 0, rough);
            boxes.box(-radius * 1.1F, 0, -half, radius * 1.1F, height * 0.5F, 0);
            Breads.flecks(dough.getAdditions(), boxes, 0, -half / 2, half * 0.45F, height * 0.5F, 0);
            pose.translate(0, height * 0.5F, 0);
            pose.mulPose(Axis.XP.rotationDegrees(-180 * fold));
            boxes.color = getKneadedColor(dough, LUMP_LAYERS - 1, rough);
            boxes.box(-radius * 1.09F, -height * 0.5F, 0, radius * 1.09F, 0, half * 0.98F);
            // The underside, which comes out on top
            Breads.flecks(dough.getAdditions(), boxes, 0, half / 2, half * 0.45F, -height * 0.5F - Breads.FLECK_HEIGHT, 10);
        } else {
            float settle = smooth((progress - 0.8F) / 0.2F);
            pose.translate(0, 0, Mth.lerp(settle, hinge - radius * stretch / 2, 0));
            pose.scale(Mth.lerp(settle, 1.1F, 1), 1, Mth.lerp(settle, stretch / 2, 1));
            lump(dough, boxes, radius, height, rough);
        }
        pose.popPose();
    }

    /** A rounded lump, with bits sticking out as long as it is rough. */
    private static void lump(DoughBlockEntity dough, Boxes boxes, float radius, float height, float rough) {
        for (int i = 0; i < LUMP_LAYERS; i++) {
            boxes.color = getKneadedColor(dough, i, rough);
            boxes.round(radius * LUMP_LAYER_RADIUS[i], height * LUMP_LAYER_TOP[i], height * LUMP_LAYER_TOP[i + 1]);
        }
        if (rough > 0) {
            for (int i = 0; i < 12; i++) {
                float angle = i * 2.4F;
                float distance = radius * (0.35F + 0.65F * Boxes.random(i));
                float size = 0.06F * rough * (0.6F + 0.8F * Boxes.random(i + 40));
                float x = Mth.cos(angle) * distance;
                float z = Mth.sin(angle) * distance;
                float y = height * (1.05F - 0.6F * distance / radius);
                boxes.color = getKneadedColor(dough, i % LUMP_LAYERS, rough);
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
                    Mth.sin(angle) * distance * radius, Breads.fleckSize(seed), Breads.FLECK_HEIGHT);
        }
    }

    // Shaping

    private static void renderShaped(DoughBlockEntity dough, Boxes boxes, float progress) {
        float spread = smooth(progress);
        int balls = dough.getBalls();
        TextureAtlasSprite texture = Boxes.sprite(dough.getGrind(), dough.isSmooth() ? "dough_smooth" : "dough_shaggy");
        boxes.sprite = texture;
        int color = dough.getBlend().getColor();
        float lift = dough.getBlend().getLift();
        boxes.color = color;
        float risen = dough.getRisen();
        float flat = Breads.getFlatHeight(dough.isBig(), risen, 0);
        float flatRadius = Breads.FLAT_DOUGH_RADIUS[dough.isBig() ? 1 : 0];

        if (dough.isBig()) {
            Breads.flatten(boxes, 0, 0, getLumpRadius(dough, balls), getLumpHeight(dough, balls), flatRadius, flat, spread);
            // The same pieces as on the small ones, over four times the room
            for (int i = 0; i < 4; i++) {
                float angle = Mth.PI * 0.25F + i * Mth.HALF_PI;
                Breads.flecks(dough.getAdditions(), boxes, Mth.cos(angle) * 0.18F * spread, Mth.sin(angle) * 0.18F * spread,
                        Mth.lerp(spread, 0.08F, 0.17F), Mth.lerp(spread, getLumpHeight(dough, balls), flat), i * 20);
            }
            return;
        }

        if (dough.getShape() == DoughShape.LOAF) {
            int loaves = balls / DoughShape.LOAF.getBalls(false);
            for (int i = 0; i < loaves; i++) {
                boxes.pose.pushPose();
                boxes.pose.translate((i - (loaves - 1) / 2F) * 0.42F * spread, 0, 0);
                Breads.loaf(dough.getAdditions(), boxes, Mth.lerp(spread, getLumpRadius(dough, 2), Breads.getLoafRadius(risen, 0, lift)),
                        Mth.lerp(spread, getLumpHeight(dough, 2), Breads.getLoafHeight(risen, 0, lift)), !dough.isSmooth(), boxes.color, i * 20);
                boxes.pose.popPose();
            }
            return;
        }

        // Each piece starts as its share of the lump, near the middle
        float startRadius = getLumpRadius(dough, 1);
        float startHeight = getLumpHeight(dough, 1);
        for (int i = 0; i < balls; i++) {
            if (dough.getShape() == DoughShape.TWIST) {
                float x = (i - (balls - 1) / 2F) * 0.2F * spread;
                boxes.pose.pushPose();
                boxes.pose.translate(x, 0, 0);
                boxes.sprite = texture;
                twist(dough, boxes, startRadius, startHeight, spread, i * 20);
                // The stick slides in from the near end
                boxes.sprite = Boxes.sprite(ResourceLocation.withDefaultNamespace("block/spruce_planks"));
                boxes.color = Boxes.WHITE;
                float slide = (1 - spread) * 0.2F;
                boxes.box(-0.022F, 0.04F, -0.1F, 0.022F, 0.084F, 0.44F - slide);
                boxes.color = color;
                boxes.pose.popPose();
            } else {
                float angle = Mth.PI * (balls == 4 ? 0.25F : 0) + i * Mth.TWO_PI / balls;
                float distance = balls == 1 ? 0 : balls == 2 ? 0.2F : balls == 3 ? 0.235F : 0.29F;
                float x = Mth.cos(angle) * distance * spread;
                float z = Mth.sin(angle) * distance * spread;
                boxes.sprite = texture;
                Breads.flatten(boxes, x, z, startRadius, startHeight, flatRadius, flat, spread);
                Breads.flecks(dough.getAdditions(), boxes, x, z, Mth.lerp(spread, startRadius, flatRadius) * 0.75F, Mth.lerp(spread, startHeight, flat), i * 20);
            }
        }
    }

    /** A rope of dough wound round the stick, drawn as slanted turns that slide apart. */
    private static void twist(DoughBlockEntity dough, Boxes boxes, float fromRadius, float fromHeight, float spread, int seed) {
        List<Item> additions = dough.getAdditions();
        TextureAtlasSprite texture = boxes.sprite;
        int turns = 5;
        float fat = 0.7F + 0.3F * Breads.getPuff(dough.getRisen());
        float width = Mth.lerp(spread, fromRadius, 0.07F * fat);
        float height = Mth.lerp(spread, fromHeight, 0.125F * fat);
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
                boxes.fleck(additions.get(fleck % additions.size()), number, width * 0.6F * (fleck / 1.5F - 1 + 0.6F * Boxes.random(number)),
                        height, length * (Boxes.random(number + 9) - 0.5F), Breads.fleckSize(number) * 0.8F, Breads.FLECK_HEIGHT);
            }
            boxes.pose.popPose();
        }
    }

    private static float smooth(float t) {
        return t * t * (3 - 2 * t);
    }

}
