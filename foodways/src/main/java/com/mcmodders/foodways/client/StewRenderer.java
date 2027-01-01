package com.mcmodders.foodways.client;

import com.mcmodders.foodways.Dish;
import com.mcmodders.foodways.FoodIngredient;
import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.Part;
import com.mcmodders.foodways.stew.Dumpling;
import com.mcmodders.foodways.stew.StewItem;
import com.mcmodders.foodways.stew.StewPotBlock;
import com.mcmodders.foodways.stew.StewPotBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Draws what is in a pot of stew: water that turns into stew as it cooks, pieces of every ingredient going round in
 * it, dumplings that come up when it is ready, bubbles, and a wooden spoon. Also draws a bowl of stew on the table.
 */
public class StewRenderer implements BlockEntityRenderer<StewPotBlockEntity> {

    private static final ResourceLocation WATER = ResourceLocation.withDefaultNamespace("block/water_still");
    private static final ResourceLocation STEW = Foodways.id("block/stew");
    // Plain white, so that only the color shows
    private static final ResourceLocation PIECE = ResourceLocation.withDefaultNamespace("block/snow");
    private static final ResourceLocation SPOON = ResourceLocation.withDefaultNamespace("block/stripped_oak_log");
    private static final ResourceLocation BOWL = ResourceLocation.withDefaultNamespace("block/spruce_planks");
    private static final float PIXEL = 1 / 16F;
    private static final float POT_RADIUS = 6 * PIXEL;
    private static final float BOWL_RADIUS = 2.2F;
    private static final float BOWL_CORNER = 1.6F;
    private static final int WATER_ALPHA = 0xC0;
    /** Where dumplings float in the pot, in pixels. There is one for each addition, which are two balls of dough. */
    private static final float[][] DUMPLING_PLACES = {{-2.6F, 1.4F}, {2.9F, 2.3F}, {0.6F, -3.2F}, {-3.4F, -2.4F}, {3.6F, -1.3F}, {0.1F, 3.9F}};
    private static final float DUMPLING_IN_POT = 1.15F;
    /** How far below the surface they lie at first, and from when on they come up. */
    private static final float SUNK = 3.2F * PIXEL;
    private static final float RISE_FROM = 0.75F;
    private static final float DUMPLING_IN_BOWL = 0.75F;
    private static final int BUBBLES = 14;
    private static final int QUIET_BUBBLES = 5;
    private static final float BUBBLE_TICKS = 30;
    /** Of one ingredient, floating in the pot. */
    private static final int MAX_PIECES = 5;
    /** How far something that dissolves is cooked when nothing of it is left. */
    private static final float DISSOLVED = 0.6F;
    /** How many fewer of each float in a soup. */
    private static final int SOUP_FEWER_PIECES = 2;
    /** The bottom of the pot shows through a soup a little. */
    private static final float SOUP_ALPHA = 0.8F;
    private static final float HEIGHT_STEP = 0.03F * PIXEL;
    /** The pieces in a bowl each have a place in a grid this wide. */
    private static final int BOWL_PLACES = 4;
    private static final float DROP_TICKS = 6;
    private static final float DROP_HEIGHT = 0.6F;

