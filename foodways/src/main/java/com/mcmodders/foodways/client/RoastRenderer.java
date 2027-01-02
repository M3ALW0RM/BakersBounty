package com.mcmodders.foodways.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

/** Draws what roasts in an oven, standing on the floor of it. */
@FunctionalInterface
public interface RoastRenderer {

    Map<Item, RoastRenderer> CUSTOM = new HashMap<>();
    float FLAT_SIZE = 0.3F;

    /**
     * @param raw     all that lie there, if they roast in piles
     * @param roasted how far it is, where 1 is done. It can go on past that
     */
    void render(ItemStack raw, float roasted, PoseStack pose, MultiBufferSource buffers, int light);

    /** For mods to call during client setup. */
    static void register(Item raw, RoastRenderer renderer) {
        CUSTOM.put(raw, renderer);
    }

    /** Lying there as its icon, unless its mod draws it. */
    static void draw(ItemStack raw, ItemStack now, float roasted, PoseStack pose, MultiBufferSource buffers, int light) {
        RoastRenderer custom = CUSTOM.get(raw.getItem());
        if (custom != null) {
            custom.render(raw, roasted, pose, buffers, light);
            return;
        }
        pose.pushPose();
        pose.translate(0, 0.012F, 0);
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        pose.scale(FLAT_SIZE, FLAT_SIZE, FLAT_SIZE);
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.getItemRenderer().renderStatic(now, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, minecraft.level, 0);
        pose.popPose();
    }
}
