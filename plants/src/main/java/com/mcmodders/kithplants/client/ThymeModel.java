package com.mcmodders.kithplants.client;

import com.mcmodders.foodways.breeding.Looks;
import com.mcmodders.kithplants.thyme.ThymeBlock;
import com.mcmodders.kithplants.thyme.ThymeBlockEntity;
import com.mcmodders.kithplants.thyme.ThymeLooks;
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
import java.util.stream.Stream;

/**
 * A bush of single stems that fan out from the middle, so that there are gaps to see through. Each of its four sides has a
 * few of them, more when it is bushier. The parts are one upright stem each, by length: {@code sprig_}, {@code thin_}
 * while it turns woody, or {@code bare_}, with {@code flowers_} on top. What was cut back is {@code stubs}. Leaves with
 * pale edges have the same parts, ending in {@code _edged}.
 */
public class ThymeModel extends PlantModel {

    // Tints in the parts, 0 being the leaves
    static final int FLOWER_TINT = 1;
    static final int ODD_TINT = 2;

    static final String FOLDER = "thyme";
    static final String EDGED = "_edged";

    private static final String SPRIG = "sprig_";
    private static final List<String> STEMS = List.of(SPRIG, "thin_", "bare_");
    private static final String STUBS = "stubs";

    private static final float SMALLEST = 0.88F;
    private static final float ODD_SIZE = 1.25F;
    /** How wide a stem is for its height, which leaves gaps between them. */
    private static final float SLIM = 0.72F;

    /** The stems of one side, in the order in which it gets them. Around the bush, away from upright, both in degrees. */
    private static final int[][] FAN = {{45, 12}, {12, 34}, {68, 37}, {40, 43}, {88, 22}};
    /** Stems that lean less than this have flowers. */
    private static final int FLOWERING = 30;
    /** How many of them it has when it is not bushy at all. */
    private static final int FEWEST = 3;
    /** How far from the middle a stem starts, for one that lies flat. */
    private static final float SPREAD = 3 / 16F;

    ThymeModel(BakedModel original, Map<ModelResourceLocation, BakedModel> models) {
        super(original, models, FOLDER);
    }

    static Stream<ModelResourceLocation> parts() {
        List<String> parts = new ArrayList<>(List.of(STUBS));
        for (int length = 1; length <= ThymeSide.LONGEST; length++) {
            for (String stem : STEMS) {
                parts.addAll(List.of(stem + length, stem + length + EDGED));
            }
            parts.add("flowers_" + length);
        }
        return parts.stream().map(name -> part(FOLDER, name));
    }

    static String sprig(int length, Looks looks) {
        return SPRIG + length + (ThymeLooks.isEdged(looks) ? EDGED : "");
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType renderType) {
        // The flower pot, if there is one
        List<BakedQuad> quads = new ArrayList<>(originalModel.getQuads(state, side, random, data, renderType));
        ThymeBlockEntity.View view = data.get(ThymeBlockEntity.VIEW);
        if (state == null || side != null || view == null || !(state.getBlock() instanceof ThymeBlock block)) {
            return quads;
        }
        for (int i = 0; i < view.sides().size(); i++) {
            Matrix4f matrix = around(i).translateLocal(0, block.getSoilHeight() / 16, 0)
                    .translate(0.5F, 0, 0.5F).scale(block.getScale()).translate(-0.5F, 0, -0.5F);
            addSide(quads, view.sides().get(i), view, block.getLongest(), matrix, random, RandomSource.create(view.seed() + i));
        }
        return quads;
    }

    /** @param shape the same every time, so that the bush keeps its shape as it grows */
    private void addSide(List<BakedQuad> quads, ThymeSide side, ThymeBlockEntity.View view, int longest, Matrix4f matrix, RandomSource random, RandomSource shape) {
        if (side.length() == 0 || side.wood() > 0) {
            add(quads, STUBS, matrix, random, 0);
        }
        if (side.length() == 0) {
            return;
        }
        String stem = STEMS.get(side.wood()) + side.length() + (ThymeLooks.isEdged(view.looks()) ? EDGED : "");
        for (int i = 0; i < FEWEST + side.bushy(); i++) {
            float turn = FAN[i][0] + (shape.nextFloat() - 0.5F) * 16;
            float lean = FAN[i][1] + (shape.nextFloat() - 0.5F) * 10;
            float size = Mth.lerp(shape.nextFloat(), SMALLEST, 1);
            float twist = shape.nextFloat() * Mth.HALF_PI;
            // The first one stands up the most, so an odd branch in its place is easy to see
            boolean odd = i == 0 && side.odd().isPresent();
            Matrix4f place = new Matrix4f(matrix).mul(fan(turn, lean, SPREAD, odd ? ODD_SIZE : size, twist));
            add(quads, odd ? sprig(side.length(), side.odd().get()) : stem, place, random, odd ? ODD_TINT : 0);
            if (!odd && side.length() == longest && side.wood() == 0 && FAN[i][1] < FLOWERING) {
                add(quads, "flowers_" + side.length(), place, random, 0);
            }
        }
    }

    /**
     * Leans an upright stem away from the middle of the block.
     *
     * @param turn   around the middle, in degrees
     * @param lean   away from upright, in degrees
     * @param spread how far from the middle it starts, for one that lies flat
     * @param twist  around itself
     */
    static Matrix4f fan(float turn, float lean, float spread, float size, float twist) {
        float radians = lean * Mth.DEG_TO_RAD;
        return new Matrix4f().translate(0.5F, 0, 0.5F).rotateY(-turn * Mth.DEG_TO_RAD).translate(spread * Mth.sin(radians), 0, 0)
                .rotateZ(-radians).rotateY(twist).scale(size * SLIM, size, size * SLIM).translate(-0.5F, 0, -0.5F);
    }
}