    public StewRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(StewPotBlockEntity pot, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        List<Dish.Ingredient> ingredients = pot.getDish().ingredients();
        if (pot.getWater() == 0) {
            return;
        }
        Level level = pot.getLevel();
        float angle = pot.getAngle(partialTick);
        float time = level.getGameTime() % 24000 + partialTick;

        pose.pushPose();
        pose.translate(0.5F, pot.getSurface(), 0.5F);

        VertexConsumer solid = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
        List<Dish.Ingredient> cooked = ingredients.stream().map(ingredient -> StewItem.cook(level, ingredient)).toList();
        // The color comes out of the ingredients as they cook, and thickens the water
        int stew = FastColor.ARGB32.opaque(IngredientColors.getBroth(cooked, pot::getCooked));
        boolean soup = StewItem.isSoup(pot.getDish());
        float thick = 0;
        int dumplings = 0;
        for (int i = 0; i < ingredients.size(); i++) {
            thick = Math.max(thick, pot.getCooked(i));
            float fall = i == ingredients.size() - 1 ? 1 - Math.min(pot.getTicksSinceAdded(partialTick) / DROP_TICKS, 1) : 0;
            if (Dumpling.is(ingredients.get(i))) {
                float sunk = SUNK * (1 - Mth.clamp((pot.getCooked(i) - RISE_FROM) / (1 - RISE_FROM), 0, 1));
                float[] place = DUMPLING_PLACES[dumplings % DUMPLING_PLACES.length];
                pose.pushPose();
                pose.mulPose(Axis.YP.rotationDegrees(-angle * 0.8F));
                pose.translate(place[0] * PIXEL, DROP_HEIGHT * fall * fall - sunk + Mth.sin(time * 0.08F) * 0.15F * PIXEL, place[1] * PIXEL);
                pose.mulPose(Axis.YP.rotationDegrees(random(dumplings + 70) * 90));
                drawDumpling(pose, solid, light, ingredients.get(i), stew, pot.getCooked(i), DUMPLING_IN_POT, dumplings);
                pose.popPose();
                dumplings++;
                continue;
            }
            drawPieces(pose, solid, light, ingredients.get(i), cooked.get(i), stew, soup, pot.getCooked(i), i, angle, time, DROP_HEIGHT * fall * fall);
        }
        if (thick > 0 && pot.getBlockState().getValue(StewPotBlock.LIT)) {
            drawBubbles(pose, solid, light, stew, pot.isStirred() && !pot.isReady() ? BUBBLES : QUIET_BUBBLES, time);
        }
        if (!ingredients.isEmpty()) {
            drawSpoon(pose, solid, light, angle);
        }

        VertexConsumer liquid = buffers.getBuffer(Sheets.translucentCullBlockSheet());
        if (thick < 1) {
            int color = BiomeColors.getAverageWaterColor(level, pot.getBlockPos());
            drawSurface(pose, liquid, light, sprite(WATER), FastColor.ARGB32.color(Math.round(WATER_ALPHA * (1 - thick)), color), -POT_RADIUS, -POT_RADIUS, POT_RADIUS, POT_RADIUS, 0, 0);
        }
        if (thick > 0) {
            drawSurface(pose, liquid, light, sprite(STEW), FastColor.ARGB32.color(Math.round(255 * Mth.sqrt(thick) * (soup ? SOUP_ALPHA : 1)), stew), -POT_RADIUS, -POT_RADIUS, POT_RADIUS, POT_RADIUS, angle, 0.002F);
        }
        pose.popPose();
    }

