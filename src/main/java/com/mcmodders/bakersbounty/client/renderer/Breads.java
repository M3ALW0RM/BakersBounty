package com.mcmodders.bakersbounty.client.renderer;

import com.mcmodders.bakersbounty.dough.Bake;
import com.mcmodders.bakersbounty.dough.Blend;
import com.mcmodders.bakersbounty.dough.DoughTraits;
import com.mcmodders.bakersbounty.items.BreadItem;
import com.mcmodders.foodways.Foodways;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Draws shaped dough and bread, the same wherever it lies. */
final class Breads {

    private static final int FLECKS = 6;
    static final float FLECK_HEIGHT = 0.007F;

    // Loaves by how far they had risen: not at all, fully, and spread out flat (see Rise)
    private static final float[] LOAF_DOUGH_RADIUS = {0.145F, 0.172F, 0.185F};
    private static final float[] LOAF_DOUGH_HEIGHT = {0.13F, 0.22F, 0.105F};
    private static final float[] LOAF_RADIUS = {0.152F, 0.182F, 0.187F};
    private static final float[] LOAF_HEIGHT = {0.16F, 0.32F, 0.145F};

    // The crust's color by how far it is baked (see Bake). It turns fastest where one kind becomes the next
    private static final float[] BAKED = {0, 0.5F, 0.65F, 0.92F, 1.05F, 1.5F, 1.65F, 2};
    private static final int[] CRUST = {0xFFFFFFFF, 0xFFFBEBC8, 0xFFF6D9A0, 0xFFF1CB84, 0xFFE2A244, 0xFFD08A34, 0xFFA05C28, 0xFF80421C};
    private static final int CRUMB = 0xFFFFF3D6;

    private Breads() {
    }

    /**
     * How big the loaf is, from shaped dough at 0 to golden bread at 1.
     *
     * @param lift how well its grain climbs (see Grain). What doesn't climb spreads, though in an oven there is little room
     */
    static float getLoafRadius(float risen, float baked, float lift) {
        return (1 + (1 - lift) * Mth.lerp(baked, 0.4F, 0.12F)) * Mth.lerp(baked, byRise(LOAF_DOUGH_RADIUS, risen), byRise(LOAF_RADIUS, risen));
    }

    static float getLoafHeight(float risen, float baked, float lift) {
        return lift * Mth.lerp(baked, byRise(LOAF_DOUGH_HEIGHT, risen), byRise(LOAF_HEIGHT, risen));
    }

    /** How many times as thick flat dough is once it has risen. */
    static float getPuff(float risen) {
        return risen <= 1 ? 1 + risen : 2 - 0.35F * (risen - 1);
    }

    private static float byRise(float[] sizes, float risen) {
        return risen <= 1 ? Mth.lerp(risen, sizes[0], sizes[1]) : Mth.lerp((risen - 1) / 2, sizes[1], sizes[2]);
    }

    static int getCrustColor(float baked, Blend blend) {
        return FastColor.ARGB32.multiply(getCrustColor(baked), blend.getColor());
    }

    private static int getCrustColor(float baked) {
        for (int i = 1; i < BAKED.length; i++) {
            if (baked < BAKED[i]) {
                return FastColor.ARGB32.lerp((baked - BAKED[i - 1]) / (BAKED[i] - BAKED[i - 1]), CRUST[i - 1], CRUST[i]);
            }
        }
        return CRUST[CRUST.length - 1];
    }

    /** A loaf on the table, with the part that is eaten cut off. */
    static void renderLoaf(ItemStack stack, float eaten, PoseStack pose, MultiBufferSource buffers, int light) {
        Boxes boxes = new Boxes(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS)), light);
        DoughTraits traits = DoughTraits.of(stack);
        boxes.sprite = Boxes.sprite(((BreadItem) stack.getItem()).getGrind(), traits.rustic() ? "dough_shaggy" : "dough_smooth");
        float baked = Bake.of(stack).getTypical();
        boxes.color = getCrustColor(baked - 0.1F, traits.blend());
        boxes.insideColor = CRUMB;
        float radius = getLoafRadius(traits.getRisen(), 1, traits.blend().getLift());
        boxes.cutAt = radius * (1 - 2 * eaten);
        loaf(DoughTraits.getAdditions(traits.dish()), boxes, radius, getLoafHeight(traits.getRisen(), 1, traits.blend().getLift()), traits.rustic(), getCrustColor(baked, traits.blend()), 0);
    }

    /** A domed loaf. The top browns first, so it has its own color. */
    static void loaf(List<Item> additions, Boxes boxes, float radius, float height, boolean rustic, int topColor, int seed) {
        int sideColor = boxes.color;
        boxes.round(radius * 0.9F, 0, height * 0.16F);
        boxes.round(radius, height * 0.16F, height * 0.52F);
        boxes.round(radius * 0.88F, height * 0.52F, height * 0.74F);
        boxes.color = topColor;
        boxes.round(radius * 0.68F, height * 0.74F, height * 0.9F);
        boxes.round(radius * 0.4F, height * 0.9F, height);
        if (rustic) {
            for (int i = 0; i < 9; i++) {
                float angle = (seed + i) * 2.4F;
                float distance = radius * (0.3F + 0.6F * Boxes.random(seed + i));
                float size = 0.02F + 0.012F * Boxes.random(seed + i + 40);
                float x = Mth.cos(angle) * distance;
                float z = Mth.sin(angle) * distance;
                float y = height * (distance < radius * 0.6F ? 0.9F : 0.7F);
                boxes.box(x - size, y - size, z - size, x + size, y + size, z + size);
            }
        }
        // On each of the steps
        int count = additions.size() * FLECKS;
        for (int i = 0; i < count; i++) {
            float angle = (seed + i) * 2.4F;
            float distance = 0.9F * Mth.sqrt((i + 0.5F) / count);
            float y = distance < 0.36F ? 1 : distance < 0.62F ? 0.9F : distance < 0.8F ? 0.74F : 0.52F;
            boxes.fleck(additions.get(i % additions.size()), seed + i, Mth.cos(angle) * distance * radius, y * height,
                    Mth.sin(angle) * distance * radius, fleckSize(seed + i), FLECK_HEIGHT);
        }
        boxes.color = sideColor;
    }

    /** A flat round piece, on its way from one size to another. */
    static void flatten(Boxes boxes, float x, float z, float fromRadius, float fromHeight,
                                float toRadius, float toHeight, float spread) {
        boxes.pose.pushPose();
        boxes.pose.translate(x, 0, z);
        float radius = Mth.lerp(spread, fromRadius, toRadius);
        float height = Mth.lerp(spread, fromHeight, toHeight);
        boxes.round(radius, 0, height * 0.7F);
        boxes.round(radius * 0.86F, height * 0.7F, height);
        boxes.pose.popPose();
    }

    /** Bits of each ingredient on a round, flat piece of dough. */
    static void flecks(List<Item> additions, Boxes boxes, float x, float z, float radius, float y, int seed) {
        int count = additions.size() * FLECKS;
        for (int i = 0; i < count; i++) {
            float angle = (seed + i) * 2.4F;
            float distance = radius * Mth.sqrt((i + 0.5F) / count);
            boxes.fleck(additions.get(i % additions.size()), seed + i, x + Mth.cos(angle) * distance, y, z + Mth.sin(angle) * distance,
                    fleckSize(seed + i), FLECK_HEIGHT);
        }
    }

    static float fleckSize(int seed) {
        return 0.013F + 0.009F * Boxes.random(seed);
    }
}
