package com.mcmodders.bakersbounty.client.renderer;

import com.mcmodders.bakersbounty.dough.Scoring;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The lines of each scoring pattern, seen from above. The loaf reaches from -1 to 1 both ways and x is the way it is
 * sliced, so on a long loaf the lines stretch along with it.
 */
final class Cuts {

    /** From one point to the next, as x, z, x, z and so on. */
    private static final Map<Scoring, List<float[]>> LINES = new EnumMap<>(Scoring.class);
    private static final float EDGE = 0.8F;

    static {
        for (Scoring scoring : Scoring.values()) {
            LINES.put(scoring, switch (scoring) {
                case CROSS -> List.of(new float[]{-EDGE, 0, EDGE, 0}, new float[]{0, -EDGE, 0, EDGE});
                case SLASHES -> slashes();
                case LATTICE -> lattice();
                case SPIRAL -> List.of(spiral());
                case WHEAT_EAR -> wheatEar();
                case SUN -> sun();
            });
        }
    }

    private Cuts() {
    }

    static List<float[]> get(Scoring scoring) {
        return LINES.get(scoring);
    }

    private static List<float[]> slashes() {
        List<float[]> lines = new ArrayList<>();
        for (int i = -1; i <= 1; i++) {
            float reach = i == 0 ? 0.75F : 0.55F;
            lines.add(new float[]{i * 0.48F - reach * 0.3F, reach, i * 0.48F + reach * 0.3F, -reach});
        }
        return lines;
    }

    private static List<float[]> lattice() {
        List<float[]> lines = new ArrayList<>();
        for (int way = -1; way <= 1; way += 2) {
            for (int i = -1; i <= 1; i++) {
                // Across the diagonal, as far as the edge allows this far from the middle
                float off = i * 0.38F;
                float half = Mth.sqrt(EDGE * EDGE - off * off);
                float s = Mth.sqrt(0.5F);
                lines.add(new float[]{(off - half) * s, way * (off + half) * s, (off + half) * s, way * (off - half) * s});
            }
        }
        return lines;
    }

    private static float[] spiral() {
        int points = 40;
        float[] line = new float[points * 2];
        for (int i = 0; i < points; i++) {
            float t = (float) i / (points - 1);
            float angle = t * Mth.TWO_PI * 2;
            float distance = 0.06F + 0.74F * t;
            line[i * 2] = Mth.cos(angle) * distance;
            line[i * 2 + 1] = Mth.sin(angle) * distance;
        }
        return line;
    }

    private static List<float[]> wheatEar() {
        List<float[]> lines = new ArrayList<>();
        lines.add(new float[]{-0.85F, 0, 0.8F, 0});
        for (int i = 0; i < 4; i++) {
            float x = -0.32F + i * 0.27F;
            float reach = i == 3 ? 0.3F : 0.45F;
            for (int side = -1; side <= 1; side += 2) {
                lines.add(new float[]{x, side * 0.1F, x + 0.24F, side * reach});
            }
        }
        return lines;
    }

    private static List<float[]> sun() {
        List<float[]> lines = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            float x = Mth.cos(i * Mth.PI / 4);
            float z = Mth.sin(i * Mth.PI / 4);
            lines.add(new float[]{x * 0.3F, z * 0.3F, x * EDGE, z * EDGE});
        }
        return lines;
    }
}
