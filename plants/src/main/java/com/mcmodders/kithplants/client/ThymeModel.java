package com.mcmodders.kithplants.client;

import com.mcmodders.kithplants.thyme.ThymeBlock;
import com.mcmodders.kithplants.thyme.ThymeBlockEntity;
import com.mcmodders.kithplants.thyme.ThymeLooks;
import com.mcmodders.kithplants.thyme.ThymeSide;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Matrix4f;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Four sides of a thyme bush, each a quarter that is turned into place: {@code stubs} once it was cut back, otherwise
 * {@code tuft_} by length and how bushy it is, {@code thin_} while it turns woody or {@code woody_} by length. Leaves with
 * pale edges have the same parts, ending in {@code _edged}.
 */
public class ThymeModel extends PlantModel {

    // Tints in the parts, 0 being the leaves
    static final int FLOWER_TINT = 1;
    static final int ODD_TINT = 2;

    static final String FOLDER = "thyme";
    static final String EDGED = "_edged";

    private static final float SMALLEST = 0.92F;

    ThymeModel(BakedModel original, Map<ModelResourceLocation, BakedModel> models) {
        super(original, models, FOLDER);
    }

    static Stream<ModelResourceLocation> parts() {
        List<String> leafy = new ArrayList<>(List.of("stubs", "hanging"));
        List<String> parts = new ArrayList<>();
        for (int length = 1; length <= ThymeSide.LONGEST; length++) {
            for (int bushy = 0; bushy <= ThymeSide.MOST_BUSHY; bushy++) {
                leafy.add("tuft_" + length + "_" + bushy);
            }
            leafy.add("thin_" + length);
            leafy.add("woody_" + length);
            leafy.add("odd_" + length);
            parts.add("flowers_" + length);
        }
        leafy.forEach(name -> parts.addAll(List.of(name, name + EDGED)));
        return parts.stream().map(name -> part(FOLDER, name));
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType renderType) {
        // The flower pot, if there is one
        List<BakedQuad> quads = new ArrayList<>(originalModel.getQuads(state, side, random, data, renderType));
        ThymeBlockEntity.View view = data.get(ThymeBlockEntity.VIEW);
        if (state == null || side != null || view == null || !(state.getBlock() instanceof ThymeBlock block)) {
            return quads;
        }
        String leaves = ThymeLooks.isEdged(view.looks()) ? EDGED : "";
        for (int i = 0; i < view.sides().size(); i++) {
            ThymeSide shown = view.sides().get(i);
            // No two sides are quite the same size
            float size = block.getScale() * (SMALLEST + (1 - SMALLEST) * ((view.seed() >> (8 * i)) & 7) / 7);
            Matrix4f matrix = around(i).translateLocal(0, block.getSoilHeight() / 16, 0)
                    .translate(0.5F, 0, 0.5F).scale(size).translate(-0.5F, 0, -0.5F);
            add(quads, getPart(shown) + leaves, matrix, random, 0);
            if (shown.length() == block.getLongest() && shown.wood() == 0) {
                add(quads, "flowers_" + shown.length(), matrix, random, 0);
            }
            if (shown.length() > 0 && shown.odd().isPresent()) {
                add(quads, "odd_" + shown.length() + (ThymeLooks.isEdged(shown.odd().get()) ? EDGED : ""), matrix, random, ODD_TINT);
            }
        }
        return quads;
    }

    private static String getPart(ThymeSide side) {
        if (side.length() == 0) {
            return "stubs";
        }
        return switch (side.wood()) {
            case 0 -> "tuft_" + side.length() + "_" + side.bushy();
            case 1 -> "thin_" + side.length();
            default -> "woody_" + side.length();
        };
    }
}
