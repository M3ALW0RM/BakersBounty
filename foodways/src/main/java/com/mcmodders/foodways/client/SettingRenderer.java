package com.mcmodders.foodways.client;

import com.mcmodders.foodways.meal.SettingBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

/** Draws each food lying on a small wooden board. It drops when set down, and jolts and shrinks with every bite. */
public class SettingRenderer implements BlockEntityRenderer<SettingBlockEntity> {

    private static final ResourceLocation WOOD = ResourceLocation.withDefaultNamespace("block/stripped_oak_log");
    private static final float BOARD_SIZE = 6.75F / 16;
    private static final float BOARD_HEIGHT = 0.75F / 16;
    private static final float FOOD_SIZE = 0.42F;
    /** How much smaller it is by the last bite. */
    private static final float SHRINK = 0.6F;
    private static final float DROP_TICKS = 4;
    private static final float DROP_HEIGHT = 0.25F;
    private static final float JOLT_TICKS = 6;

    private static final Map<Item, FoodRenderer> CUSTOM = new HashMap<>();

    private final ItemRenderer items;

    /** Draws a food standing on its board, for foods that shouldn't lie there as a flat icon. */
    @FunctionalInterface
    public interface FoodRenderer {
        /** @param eaten how much of it is gone, from 0 to 1 */
        void render(ItemStack food, float eaten, PoseStack pose, MultiBufferSource buffers, int light);
    }

    /** For food mods to call during client setup. */
    public static void register(Item food, FoodRenderer renderer) {
        CUSTOM.put(food, renderer);
    }

    public SettingRenderer(BlockEntityRendererProvider.Context context) {
        items = context.getItemRenderer();
    }

    @Override
    public void render(SettingBlockEntity setting, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        TextureAtlasSprite wood = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(WOOD);
        for (int spot = 0; spot < SettingBlockEntity.SPOTS; spot++) {
            if (setting.getFood(spot).isEmpty()) {
                continue;
            }
            float drop = 1 - Math.min(setting.getTicksSincePlaced(spot, partialTick) / DROP_TICKS, 1);
            float jolt = 1 - Math.min(setting.getTicksSinceBite(spot, partialTick) / JOLT_TICKS, 1);
            pose.pushPose();
            pose.translate(SettingBlockEntity.getX(spot), 0, SettingBlockEntity.getZ(spot));
            // Set down by hand, so never quite straight
            pose.mulPose(Axis.YP.rotationDegrees(Math.floorMod(setting.getBlockPos().hashCode() * 7 + spot * 37, 30) - 15));
            drawBoard(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS)), wood, light);

            pose.translate(0, BOARD_HEIGHT + 0.012F + DROP_HEIGHT * drop * drop, 0);
            pose.mulPose(Axis.ZP.rotationDegrees((float) Math.sin(jolt * Math.PI * 2) * 14 * jolt));
            int bites = setting.getBites(spot);
            FoodRenderer custom = CUSTOM.get(setting.getFood(spot).getItem());
            if (custom != null) {
                custom.render(setting.getFood(spot), (float) bites / setting.getMaxBites(spot), pose, buffers, light);
                pose.popPose();
                continue;
            }
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            float size = FOOD_SIZE * (1 - SHRINK / setting.getMaxBites(spot) * (bites - (bites > 0 ? jolt : 0)));
            pose.scale(size, size, FOOD_SIZE);
            items.renderStatic(setting.getFood(spot), ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, setting.getLevel(), spot);
            pose.popPose();
        }
    }

    private static void drawBoard(PoseStack pose, VertexConsumer buffer, TextureAtlasSprite wood, int light) {
        float half = BOARD_SIZE / 2;
        quad(pose, buffer, wood, light, Direction.UP, BOARD_SIZE, -half, BOARD_HEIGHT, -half, -half, BOARD_HEIGHT, half, half, BOARD_HEIGHT, half, half, BOARD_HEIGHT, -half);
        for (int side = 0; side < 4; side++) {
            quad(pose, buffer, wood, light, Direction.SOUTH, BOARD_HEIGHT, -half, BOARD_HEIGHT, half, -half, 0, half, half, 0, half, half, BOARD_HEIGHT, half);
            pose.mulPose(Axis.YP.rotationDegrees(90));
        }
    }

    /** Four corners, counterclockwise from the top left. */
    private static void quad(PoseStack pose, VertexConsumer buffer, TextureAtlasSprite sprite, int light, Direction face, float height, float... corners) {
        for (int corner = 0; corner < 4; corner++) {
            float u = corner < 2 ? 0 : BOARD_SIZE;
            float v = corner == 0 || corner == 3 ? 0 : height;
            buffer.addVertex(pose.last(), corners[corner * 3], corners[corner * 3 + 1], corners[corner * 3 + 2])
                    .setColor(0xFFFFFFFF)
                    .setUv(sprite.getU(u), sprite.getV(v))
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(pose.last(), face.getStepX(), face.getStepY(), face.getStepZ());
        }
    }
}
