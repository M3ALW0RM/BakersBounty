package com.mcmodders.foodways.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import org.joml.Vector3f;

/** Draws textured boxes for renderers, measured in pixels. */
final class Boxes {

    private Boxes() {
    }

    /** Each side shows the corner of the texture that is as large as it. */
    static void draw(PoseStack pose, VertexConsumer buffer, TextureAtlasSprite sprite, int color, int light,
                     float x1, float y1, float z1, float x2, float y2, float z2) {
        for (Direction side : Direction.values()) {
            // Two directions along the side, so that their cross product points outward
            Vector3f normal = side.step();
            boolean flat = side.getAxis().isVertical();
            Vector3f up = flat ? new Vector3f(0, 0, -side.getStepY()) : new Vector3f(0, 1, 0);
            Vector3f right = new Vector3f(up).cross(normal);
            float width = Math.abs(right.x) * (x2 - x1) + Math.abs(right.z) * (z2 - z1);
            float height = flat ? z2 - z1 : y2 - y1;
            for (int corner = 0; corner < 4; corner++) {
                // Counterclockwise from the top left
                float across = corner < 2 ? -1 : 1;
                float along = corner == 0 || corner == 3 ? 1 : -1;
                float x = pick(normal.x + right.x * across + up.x * along, x1, x2);
                float y = pick(normal.y + right.y * across + up.y * along, y1, y2);
                float z = pick(normal.z + right.z * across + up.z * along, z1, z2);
                buffer.addVertex(pose.last(), x / 16, y / 16, z / 16)
                        .setColor(color)
                        .setUv(sprite.getU(across < 0 ? 0 : Math.min(width / 16, 1)), sprite.getV(along > 0 ? 0 : Math.min(height / 16, 1)))
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(light)
                        .setNormal(pose.last(), normal.x, normal.y, normal.z);
            }
        }
    }

    private static float pick(float side, float low, float high) {
        return side < 0 ? low : high;
    }
}
