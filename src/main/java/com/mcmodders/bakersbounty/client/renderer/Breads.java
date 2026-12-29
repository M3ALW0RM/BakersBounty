package com.mcmodders.bakersbounty.client.renderer;

import com.mcmodders.bakersbounty.dough.Bake;
import com.mcmodders.bakersbounty.dough.Blend;
import com.mcmodders.bakersbounty.dough.DoughShape;
import com.mcmodders.bakersbounty.dough.DoughTraits;
import com.mcmodders.bakersbounty.dough.Grind;
import com.mcmodders.bakersbounty.dough.Scoring;
import com.mcmodders.bakersbounty.items.BreadItem;
import com.mcmodders.foodways.Foodways;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.List;

/** Draws shaped dough and bread, the same wherever it lies. */
final class Breads {

    private static final int FLECKS = 6;
    private static final int TURNS = 5;
    private static final float TWIST_ON_BOARD = 0.6F;
    static final float FLECK_HEIGHT = 0.007F;

    // Loaves by how far they had risen: not at all, fully, and spread out flat (see Rise)
    private static final float[] LOAF_DOUGH_RADIUS = {0.135F, 0.15F, 0.163F};
    private static final float[] LOAF_DOUGH_HEIGHT = {0.1F, 0.135F, 0.08F};
    private static final float[] LOAF_RADIUS = {0.138F, 0.16F, 0.167F};
    private static final float[] LOAF_HEIGHT = {0.115F, 0.19F, 0.1F};

    // The steps of a loaf above its foot, from the top down: how far out each reaches, and how high
    private static final float[] LOAF_LAYERS = {0.4F, 0.68F, 0.88F, 1};
    private static final float[] LOAF_LAYER_TOPS = {1, 0.9F, 0.74F, 0.52F};
    /** The shadow in a fresh cut. */
    private static final int CUT_DOUGH = 0xFFB99A6B;

    // Flatbread, small and big. The sizes are for dough on a block, in the oven and on the board at a meal,
    // where a big one has less room
    static final float[] FLAT_DOUGH_RADIUS = {0.18F, 0.4F};
    static final float[] FLAT_OVEN_RADIUS = {0.172F, 0.35F};
    private static final float[] FLAT_BOARD_RADIUS = {0.15F, 0.21F};
    private static final float[] FLAT_DOUGH_HEIGHT = {0.038F, 0.05F};
    private static final float[] FLAT_HEIGHT = {0.042F, 0.055F};

    // The crust's color by how far it is baked (see Bake). It turns fastest where one kind becomes the next
    private static final float[] BAKED = {0, 0.5F, 0.65F, 0.92F, 1.05F, 1.5F, 1.65F, 2};
    private static final int[] CRUST = {0xFFFFFFFF, 0xFFFBEBC8, 0xFFF6D9A0, 0xFFF1CB84, 0xFFE2A244, 0xFFD08A34, 0xFFA05C28, 0xFF80421C};
    private static final int CRUMB = 0xFFFFF3D6;

    private Breads() {
    }

    /**
     * What a loaf of any shape looks like, apart from how far it is baked.
     *
     * @param risen as in Rise
     */
    record Look(DoughShape shape, Blend blend, boolean rustic, List<Item> additions, float risen, @Nullable Scoring scoring) {

        static Look of(DoughShape shape, DoughTraits traits) {
            return new Look(shape, traits.blend(), traits.rustic(), DoughTraits.getAdditions(traits.dish()), traits.getRisen(), traits.scoring());
        }

        /** From shaped dough at 0 to golden bread at 1. What doesn't climb spreads, though in an oven there is little room. */
        Size getSize(float grown) {
            float lift = blend.getLift();
            float radius = (1 + (1 - lift) * Mth.lerp(grown, 0.4F, 0.12F))
                    * Mth.lerp(grown, byRise(LOAF_DOUGH_RADIUS, risen), byRise(LOAF_RADIUS, risen));
            float height = lift * Mth.lerp(grown, byRise(LOAF_DOUGH_HEIGHT, risen), byRise(LOAF_HEIGHT, risen));
            return switch (shape) {
                case LONG_LOAF -> new Size(radius * 1.12F, radius * 0.6F, height * 0.9F);
                case BUN -> new Size(radius * 0.53F, radius * 0.53F, height * 0.64F);
                default -> new Size(radius, radius, height);
            };
        }
    }

