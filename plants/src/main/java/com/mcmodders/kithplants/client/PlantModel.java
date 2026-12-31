package com.mcmodders.kithplants.client;

import com.mcmodders.kithplants.KithPlants;
import com.mojang.math.Transformation;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.QuadTransformers;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.common.util.TriState;
import org.joml.Matrix4f;

import java.util.List;
import java.util.Map;

/**
 * A plant put together from parts, which are ordinary models in a folder of {@code models/block}, so any of them can be
 * redrawn by itself. The finished plant is part of the chunk like any other block.
 */
abstract class PlantModel extends BakedModelWrapper<BakedModel> implements IDynamicBakedModel {

    private final Map<ModelResourceLocation, BakedModel> models;
    private final String folder;

    PlantModel(BakedModel original, Map<ModelResourceLocation, BakedModel> models, String folder) {
        super(original);
        this.models = models;
        this.folder = folder;
    }

    static ModelResourceLocation part(String folder, String name) {
        return ModelResourceLocation.standalone(KithPlants.id("block/" + folder + "/" + name));
    }

    /** @param tintOffset added to the tint of whatever is tinted, to tell apart plants that share a block */
    void add(List<BakedQuad> quads, String part, Matrix4f matrix, RandomSource random, int tintOffset) {
        var transformer = QuadTransformers.applying(new Transformation(matrix));
        for (BakedQuad quad : models.get(part(folder, part)).getQuads(null, null, random, ModelData.EMPTY, null)) {
            BakedQuad moved = transformer.process(quad);
            // The game shades a quad by its direction, which has to turn along
            quads.add(new BakedQuad(moved.getVertices(), quad.isTinted() ? quad.getTintIndex() + tintOffset : quad.getTintIndex(),
                    Direction.rotate(matrix, quad.getDirection()), quad.getSprite(), quad.isShade(), quad.hasAmbientOcclusion()));
        }
    }

    /** Quarter turns around the middle of the block, counterclockwise from above. */
    static Matrix4f around(int turn) {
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
