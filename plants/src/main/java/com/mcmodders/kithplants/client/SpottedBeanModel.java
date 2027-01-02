package com.mcmodders.kithplants.client;

import com.mcmodders.foodways.breeding.Looks;
import com.mcmodders.kithplants.KithPlants;
import com.mcmodders.kithplants.bean.BeanLooks;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.block.model.FaceBakery;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.core.Direction;
import net.minecraft.util.FastColor;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The icon of a bean with the spots of its own pattern, as on a certain panda from another game (Benji's idea). They are
 * the pixels of the icon again, in another color.
 *
 * <p>Where a pixel lies on its bean is in a second texture next to each icon, {@code _places}: red from the left edge to
 * the right, green from top to bottom, blue for half the size of a pixel. No alpha means no spots there.
 */
class SpottedBeanModel extends BakedModelWrapper<BakedModel> {

    private static final int SPOT_TINT = 1;
    private static final int MAX_CACHED = 512;
    private static final int SIZE = 16;
    /** Enough to be in front of the icon, in pixels. */
    private static final float ABOVE = 0.01F;
    private static final FaceBakery BAKERY = new FaceBakery();

    private record Key(BakedModel icon, int pattern) {
    }

    private final Map<Key, BakedModel> spotted = new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, BakedModel> eldest) {
            return size() > MAX_CACHED;
        }
    };

    private final ItemOverrides overrides = new ItemOverrides() {
        @Override
        public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed) {
            BakedModel icon = originalModel.getOverrides().resolve(originalModel, stack, level, entity, seed);
            Looks looks = BeanLooks.of(stack).looks();
            return icon == null || looks.pattern() == 0 ? icon
                    : spotted.computeIfAbsent(new Key(icon, looks.pattern()), key -> new Spotted(icon, drawSpots(looks)));
        }
    };

    SpottedBeanModel(BakedModel original) {
        super(original);
    }

    @Override
    public ItemOverrides getOverrides() {
        return overrides;
    }

    private static TextureAtlasSprite getSprite(String name) {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(KithPlants.id("item/" + name));
    }

    private static List<BakedQuad> drawSpots(Looks looks) {
        String name = "bean_" + BeanLooks.SHAPES[BeanLooks.shape(looks)] + "_" + BeanLooks.size(looks);
        TextureAtlasSprite icon = getSprite(name);
        TextureAtlasSprite places = getSprite(name + "_places");
        List<BakedQuad> quads = new ArrayList<>();
        for (int x = 0; x < SIZE; x++) {
            for (int y = 0; y < SIZE; y++) {
                int place = places.getPixelRGBA(0, x * places.contents().width() / SIZE, y * places.contents().height() / SIZE);
                float half = FastColor.ABGR32.blue(place) / 255F;
                if (FastColor.ABGR32.alpha(place) != 0 && BeanLooks.isSpotted(looks, FastColor.ABGR32.red(place) / 127.5F - 1,
                        FastColor.ABGR32.green(place) / 127.5F - 1, half, half)) {
                    quads.add(drawPixel(icon, x, y, Direction.SOUTH, x, x + 1));
                    quads.add(drawPixel(icon, x, y, Direction.NORTH, x + 1, x));
                }
            }
        }
        return quads;
    }

    private static BakedQuad drawPixel(TextureAtlasSprite icon, int x, int y, Direction side, int u, int nextU) {
        return BAKERY.bakeQuad(new Vector3f(x, SIZE - 1 - y, 7.5F - ABOVE), new Vector3f(x + 1, SIZE - y, 8.5F + ABOVE),
                new BlockElementFace(null, SPOT_TINT, "", new BlockFaceUV(new float[]{u, y, nextU, y + 1}, 0)), icon, side, BlockModelRotation.X0_Y0, null, false);
    }

    /** One pattern on one icon. */
    private static class Spotted extends BakedModelWrapper<BakedModel> {

        private final List<BakedQuad> spots;

        private Spotted(BakedModel icon, List<BakedQuad> spots) {
            super(icon);
            this.spots = spots;
        }

        private List<BakedQuad> addSpots(@Nullable Direction side, List<BakedQuad> quads) {
            if (side != null) {
                return quads;
            }
            List<BakedQuad> all = new ArrayList<>(quads);
            all.addAll(spots);
            return all;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
            return addSpots(side, super.getQuads(state, side, random));
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType renderType) {
            return addSpots(side, super.getQuads(state, side, random, data, renderType));
        }

        @Override
        public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean leftHand) {
            super.applyTransform(context, pose, leftHand);
            return this;
        }

        @Override
        public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
            return List.of(this);
        }
    }
}
