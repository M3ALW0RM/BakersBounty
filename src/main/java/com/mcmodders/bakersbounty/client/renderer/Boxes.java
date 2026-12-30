package com.mcmodders.bakersbounty.client.renderer;

import com.mcmodders.bakersbounty.BakersBounty;
import com.mcmodders.bakersbounty.dough.Grind;
import com.mcmodders.foodways.Dish;
import com.mcmodders.foodways.client.IngredientColors;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import org.joml.Vector2f;

import javax.annotation.Nullable;

/** Draws boxes centered on the block. The texture follows the position, so boxes that overlap still match. */
class Boxes {

    static final int WHITE = 0xFFFFFFFF;
    private static final float ABOVE = 0.0012F;

    final PoseStack pose;
    private final VertexConsumer buffer;
    private final int light;
    TextureAtlasSprite sprite;
    int color = WHITE;
    /** How far a picture seen from above reaches along x and z. It is laid over the boxes, down their sides too. Null for none. */
    @Nullable
    Vector2f picture;
    /** Everything past this x is cut off, and the cut shows the color inside. */
    float cutAt = Float.MAX_VALUE;
    int insideColor = WHITE;

    Boxes(PoseStack pose, VertexConsumer buffer, int light) {
        this.pose = pose;
        this.buffer = buffer;
        this.light = light;
    }

    static TextureAtlasSprite sprite(ResourceLocation texture) {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(texture);
    }

    /** Flour or dough of this grind, such as "dough_smooth". */
    static TextureAtlasSprite sprite(Grind grind, String part) {
        return sprite(ResourceLocation.fromNamespaceAndPath(BakersBounty.MODID, "block/" + grind.key() + "_" + part));
    }

    /** A fixed number from 0 to 1 for each seed, so nothing jumps around between frames. */
    static float random(int seed) {
        return Mth.frac(Mth.sin(seed * 12.9898F + 4.1F) * 43758.547F);
    }

    /** A bit of an ingredient, standing on y. */
    void fleck(Dish.Ingredient ingredient, int seed, float x, float y, float z, float size, float height) {
        if (x > cutAt) {
            return;
        }
        TextureAtlasSprite spriteBefore = sprite;
        int colorBefore = color;
        // Plain white, so that only the color shows
        sprite = sprite(ResourceLocation.withDefaultNamespace("block/snow"));
        color = IngredientColors.get(ingredient, seed);
        box(x - size, y, z - size, x + size, y + height, z + size);
        sprite = spriteBefore;
        color = colorBefore;
    }

    /** A slab with stepped corners, as round as it gets with boxes. */
    void round(float radius, float bottom, float top) {
        ring(radius, 0, bottom, top);
    }

    /** The same slab, longer one way than the other. */
    void oval(float radiusX, float radiusZ, float bottom, float top) {
        box(-radiusX * 0.78F, bottom, -radiusZ * 0.78F, radiusX * 0.78F, top, radiusZ * 0.78F);
        for (int side = -1; side <= 1; side += 2) {
            strip(side * radiusX * 0.78F, side * radiusX, -radiusZ * 0.42F, radiusZ * 0.42F, bottom, top);
            box(-radiusX * 0.42F, bottom, Math.min(side * radiusZ * 0.78F, side * radiusZ),
                    radiusX * 0.42F, top, Math.max(side * radiusZ * 0.78F, side * radiusZ));
        }
    }

    /** Whether such a slab with a radius of 1 reaches this far out. */
    static boolean isInOval(float x, float z) {
        float longer = Math.max(Math.abs(x), Math.abs(z));
        return longer <= 0.78F || longer <= 1 && Math.min(Math.abs(x), Math.abs(z)) <= 0.42F;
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
        if (x0 >= cutAt) {
            return;
        }
        boolean cut = x1 >= cutAt;
        x1 = Math.min(x1, cutAt);
        if (picture != null) {
            // Just outside the box it covers
            x0 -= ABOVE;
            z0 -= ABOVE;
            x1 += cut ? 0 : ABOVE;
            y1 += ABOVE;
            z1 += ABOVE;
        }
        // top, bottom, then the four sides
        quad(0, 1, 0, x0, y1, z0, x0, z0, x0, y1, z1, x0, z1, x1, y1, z1, x1, z1, x1, y1, z0, x1, z0);
        quad(0, -1, 0, x0, y0, z1, x0, z1, x0, y0, z0, x0, z0, x1, y0, z0, x1, z0, x1, y0, z1, x1, z1);
        quad(0, 0, -1, x1, y1, z0, x1, -y1, x1, y0, z0, x1, -y0, x0, y0, z0, x0, -y0, x0, y1, z0, x0, -y1);
        quad(0, 0, 1, x0, y1, z1, x0, -y1, x0, y0, z1, x0, -y0, x1, y0, z1, x1, -y0, x1, y1, z1, x1, -y1);
        quad(-1, 0, 0, x0, y1, z0, z0, -y1, x0, y0, z0, z0, -y0, x0, y0, z1, z1, -y0, x0, y1, z1, z1, -y1);
        if (cut && picture != null) {
            return;
        }
        int outside = color;
        color = cut ? insideColor : outside;
        quad(1, 0, 0, x1, y1, z1, z1, -y1, x1, y0, z1, z1, -y0, x1, y0, z0, z0, -y0, x1, y1, z0, z0, -y1);
        color = outside;
    }

    /** Four corners, each as x, y, z, u, v. */
    private void quad(float normalX, float normalY, float normalZ, float... corners) {
        for (int i = 0; i < corners.length; i += 5) {
            float u = picture == null ? corners[i + 3] : corners[i] / picture.x / 2;
            float v = picture == null ? corners[i + 4] : corners[i + 2] / picture.y / 2;
            buffer.addVertex(pose.last(), corners[i], corners[i + 1], corners[i + 2])
                    .setColor(color)
                    .setUv(sprite.getU(Mth.clamp(u + 0.5F, 0, 1)), sprite.getV(Mth.clamp(v + 0.5F, 0, 1)))
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(pose.last(), normalX, normalY, normalZ);
        }
    }
}
