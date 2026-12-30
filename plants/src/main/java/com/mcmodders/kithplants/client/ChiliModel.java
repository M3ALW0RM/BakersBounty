package com.mcmodders.kithplants.client;

import com.mcmodders.kithplants.KithPlants;
import com.mcmodders.kithplants.chili.ChiliBlock;
import com.mcmodders.kithplants.chili.ChiliBlockEntity;
import com.mcmodders.kithplants.chili.ChiliLooks;
import com.mcmodders.kithplants.chili.ChiliPart;
import com.mcmodders.kithplants.chili.ChiliShape;
import com.mojang.math.Transformation;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.QuadTransformers;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.common.util.TriState;
import org.joml.Matrix4f;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Stacks the parts of a chili plant: {@code base}, a {@code section} with 0, 1 or 2 stems and its leaves for each
 * section, and {@code top}, with buds or chilies on the stems. The parts are ordinary models in {@code models/block/chili}, so
 * any of them can be redrawn by itself. The finished plant is part of the chunk like any other block.
 */
public class ChiliModel extends BakedModelWrapper<BakedModel> implements IDynamicBakedModel {

    /** Where the stems of a section end, in pixels, by its number of stems. Buds and chilies grow from there. */
    private static final Tip[][] TIPS = {{}, {new Tip(6, 5, false)}, {new Tip(6, 6, false), new Tip(6, 4, true)}};
    /** Where a bud or chili model has the point it hangs from. */
    private static final int HANGS_FROM = 8;

    private final Map<ModelResourceLocation, BakedModel> models;

    /** @param opposite on the -x side instead of +x */
    private record Tip(int fromCenter, int height, boolean opposite) {
    }

    ChiliModel(BakedModel original, Map<ModelResourceLocation, BakedModel> models) {
        super(original);
        this.models = models;
    }

    static ModelResourceLocation part(String name) {
        return ModelResourceLocation.standalone(KithPlants.id("block/chili/" + name));
    }

    static Stream<ModelResourceLocation> parts() {
        return Stream.concat(Stream.of("base", "section_0", "section_1", "section_2",
                        "leaves_sparse", "leaves", "leaves_full", "top", "bud"),
                Stream.of(ChiliLooks.FORMS).map(form -> "chili_" + form)).map(ChiliModel::part);
    }

    /** The upper block is drawn from what the lower one knows. */
    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        return state.getValue(ChiliBlock.PART) == ChiliPart.UPPER ? level.getModelData(pos.below()) : data;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType renderType) {
        ChiliBlockEntity.View view = data.get(ChiliBlockEntity.VIEW);
        if (state == null || side != null || view == null) {
            return List.of();
        }
        int age = state.getValue(ChiliBlock.AGE);
        boolean upper = state.getValue(ChiliBlock.PART) == ChiliPart.UPPER;
        ChiliShape shape = ChiliShape.of(age, state.getValue(ChiliBlock.PART) != ChiliPart.SHORT, view.off(), view.seed());
        Stack stack = new Stack(upper ? 16 : 0, random);

        stack.add("base", 0, turn(view, 0));
        for (int i = 0; i < shape.stems().size(); i++) {
            int stems = shape.stems().get(i);
            int bottom = shape.sectionBottom(i);
            int turn = turn(view, i + 1);
            stack.add("section_" + stems, bottom, turn);
            stack.add(ChiliLooks.leaves(view.off()), bottom, turn);
            for (Tip tip : TIPS[stems]) {
                stack.hang(tip, bottom, turn, age == ChiliBlock.BUDDING ? "bud" : "chili_" + ChiliLooks.FORMS[ChiliLooks.form(view.looks())],
                        ChiliLooks.scale(view.looks(), age), age == ChiliBlock.RIPE);
            }
        }
        stack.add("top", shape.topBottom(), turn(view, ChiliBlock.RIPE));
        return stack.quads;
    }

    /** Each part is turned its own way, so that no two plants are quite the same. */
    private static int turn(ChiliBlockEntity.View view, int part) {
        return (int) (view.seed() >> (8 + 2 * part)) & 3;
    }

    /** Collects the parts that belong in one of the two blocks. */
    private class Stack {

        private final List<BakedQuad> quads = new ArrayList<>();
        private final int blockBottom;
        private final RandomSource random;

        Stack(int blockBottom, RandomSource random) {
            this.blockBottom = blockBottom;
            this.random = random;
        }

        void add(String part, int bottom, int turn) {
            if (bottom / 16 * 16 == blockBottom) {
                add(part, around(turn).translateLocal(0, (bottom - blockBottom) / 16F, 0));
            }
        }

        /** Hanging is how a player sees that it is ripe, whatever its color. Belongs to the same block as its section. */
        void hang(Tip tip, int bottom, int turn, String part, float size, boolean ripe) {
            if (bottom / 16 * 16 == blockBottom) {
                int facing = tip.opposite ? turn + 2 : turn;
                Matrix4f matrix = around(facing)
                        .translateLocal(0, (bottom - blockBottom) / 16F, 0)
                        .translate(0.5F + tip.fromCenter / 16F, tip.height / 16F, 0.5F)
                        .rotateX(ripe ? 0 : (float) Math.PI)
                        .scale(size)
                        .translate(-0.5F, -HANGS_FROM / 16F, -0.5F);
                add(part, matrix);
            }
        }

        private void add(String part, Matrix4f matrix) {
            var transformer = QuadTransformers.applying(new Transformation(matrix));
            for (BakedQuad quad : models.get(part(part)).getQuads(null, null, random, ModelData.EMPTY, null)) {
                BakedQuad moved = transformer.process(quad);
                // The game shades a quad by its direction, which has to turn along
                quads.add(new BakedQuad(moved.getVertices(), quad.getTintIndex(), Direction.rotate(matrix, quad.getDirection()),
                        quad.getSprite(), quad.isShade(), quad.hasAmbientOcclusion()));
            }
        }
    }

    /** Quarter turns around the middle of the block, counterclockwise from above. */
    private static Matrix4f around(int turn) {
        return new Matrix4f().translate(0.5F, 0, 0.5F).rotateY((float) (Math.PI / 2 * turn)).translate(-0.5F, 0, -0.5F);
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        return ChunkRenderTypeSet.of(RenderType.cutout());
    }

    @Override
    public TriState useAmbientOcclusion(BlockState state, ModelData data, RenderType renderType) {
        return TriState.FALSE;
    }
}
