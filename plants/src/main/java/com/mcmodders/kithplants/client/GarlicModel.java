package com.mcmodders.kithplants.client;

import com.mcmodders.kithplants.garlic.GarlicBlockEntity;
import com.mcmodders.kithplants.garlic.GarlicLooks;
import com.mcmodders.kithplants.garlic.GarlicPlant;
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
 * Up to three garlic plants. Each has {@code leaves} by its age, a {@code scape}, the flower stalk, unless that was cut
 * off, and a {@code bulb} in the ground once it is ripe. A plant that suits the place is taller, and pulling lifts it out of the ground.
 */
public class GarlicModel extends PlantModel {

    // Tints in the parts, for each plant
    static final int SKIN_TINT = 1;
    static final int DRY_TINT = 2;
    static final int STREAK_TINT = 3;
    static final int TINTS = 4;

    private static final String FOLDER = "garlic";
    /** Farmland is a pixel lower than a block. */
    private static final float GROUND = -1;
    private static final float LIFT_PER_TUG = 1.2F;
    private static final float SMALLER_PER_STEP_OFF = 0.08F;
    private static final int MOST_STEPS_OFF = 5;

    GarlicModel(BakedModel original, Map<ModelResourceLocation, BakedModel> models) {
        super(original, models, FOLDER);
    }

    static Stream<ModelResourceLocation> parts() {
        return Stream.of("leaves_0", "leaves_1", "leaves_2", "leaves_3", "leaves_ripe", "leaves_withered", "bulb", "bulb_streaks",
                        "scape_curl", "scape_ripe", "scape_bud", "scape_flower", "scape_seeds")
                .map(name -> part(FOLDER, name));
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType renderType) {
        GarlicBlockEntity.View view = data.get(GarlicBlockEntity.VIEW);
        if (side != null || view == null) {
            return List.of();
        }
        List<BakedQuad> quads = new ArrayList<>();
        for (GarlicBlockEntity.Shown plant : view.plants()) {
            int tint = plant.spot() * TINTS;
            float height = 1 - SMALLER_PER_STEP_OFF * Math.min(plant.off(), MOST_STEPS_OFF);
            // Each is turned its own way
            float angle = ((view.seed() >> (8 * plant.spot())) & 255) / 256F * Mth.TWO_PI;
            Matrix4f standing = new Matrix4f()
                    .translate((float) GarlicBlockEntity.centerX(plant.spot()), (GROUND + plant.tugs() * LIFT_PER_TUG) / 16, (float) GarlicBlockEntity.centerZ(plant.spot()))
                    .rotateY(angle);
            add(quads, getLeaves(plant.age()), scaled(standing, height), random, tint);
            if (plant.age() >= GarlicPlant.RIPE) {
                add(quads, "bulb", scaled(standing, getBulbSize(plant)), random, tint);
                if (GarlicLooks.isStreaked(plant.looks())) {
                    add(quads, "bulb_streaks", scaled(standing, getBulbSize(plant)), random, tint);
                }
            }
            if (plant.age() >= GarlicPlant.IN_SCAPE && !plant.cut()) {
                add(quads, getScape(plant.age()), scaled(standing, height), random, tint);
            }
        }
        return quads;
    }

    /** The parts are drawn in the middle of a block. */
    private static Matrix4f scaled(Matrix4f standing, float scale) {
        return new Matrix4f(standing).scale(scale).translate(-0.5F, 0, -0.5F);
    }

    private static String getLeaves(int age) {
        return age == GarlicPlant.WITHERED ? "leaves_withered" : age >= GarlicPlant.RIPE ? "leaves_ripe" : "leaves_" + Math.min(age, 3);
    }

    private static String getScape(int age) {
        return switch (age) {
            case GarlicPlant.IN_SCAPE -> "scape_curl";
            case GarlicPlant.RIPE -> "scape_ripe";
            case GarlicPlant.IN_BUD -> "scape_bud";
            case GarlicPlant.IN_FLOWER -> "scape_flower";
            default -> "scape_seeds";
        };
    }

    /** By how big its cloves are and how many there are. */
    private static float getBulbSize(GarlicBlockEntity.Shown plant) {
        return (0.7F + 0.15F * GarlicLooks.size(plant.looks())) * (0.75F + 0.04F * plant.cloves());
    }
}
