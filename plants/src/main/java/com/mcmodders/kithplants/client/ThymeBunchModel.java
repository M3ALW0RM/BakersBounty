package com.mcmodders.kithplants.client;

import com.mcmodders.kithplants.thyme.ThymeBunchBlockEntity;
import com.mcmodders.kithplants.thyme.ThymeSide;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Matrix4f;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Sprigs of a thyme bush, hanging upside down and fanned out a little around the middle. */
public class ThymeBunchModel extends PlantModel {

    /** Goes around so that a few of them don't all hang on one side. */
    private static final float TURN = 137.5F;
    private static final float SPREAD = 1 / 16F;

    ThymeBunchModel(BakedModel original, Map<ModelResourceLocation, BakedModel> models) {
        super(original, models, ThymeModel.FOLDER);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType renderType) {
        ThymeBunchBlockEntity.View view = data.get(ThymeBunchBlockEntity.VIEW);
        if (side != null || view == null) {
            return List.of();
        }
        List<BakedQuad> quads = new ArrayList<>();
        for (int i = 0; i < view.count(); i++) {
            // The first ones hang nearly straight, and the rest around them
            Matrix4f matrix = new Matrix4f().translate(0, 1, 0).scale(1, -1, 1).mul(ThymeModel.fan(i * TURN, 8 + 2.5F * i, SPREAD, 1, i));
            add(quads, ThymeModel.sprig(ThymeSide.LONGEST, view.looks()), matrix, random, 0);
        }
        return quads;
    }
}
