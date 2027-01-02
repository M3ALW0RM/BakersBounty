package com.mcmodders.kithplants.client;

import com.mcmodders.foodways.breeding.Looks;
import com.mcmodders.kithplants.bean.BeanBlockEntity;
import com.mcmodders.kithplants.bean.BeanLooks;
import com.mcmodders.kithplants.bean.BeanPart;
import com.mcmodders.kithplants.bean.BeanPlantBlock;
import com.mcmodders.kithplants.bean.Pods;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.common.util.TriState;
import org.joml.Matrix4f;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Beans, drawn from flat planes: {@code vine_1} and {@code vine_2} wind around a post, {@code bush_0} to {@code bush_2} stand
 * by themselves, and {@code flower} and a {@code pod_} for each shape hang between the leaves. The post is the model of the
 * fence that it is, and wild beans have the {@code sapling} instead.
 */
public class BeanModel extends PlantModel {

    static final String FOLDER = "bean";

    // Tints in the parts, 0 being the leaves. They count from TINTS, to leave those of the fence alone
    static final int FLOWER_TINT = 1;
    static final int POD_TINT = 2;
    static final int TINTS = 16;

    private static final int QUARTER = 90;
    /** Where pods hang: around the middle in degrees, and how high, in pixels. Two are never at the same height. */
    private static final int[][] SPOTS = {{45, 13}, {225, 10}, {135, 7}, {315, 15}};
    /** How far from the middle, in pixels. */
    private static final float VINE_REACH = 5.4F;
    private static final float BUSH_REACH = 6.6F;
    private static final float SPREAD = 24;
    /** Duller than the pods on them. */
    private static final int DRY_LEAVES = 0xFFB0904E;
    private static final float YOUNG_POD = 0.5F;

    BeanModel(BakedModel original, Map<ModelResourceLocation, BakedModel> models) {
        super(original, models, FOLDER);
    }

    static Stream<ModelResourceLocation> parts() {
        return Stream.of(Stream.of("vine_1", "vine_2", "flower", "sapling", "sapling_top"),
                        IntStream.rangeClosed(0, BeanBlockEntity.FULL).mapToObj(stage -> "bush_" + stage),
                        Stream.of(BeanLooks.SHAPES).map(shape -> "pod_" + shape))
                .flatMap(names -> names).map(name -> part(FOLDER, name));
    }

    /** The upper blocks are drawn from what the foot knows. */
    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        BeanBlockEntity.View view = level.getModelData(BeanPart.getFoot(pos, state)).get(BeanBlockEntity.VIEW);
        return view == null ? data : data.derive().with(BeanBlockEntity.VIEW, view).build();
    }

    /** As a fence by itself. */
    @Nullable
    private static BlockState getFence(BlockState state, ModelData data) {
        Block fence = data.get(BeanBlockEntity.FENCE);
        return fence == null ? null : BeanBlockEntity.copyConnections(state, fence.defaultBlockState());
    }

    private static BakedModel getModel(BlockState fence) {
        return Minecraft.getInstance().getBlockRenderer().getBlockModel(fence);
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        BlockState fence = getFence(state, data);
        ChunkRenderTypeSet plant = super.getRenderTypes(state, random, data);
        return fence == null ? plant : ChunkRenderTypeSet.union(plant, getModel(fence).getRenderTypes(fence, random, ModelData.EMPTY));
    }

    /** The fence is shaded as any other. */
    @Override
    public TriState useAmbientOcclusion(BlockState state, ModelData data, RenderType renderType) {
        return renderType == RenderType.cutout() ? TriState.FALSE : TriState.DEFAULT;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType renderType) {
        if (state == null) {
            return List.of();
        }
        List<BakedQuad> quads = new ArrayList<>();
        BlockState fence = getFence(state, data);
        if (fence != null && (renderType == null || getModel(fence).getRenderTypes(fence, random, ModelData.EMPTY).contains(renderType))) {
            quads.addAll(getModel(fence).getQuads(fence, side, random, ModelData.EMPTY, renderType));
        }
        BeanBlockEntity.View view = data.get(BeanBlockEntity.VIEW);
        if (side == null && view != null && (renderType == null || renderType == RenderType.cutout())) {
            addPlant(quads, state, view, random);
        }
        return quads;
    }

    private void addPlant(List<BakedQuad> quads, BlockState state, BeanBlockEntity.View view, RandomSource random) {
        int section = state.getValue(BeanPart.SECTION);
        int foliage = view.foliage().get(section);
        boolean bush = state.getBlock() instanceof BeanPlantBlock && !state.getValue(BeanPlantBlock.ON_SAPLING);
        // The same every time, so that it keeps its shape as it grows
        RandomSource shape = RandomSource.create(view.seed() + section);
        int turn = shape.nextInt(4);
        if (state.getBlock() instanceof BeanPlantBlock && !bush) {
            add(quads, section == BeanLooks.TALLEST - 1 ? "sapling_top" : "sapling", around(turn), random, TINTS);
        }
        if (bush) {
            add(quads, "bush_" + foliage, around(turn), random, TINTS);
        } else if (foliage > 0) {
            add(quads, "vine_" + foliage, around(turn), random, TINTS);
        } else if (section == 0) {
            add(quads, "vine_1", around(turn).scale(1, 0.5F, 1), random, TINTS);
        }
        Pods pods = view.pods().get(section);
        String part = pods.stage() == Pods.FLOWERS ? "flower" : "pod_" + BeanLooks.SHAPES[BeanLooks.shape(view.looks())];
        float size = pods.stage() == Pods.FLOWERS ? 1 : BeanLooks.scale(view.looks()) * (pods.stage() == Pods.YOUNG ? YOUNG_POD : 1);
        for (int i = 0; i < SPOTS.length; i++) {
            float angle = (SPOTS[i][0] + turn * QUARTER + (shape.nextFloat() - 0.5F) * SPREAD) * Mth.DEG_TO_RAD;
            float twist = shape.nextFloat() * Mth.HALF_PI;
            if (i >= pods.count() || pods.isEmpty()) {
                continue;
            }
            Matrix4f matrix = new Matrix4f().translate(0.5F, SPOTS[i][1] / 16F, 0.5F).rotateY(angle)
                    .translate((bush ? BUSH_REACH : VINE_REACH) / 16, 0, 0).rotateY(twist).scale(size).translate(-0.5F, -1, -0.5F);
            add(quads, part, matrix, random, TINTS + (pods.isDry() ? TINTS : 0));
        }
    }

    /** @param tint from the model, with what it counts from */
    static int getColor(BeanBlockEntity.View view, int tint, int leaves) {
        Looks looks = view.looks();
        return switch (tint % TINTS) {
            case FLOWER_TINT -> BeanLooks.flowerColor(looks);
            case POD_TINT -> BeanLooks.podColor(looks, tint >= 2 * TINTS);
            default -> view.withered() ? DRY_LEAVES : leaves;
        };
    }
}