    /** Pieces of one ingredient, floating. What dissolves gets smaller until it is gone. */
    private static void drawPieces(PoseStack pose, VertexConsumer buffer, int light, Dish.Ingredient raw, Dish.Ingredient cooked,
                                   int stew, boolean soup, float done, int number, float angle, float time, float height) {
        boolean dissolves = StewItem.is(raw, Foodways.DISSOLVES);
        boolean small = dissolves || raw.item().map(FoodIngredient::get).filter(kind -> kind.part() == Part.ACCENT).isPresent();
        int count = (small ? MAX_PIECES : MAX_PIECES - 1) - (soup ? SOUP_FEWER_PIECES : 0);
        float size = (small ? 0.45F : 1) * PIXEL * (dissolves ? 1 - done / DISSOLVED : 1);
        if (size <= 0) {
            return;
        }
        TextureAtlasSprite sprite = sprite(PIECE);
        for (int i = 0; i < count; i++) {
            int seed = number * 17 + i * 5 + 3;
            float out = (1.2F + 3.4F * Mth.sqrt(random(seed))) * PIXEL;
            // Those near the middle go round faster
            float turn = random(seed + 1) * 360 + angle * (1.25F - out * 1.6F);
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(-turn));
            // Every top has a height of its own and they all bob together, or pieces that overlap would flicker
            float top = size * 0.6F + (number * MAX_PIECES + i) * HEIGHT_STEP;
            pose.translate(out, height * (0.7F + 0.6F * random(seed + 3)) + Mth.sin(time * 0.08F) * 0.15F * PIXEL, 0);
            pose.mulPose(Axis.YP.rotationDegrees(random(seed + 4) * 90));
            int color = FastColor.ARGB32.lerp(done, IngredientColors.get(raw, i), IngredientColors.getStewed(cooked, i, stew));
            drawBox(pose, buffer, light, sprite, color, -size, -size, -size, size, top, size);
            pose.popPose();
        }
    }

    /** A round bit of dough with flecks of what is mixed into it. Sticks out above the pieces around it. */
    private static void drawDumpling(PoseStack pose, VertexConsumer buffer, int light, Dish.Ingredient dumpling, int stew, float done, float scale, int number) {
        TextureAtlasSprite sprite = sprite(PIECE);
        int color = FastColor.ARGB32.lerp(done, IngredientColors.get(dumpling, 0), IngredientColors.getStewed(dumpling, 0, stew));
        float unit = scale * PIXEL;
        // Each has a height of its own, like the pieces
        float top = 1.7F * unit + number * HEIGHT_STEP;
        drawBox(pose, buffer, light, sprite, color, -1.3F * unit, -unit, -0.9F * unit, 1.3F * unit, top - 0.4F * unit, 0.9F * unit);
        drawBox(pose, buffer, light, sprite, color, -0.9F * unit, -unit, -1.3F * unit, 0.9F * unit, top - 0.45F * unit, 1.3F * unit);
        drawBox(pose, buffer, light, sprite, color, -0.8F * unit, 0, -0.8F * unit, 0.8F * unit, top, 0.8F * unit);
        List<Dish.Ingredient> flecks = dumpling.additions();
        for (int i = 0; i < 4 && !flecks.isEmpty(); i++) {
            float x = (i % 2 - 0.5F + 0.3F * (random(number * 11 + i) - 0.5F)) * 0.8F * unit;
            float z = (i / 2 - 0.5F + 0.3F * (random(number * 11 + i + 50) - 0.5F)) * 0.8F * unit;
            float size = 0.2F * unit;
            drawBox(pose, buffer, light, sprite, IngredientColors.get(flecks.get(i % flecks.size()), i), x - size, top - size, z - size, x + size, top + 0.1F * unit, z + size);
        }
    }

    /** Each one swells and bursts, and comes back somewhere else. */
    private static void drawBubbles(PoseStack pose, VertexConsumer buffer, int light, int stew, int count, float time) {
        TextureAtlasSprite sprite = sprite(PIECE);
        int color = FastColor.ARGB32.lerp(0.25F, stew, 0xFFFFFFFF);
        for (int i = 0; i < count; i++) {
            float age = time / BUBBLE_TICKS + random(i);
            int seed = i * 131 + Mth.floor(age) % 100;
            float size = Mth.lerp(Mth.sqrt(Mth.frac(age)), 0.15F, 0.5F + 0.4F * random(seed)) * PIXEL;
            float x = (random(seed + 7) - 0.5F) * 10 * PIXEL;
            float z = (random(seed + 13) - 0.5F) * 10 * PIXEL;
            drawBox(pose, buffer, light, sprite, color, x - size, -size, z - size, x + size, size * 0.7F, z + size);
        }
    }

    /** Leans on the rim and goes round with the stew. */
    private static void drawSpoon(PoseStack pose, VertexConsumer buffer, int light, float angle) {
        TextureAtlasSprite sprite = sprite(SPOON);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-angle - 40));
        pose.translate(1.5F * PIXEL, 0, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(-22));
        drawBox(pose, buffer, light, sprite, 0xFFFFFFFF, -0.5F * PIXEL, -3 * PIXEL, -0.5F * PIXEL, 0.5F * PIXEL, 11 * PIXEL, 0.5F * PIXEL);
        pose.popPose();
    }

    /** For {@link SettingRenderer}. */
    static void renderBowl(ItemStack stew, float eaten, PoseStack pose, MultiBufferSource buffers, int light) {
        VertexConsumer solid = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
        TextureAtlasSprite wood = sprite(BOWL);
        drawBox(pose, solid, light, wood, 0xFFFFFFFF, -1.4F * PIXEL, 0, -1.4F * PIXEL, 1.4F * PIXEL, 0.6F * PIXEL, 1.4F * PIXEL);
        drawBox(pose, solid, light, wood, 0xFFFFFFFF, -BOWL_CORNER * PIXEL, 0.6F * PIXEL, -BOWL_CORNER * PIXEL, BOWL_CORNER * PIXEL, 1.1F * PIXEL, BOWL_CORNER * PIXEL);
        for (int side = 0; side < 4; side++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(side * 90));
            // One side of the floor, one side of the wall and one of its corners
            drawBox(pose, solid, light, wood, 0xFFFFFFFF, -BOWL_CORNER * PIXEL, 0.6F * PIXEL, BOWL_CORNER * PIXEL, BOWL_CORNER * PIXEL, 1.1F * PIXEL, BOWL_RADIUS * PIXEL);
            drawBox(pose, solid, light, wood, 0xFFFFFFFF, -BOWL_CORNER * PIXEL, 0.8F * PIXEL, BOWL_RADIUS * PIXEL, BOWL_CORNER * PIXEL, 2.7F * PIXEL, (BOWL_RADIUS + 0.5F) * PIXEL);
            drawBox(pose, solid, light, wood, 0xFFFFFFFF, BOWL_CORNER * PIXEL, 0.8F * PIXEL, BOWL_CORNER * PIXEL, BOWL_RADIUS * PIXEL, 2.7F * PIXEL, BOWL_RADIUS * PIXEL);
            pose.popPose();
        }
        Dish dish = stew.getOrDefault(Foodways.DISH, new Dish(List.of()));
        Level level = Minecraft.getInstance().level;
        if (level == null || eaten >= 1) {
            return;
        }
        List<Dish.Ingredient> cooked = dish.ingredients().stream().map(ingredient -> StewItem.cook(level, ingredient)).toList();
        pose.pushPose();
        pose.translate(0, (2.2F - 1.4F * eaten) * PIXEL, 0);
        int color = IngredientColors.getBroth(cooked);
        List<Dish.Ingredient> dumplings = cooked.stream().filter(Dumpling::is).toList();
        for (int i = 0; i < dumplings.size(); i++) {
            // They are eaten one after the other
            if (eaten * (dumplings.size() + 1) >= i + 1) {
                continue;
            }
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(360F * i / dumplings.size() + 30));
            pose.translate(dumplings.size() == 1 ? 0.3F * PIXEL : 1.2F * PIXEL, -0.4F * PIXEL, 0);
            drawDumpling(pose, solid, light, dumplings.get(i), color, 1, DUMPLING_IN_BOWL, i);
            pose.popPose();
        }
        for (int i = 0; i < cooked.size(); i++) {
            if (Dumpling.is(cooked.get(i))) {
                continue;
            }
            for (int piece = 0; piece < 2 && !StewItem.is(cooked.get(i), Foodways.DISSOLVES); piece++) {
                int number = i * 2 + piece;
                // Fewer are left with every bite
                if (random(number * 7 + 5) < eaten) {
                    continue;
                }
                // 7 and 16 share no factor, so no two pieces get the same place
                int place = (number * 7 + 5) % (BOWL_PLACES * BOWL_PLACES);
                float size = 0.38F * PIXEL;
                float x = (place % BOWL_PLACES - 1.5F) * 0.85F * PIXEL;
                float z = (place / BOWL_PLACES - 1.5F) * 0.85F * PIXEL;
                float top = (0.15F + 0.3F * random(number * 7 + 6)) * PIXEL;
                drawBox(pose, solid, light, sprite(PIECE), IngredientColors.getStewed(cooked.get(i), piece, color), x - size, -size, z - size, x + size, top, z + size);
            }
        }
        // Three strips side by side, so that it is as round as the bowl
        for (int strip = -1; strip <= 1; strip++) {
            float x0 = (strip < 0 ? -BOWL_RADIUS : strip == 0 ? -BOWL_CORNER : BOWL_CORNER) * PIXEL;
            float x1 = (strip < 0 ? -BOWL_CORNER : strip == 0 ? BOWL_CORNER : BOWL_RADIUS) * PIXEL;
            float z = (strip == 0 ? BOWL_RADIUS : BOWL_CORNER) * PIXEL;
            drawSurface(pose, solid, light, sprite(STEW), color, x0, -z, x1, z, 0, 0);
        }
        pose.popPose();
    }

    /** A rectangle seen from above. Its picture is turned by the angle, but not the rectangle itself. */
    private static void drawSurface(PoseStack pose, VertexConsumer buffer, int light, TextureAtlasSprite sprite, int color, float x0, float z0, float x1, float z1, float angle, float y) {
        // The largest one, the pot, fits in the picture whichever way that is turned
        float scale = 0.35F / POT_RADIUS;
        float cos = Mth.cos(angle * Mth.DEG_TO_RAD) * scale;
        float sin = Mth.sin(angle * Mth.DEG_TO_RAD) * scale;
        float[][] corners = {{x0, z0}, {x0, z1}, {x1, z1}, {x1, z0}};
        for (float[] corner : corners) {
            float x = corner[0];
            float z = corner[1];
            vertex(pose, buffer, light, sprite, color, x, y, z, 0.5F + x * cos + z * sin, 0.5F + z * cos - x * sin, 0, 1, 0);
        }
    }

    private static void drawBox(PoseStack pose, VertexConsumer buffer, int light, TextureAtlasSprite sprite, int color,
                                float x0, float y0, float z0, float x1, float y1, float z1) {
        float width = x1 - x0;
        float height = y1 - y0;
        float depth = z1 - z0;
        quad(pose, buffer, light, sprite, color, width, depth, 0, 1, 0, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
        quad(pose, buffer, light, sprite, color, width, depth, 0, -1, 0, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1);
        quad(pose, buffer, light, sprite, color, width, height, 0, 0, -1, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0);
        quad(pose, buffer, light, sprite, color, width, height, 0, 0, 1, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1);
        quad(pose, buffer, light, sprite, color, depth, height, -1, 0, 0, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1);
        quad(pose, buffer, light, sprite, color, depth, height, 1, 0, 0, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0);
    }

    /** Four corners, counterclockwise from the top left. */
    private static void quad(PoseStack pose, VertexConsumer buffer, int light, TextureAtlasSprite sprite, int color, float width, float height,
                             float normalX, float normalY, float normalZ, float... corners) {
        for (int corner = 0; corner < 4; corner++) {
            float u = corner < 2 ? 0 : Math.min(width, 1);
            float v = corner == 0 || corner == 3 ? 0 : Math.min(height, 1);
            vertex(pose, buffer, light, sprite, color, corners[corner * 3], corners[corner * 3 + 1], corners[corner * 3 + 2], u, v, normalX, normalY, normalZ);
        }
    }

    private static void vertex(PoseStack pose, VertexConsumer buffer, int light, TextureAtlasSprite sprite, int color,
                               float x, float y, float z, float u, float v, float normalX, float normalY, float normalZ) {
        buffer.addVertex(pose.last(), x, y, z)
                .setColor(color)
                .setUv(sprite.getU(u), sprite.getV(v))
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose.last(), normalX, normalY, normalZ);
    }

    private static TextureAtlasSprite sprite(ResourceLocation texture) {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(texture);
    }

    /** A fixed number from 0 to 1 for each seed, so nothing jumps around between frames. Above about 15000 it is always the same one. */
    private static float random(int seed) {
        return Mth.frac(Mth.sin(seed * 12.9898F + 4.1F) * 43758.547F);
    }
}