    /** A long loaf is longer along x, the way it is sliced. */
    record Size(float radiusX, float radiusZ, float height) {

        static Size lerp(float t, Size from, Size to) {
            return new Size(Mth.lerp(t, from.radiusX, to.radiusX), Mth.lerp(t, from.radiusZ, to.radiusZ), Mth.lerp(t, from.height, to.height));
        }
    }

    /** From 0 for dough to 1 for golden bread. It is done growing by then. */
    static float getGrown(float baked) {
        float grown = Mth.clamp(baked, 0, 1);
        return grown * grown * (3 - 2 * grown);
    }

    /** How many times as thick a twist is once it has risen. */
    static float getPuff(float risen) {
        return risen <= 1 ? 1 + risen : 2 - 0.35F * (risen - 1);
    }

    /** How thick flatbread is, from shaped dough at 0 to golden bread at 1. Rising only adds a little, so it stays flat. */
    static float getFlatHeight(boolean big, float risen, float baked) {
        int size = big ? 1 : 0;
        return Mth.lerp(baked, FLAT_DOUGH_HEIGHT[size], FLAT_HEIGHT[size]) * (0.65F + 0.35F * getPuff(risen));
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

    /** A loaf of any shape on the table, with the part that is eaten cut off. */
    static void renderLoaf(ItemStack stack, float eaten, PoseStack pose, MultiBufferSource buffers, int light) {
        BreadItem bread = (BreadItem) stack.getItem();
        renderLoaf(Look.of(bread.getShape(), DoughTraits.of(stack)), bread.getGrind(), Bake.of(stack).getTypical(), eaten, pose, buffers, light);
    }

    static void renderLoaf(Look look, Grind grind, float baked, float eaten, PoseStack pose, MultiBufferSource buffers, int light) {
        Boxes boxes = new Boxes(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS)), light);
        boxes.sprite = Boxes.sprite(grind, look.rustic() ? "dough_shaggy" : "dough_smooth");
        boxes.insideColor = CRUMB;
        Size size = look.getSize(getGrown(baked));
        boxes.cutAt = size.radiusX() * (1 - 2 * eaten);
        loaf(look, boxes, size, baked, 1, 0);
    }

    /** A flatbread on the table, with the part that is eaten cut off. */
    static void renderFlatbread(ItemStack stack, float eaten, PoseStack pose, MultiBufferSource buffers, int light) {
        Boxes boxes = new Boxes(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS)), light);
        BreadItem bread = (BreadItem) stack.getItem();
        DoughTraits traits = DoughTraits.of(stack);
        boxes.sprite = Boxes.sprite(bread.getGrind(), traits.rustic() ? "dough_shaggy" : "dough_smooth");
        boxes.insideColor = CRUMB;
        float radius = FLAT_BOARD_RADIUS[bread.isBig() ? 1 : 0];
        boxes.cutAt = radius * (1 - 2 * eaten);
        flatbread(DoughTraits.getAdditions(traits.dish()), boxes, radius, bread.isBig(), traits.getRisen(), Bake.of(stack).getTypical(), traits.blend(), 0);
    }

    /** A baking or baked flatbread. Its edge stays paler, and blisters brown on top of it. */
    static void flatbread(List<Item> additions, Boxes boxes, float radius, boolean big, float risen, float baked, Blend blend, int seed) {
        float grown = getGrown(baked);
        // Drawn smaller than in the oven, it is thinner too
        float height = getFlatHeight(big, risen, grown) * radius / FLAT_OVEN_RADIUS[big ? 1 : 0];
        boxes.color = getCrustColor(Math.max(0, baked - 0.1F), blend);
        boxes.round(radius, 0, height * 0.7F);
        boxes.color = getCrustColor(baked, blend);
        boxes.round(radius * 0.86F, height * 0.7F, height);

        int blisters = big ? 14 : 8;
        float blister = 0.005F * grown;
        if (blister > 0) {
            boxes.color = getCrustColor(baked + 0.18F * grown, blend);
            for (int i = 0; i < blisters; i++) {
                float angle = (seed + i) * 2.4F + 1;
                float distance = radius * 0.68F * Mth.sqrt((i + 0.5F) / blisters);
                float size = radius * (big ? 0.05F : 0.07F) * (0.6F + 1.2F * Boxes.random(seed + i + 60));
                float x = Mth.cos(angle) * distance;
                float z = Mth.sin(angle) * distance;
                boxes.box(x - size, height, z - size, x + size, height + blister, z + size);
            }
        }

        int patches = big ? 4 : 1;
        for (int i = 0; i < patches; i++) {
            float angle = Mth.PI * 0.25F + i * Mth.HALF_PI;
            float distance = big ? radius * 0.46F : 0;
            flecks(additions, boxes, Mth.cos(angle) * distance, Mth.sin(angle) * distance, radius * (big ? 0.42F : 0.75F),
                    height + blister, seed + i * 20);
        }
    }

    /** A twist lying across its board. It is eaten off the stick, a turn or two at a time, and the stick stays. */
    static void renderTwist(ItemStack stack, float eaten, PoseStack pose, MultiBufferSource buffers, int light) {
        Boxes boxes = new Boxes(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS)), light);
        DoughTraits traits = DoughTraits.of(stack);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(45));
        pose.scale(TWIST_ON_BOARD, TWIST_ON_BOARD, TWIST_ON_BOARD);
        boxes.sprite = Boxes.sprite(((BreadItem) stack.getItem()).getGrind(), traits.rustic() ? "dough_shaggy" : "dough_smooth");
        boxes.color = getCrustColor(Bake.of(stack).getTypical(), traits.blend());
        twist(DoughTraits.getAdditions(traits.dish()), boxes, 0, 0, 1, traits.getRisen(), TURNS - Mth.ceil(TURNS * (1 - eaten)), 0);
        stick(boxes, 0);
        pose.popPose();
    }

    /**
     * A rope of dough wound round a stick, drawn as slanted turns that slide apart as it is shaped.
     *
     * @param firstTurn how many turns are gone, from the far end
     */
    static void twist(List<Item> additions, Boxes boxes, float fromRadius, float fromHeight, float spread, float risen, int firstTurn, int seed) {
        float fat = 0.7F + 0.3F * getPuff(risen);
        float width = Mth.lerp(spread, fromRadius, 0.07F * fat);
        float height = Mth.lerp(spread, fromHeight, 0.125F * fat);
        for (int i = firstTurn; i < TURNS; i++) {
            float z = -0.14F + (i - (TURNS - 1) / 2F) * 0.115F * spread;
            boxes.pose.pushPose();
            boxes.pose.translate(0, 0, z);
            boxes.pose.mulPose(Axis.YP.rotationDegrees(28 * spread));
            float length = Mth.lerp(spread, fromRadius, 0.05F);
            boxes.box(-width, height * 0.12F, -length, width, height * 0.88F, length);
            boxes.box(-width * 0.7F, 0, -length * 0.98F, width * 0.7F, height, length * 0.98F);
            for (int fleck = 0; fleck < additions.size() * 2; fleck++) {
                int number = seed + i * 4 + fleck;
                boxes.fleck(additions.get(fleck % additions.size()), number, width * 0.6F * (fleck / 1.5F - 1 + 0.6F * Boxes.random(number)),
                        height, length * (Boxes.random(number + 9) - 0.5F), fleckSize(number) * 0.8F, FLECK_HEIGHT);
            }
            boxes.pose.popPose();
        }
    }

    /** The stick of a twist, pulled out by this much. */
    static void stick(Boxes boxes, float out) {
        boxes.sprite = Boxes.sprite(ResourceLocation.withDefaultNamespace("block/spruce_planks"));
        boxes.color = Boxes.WHITE;
        boxes.box(-0.022F, 0.04F, -0.1F, 0.022F, 0.084F, 0.44F - out);
    }

    /**
     * A domed loaf. The top browns first, so it has its own color.
     *
     * @param scored how much of the pattern has been cut so far, from 0 to 1
     */
    static void loaf(Look look, Boxes boxes, Size size, float baked, float scored, int seed) {
        float radiusX = size.radiusX();
        float radiusZ = size.radiusZ();
        float height = size.height();
        boolean bun = look.shape() == DoughShape.BUN;
        boxes.color = getCrustColor(Math.max(0, baked - 0.1F), look.blend());
        boxes.oval(radiusX * 0.9F, radiusZ * 0.9F, 0, height * 0.16F);
        for (int i = LOAF_LAYERS.length - 1; i >= 0; i--) {
            if (i == 1) {
                boxes.color = getCrustColor(baked, look.blend());
            }
            float bottom = i == LOAF_LAYERS.length - 1 ? 0.16F : LOAF_LAYER_TOPS[i + 1];
            boxes.oval(radiusX * LOAF_LAYERS[i], radiusZ * LOAF_LAYERS[i], height * bottom, height * LOAF_LAYER_TOPS[i]);
        }
        if (look.rustic()) {
            for (int i = 0; i < 9; i++) {
                float angle = (seed + i) * 2.4F;
                float distance = 0.3F + 0.6F * Boxes.random(seed + i);
                float lump = (0.02F + 0.012F * Boxes.random(seed + i + 40)) * (bun ? 0.5F : 1);
                float x = Mth.cos(angle) * distance * radiusX;
                float z = Mth.sin(angle) * distance * radiusZ;
                float y = height * (distance < 0.6F ? 0.9F : 0.7F);
                boxes.box(x - lump, y - lump, z - lump, x + lump, y + lump, z + lump);
            }
        }
        // On each of the steps
        int count = look.additions().size() * (bun ? FLECKS / 2 : FLECKS);
        for (int i = 0; i < count; i++) {
            float angle = (seed + i) * 2.4F;
            float distance = 0.9F * Mth.sqrt((i + 0.5F) / count);
            float x = Mth.cos(angle) * distance;
            float z = Mth.sin(angle) * distance;
            boxes.fleck(look.additions().get(i % look.additions().size()), seed + i, x * radiusX, getLoafTop(x, z) * height,
                    z * radiusZ, fleckSize(seed + i) * (bun ? 0.7F : 1), FLECK_HEIGHT);
        }
        if (look.scoring() != null) {
            cuts(look, boxes, size, baked, scored);
        }
    }

    /** How high the loaf is there as a part of its height, or 0 past its edge. Its radius counts as 1. */
    private static float getLoafTop(float x, float z) {
        for (int i = 0; i < LOAF_LAYERS.length; i++) {
            if (Boxes.isInOval(x / LOAF_LAYERS[i], z / LOAF_LAYERS[i])) {
                return LOAF_LAYER_TOPS[i];
            }
        }
        return 0;
    }

    /** The pattern in the crust. Thin lines in dough, which open as the loaf grows and show the pale inside between darker edges. */
    private static void cuts(Look look, Boxes boxes, Size size, float baked, float scored) {
        float grown = getGrown(baked);
        float width = size.radiusZ() * Mth.lerp(grown, 0.03F, look.scoring() == Scoring.SPIRAL || look.scoring() == Scoring.WHEAT_EAR ? 0.05F : 0.065F);
        float edge = width + size.radiusZ() * 0.045F * grown;
        int inside = FastColor.ARGB32.multiply(FastColor.ARGB32.lerp(grown, CUT_DOUGH, getCrustColor(baked * 0.5F)), look.blend().getColor());
        int crust = getCrustColor(baked + 0.3F, look.blend());
        List<float[]> lines = Cuts.get(look.scoring());
        for (int i = 0; i < lines.size(); i++) {
            // One line after the other
            float drawn = Mth.clamp(scored * lines.size() - i, 0, 1);
            if (drawn <= 0) {
                break;
            }
            if (grown > 0) {
                boxes.color = crust;
                cut(boxes, size, lines.get(i), drawn, edge, 0.004F * grown);
            }
            boxes.color = inside;
            cut(boxes, size, lines.get(i), drawn, width, 0.002F + 0.005F * grown);
        }
    }

    private static void cut(Boxes boxes, Size size, float[] line, float drawn, float width, float thickness) {
        int parts = line.length / 2 - 1;
        for (int part = 0; part < parts * drawn; part++) {
            float fromX = line[part * 2];
            float fromZ = line[part * 2 + 1];
            float toX = line[part * 2 + 2];
            float toZ = line[part * 2 + 3];
            float length = Mth.sqrt(Mth.square((toX - fromX) * size.radiusX()) + Mth.square((toZ - fromZ) * size.radiusZ()));
            int steps = Math.max(1, Mth.ceil(length / width));
            for (int i = 0; i <= steps && part + (float) i / steps <= parts * drawn; i++) {
                float x = Mth.lerp((float) i / steps, fromX, toX);
                float z = Mth.lerp((float) i / steps, fromZ, toZ);
                float y = getLoafTop(x, z) * size.height();
                if (y > 0) {
                    boxes.box(x * size.radiusX() - width, y - 0.02F, z * size.radiusZ() - width,
                            x * size.radiusX() + width, y + thickness, z * size.radiusZ() + width);
                }
            }
        }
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
