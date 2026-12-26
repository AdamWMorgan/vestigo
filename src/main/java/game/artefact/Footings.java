package game.artefact;

import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import game.world.MeshBuilder;
import game.world.Noise;
import game.world.Shapes;
import game.world.Tint;

import static game.artefact.Pots.linear;

/** Stand-ins for what stays in the ground, in metres, lying as they were built with the ground at y = 0. */
final class Footings {
    private static final Tint MORTAR = Tint.hex(0xBBAA8C);

    private Footings() {
    }

    static void build(MeshBuilder mb, Feature feature) {
        switch (feature) {
            case MOSAIC -> mosaic(mb);
            case HEARTH -> hearth(mb);
            case KILN -> kiln(mb);
            case WALL -> wall(mb);
            case FLOOR -> floor(mb);
            case ROAD -> road(mb);
            case FACING -> facing(mb);
            case DITCH, RAMPART, RUBBLE -> { // nothing but soil
            }
        }
    }

    /** A square metre of paving: three rows of flags, each split where the mason felt like it. */
    private static void floor(MeshBuilder mb) {
        Tint slab = Tint.hex(0xB3A689);
        float[] rows = {-0.50f, -0.17f, 0.18f, 0.50f};
        int seed = 0;
        for (int row = 0; row < 3; row++) {
            float z = (rows[row] + rows[row + 1]) / 2;
            float hz = (rows[row + 1] - rows[row]) / 2 - 0.007f;
            float cut = 0.12f + 0.14f * Noise.hash(row, 1, 867) * (row == 1 ? -2.4f : 1);
            float[] edges = row == 1 ? new float[] {-0.50f, cut, 0.50f} : new float[] {-0.50f, cut - 0.30f, cut + 0.06f, 0.50f};
            for (int i = 0; i + 1 < edges.length; i++, seed++) {
                stone(mb, (edges[i] + edges[i + 1]) / 2, 0.018f + 0.006f * Noise.hash(seed, 2, 867), z, (edges[i + 1] - edges[i]) / 2 - 0.007f, 0.021f, hz,
                        0, 0.10f, 500 + seed, slab.mix(Tint.hex(0x8E8A80), 0.6f * Noise.hash(seed, 4, 867)));
            }
        }
        Shapes.box(mb, new Vector3f(0, 0.008f, 0), new Vector3f(0.5f, 0.008f, 0.5f), Quaternion.IDENTITY, linear(MORTAR.scale(0.66f)));
    }

    /** A square metre of cobbles, packed any way they would go. */
    private static void road(MeshBuilder mb) {
        Tint river = Tint.hex(0x9A9484);
        int n = 8;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                int seed = i * n + j;
                float r = 0.056f + 0.018f * Noise.hash(seed, 3, 869);
                float reach = 0.5f - r; // right up to the edge, where the next square metre begins
                float x = Math.clamp((i + 0.5f + (j % 2) * 0.5f - 0.25f + 0.5f * (Noise.hash(seed, 1, 869) - 0.5f)) / n - 0.5f, -reach, reach);
                float z = Math.clamp((j + 0.5f + 0.5f * (Noise.hash(seed, 2, 869) - 0.5f)) / n - 0.5f, -reach, reach);
                Tint t = river.mix(Tint.hex(Noise.hash(seed, 4, 869) < 0.3f ? 0x8A6A54 : 0xBDB4A0), 0.7f * Noise.hash(seed, 5, 869));
                Shapes.rock(mb, new Vector3f(x, 0.032f, z), new Vector3f(r, 0.036f, r * 0.86f), Shapes.yaw(6.3f * Noise.hash(seed, 6, 869)), 0.75f, 0.06f, 3,
                        seed, linear(t.scale(0.84f + 0.30f * Noise.hash(seed, 7, 869))));
            }
        }
        Shapes.box(mb, new Vector3f(0, 0.016f, 0), new Vector3f(0.515f, 0.016f, 0.515f), Quaternion.IDENTITY, linear(Tint.hex(0x5E5140)));
    }

    private static void mosaic(MeshBuilder mb) {
        float cube = 2 * Feature.MOSAIC.halfX / Mosaic.COLUMNS;
        Tint grout = linear(MORTAR.scale(0.72f));
        for (int row = 0; row < Mosaic.ROWS; row++) {
            for (int column = 0; column < Mosaic.COLUMNS; column++) {
                Tint t = Mosaic.at(column, row);
                boolean near = t != null || Noise.hash(column, row, 841) < 0.5f && (Mosaic.at(column + 1, row) != null
                        || Mosaic.at(column - 1, row) != null || Mosaic.at(column, row + 1) != null || Mosaic.at(column, row - 1) != null);
                if (!near) {
                    continue;
                }
                float x = (column + 0.5f) * cube - Feature.MOSAIC.halfX;
                float z = (row + 0.5f) * cube - Feature.MOSAIC.halfZ;
                float bed = 0.047f;
                Shapes.box(mb, new Vector3f(x, bed / 2, z), new Vector3f(cube / 2, bed / 2, cube / 2), Quaternion.IDENTITY, grout);
                if (t == null) {
                    continue;
                }
                float half = cube * (0.42f + 0.04f * Noise.hash(column, row, 843));
                float top = bed + 0.004f + 0.003f * Noise.hash(column, row, 845);
                Vector3f n = new Vector3f((Noise.hash(column, row, 847) - 0.5f) * 0.16f, 1, (Noise.hash(column, row, 849) - 0.5f) * 0.16f).normalizeLocal();
                Tint c = linear(t);
                mb.quad(mb.vertex(new Vector3f(x - half, top, z - half), n, c, 1, 0, 0), mb.vertex(new Vector3f(x - half, top, z + half), n, c, 1, 0, 0),
                        mb.vertex(new Vector3f(x + half, top, z + half), n, c, 1, 0, 0), mb.vertex(new Vector3f(x + half, top, z - half), n, c, 1, 0, 0));
            }
        }
    }

    private static void stone(MeshBuilder mb, float x, float y, float z, float hx, float hy, float hz, float turn, float round, int seed, Tint t) {
        Shapes.rock(mb, new Vector3f(x, y, z), new Vector3f(hx, hy, hz), Shapes.yaw(turn), round, 0.05f, 4, seed,
                linear(t.scale(0.84f + 0.30f * Noise.hash(seed, 1, 851))));
    }

    /** Rows of tiles on edge, a kerb on three sides, and the ghost of the last fire. */
    private static void hearth(MeshBuilder mb) {
        int seed = 0;
        for (int row = 0; row < 7; row++) {
            for (int i = 0; i < 24; i++, seed++) {
                float x = -0.46f + i * 0.040f;
                float z = -0.36f + row * 0.115f + (i % 2) * 0.006f;
                float heat = FastMath.exp(-(x * x + (z - 0.08f) * (z - 0.08f)) / 0.055f) + 0.35f * (Noise.hash(seed, 3, 853) - 0.5f);
                Tint t = Tint.hex(0xB0593A).mix(Tint.hex(0x2C2320), Math.max(0, Math.min(0.92f, heat)));
                float lift = 0.060f + 0.012f * Noise.hash(seed, 5, 853);
                Shapes.box(mb, new Vector3f(x, lift / 2, z), new Vector3f(0.016f, lift / 2, 0.052f),
                        Shapes.yaw((Noise.hash(seed, 7, 853) - 0.5f) * 0.10f), linear(t.scale(0.88f + 0.24f * Noise.hash(seed, 9, 853))));
            }
        }
        Shapes.rock(mb, new Vector3f(0, 0.022f, 0.03f), new Vector3f(0.52f, 0.030f, 0.45f), Quaternion.IDENTITY, 0.3f, 0.02f, 8, 3, linear(Tint.hex(0x5A4438)));
        Tint kerb = Tint.hex(0xA79B84);
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < 5; i++) {
                stone(mb, side * 0.595f, 0.050f, -0.42f + i * 0.21f, 0.075f, 0.075f, 0.097f, 0.05f * side, 0.35f, 40 + seed++, kerb);
            }
        }
        for (int i = 0; i < 6; i++) {
            stone(mb, -0.50f + i * 0.20f, 0.050f, -0.50f, 0.094f, 0.075f, 0.072f, 0, 0.35f, 40 + seed++, kerb);
        }
    }

    /** A round chamber with a pillar in it, and a flue running out along +x. */
    private static void kiln(MeshBuilder mb) {
        float cx = -0.40f;
        Tint burnt = Tint.hex(0xA8502F);
        Tint dull = Tint.hex(0x8C6A52);
        int seed = 0;
        for (int course = 0; course < 2; course++) {
            for (int i = 0; i < 20; i++, seed++) {
                float a = FastMath.TWO_PI * (i + 0.5f * course) / 20;
                if (Math.abs(FastMath.normalize(a, -FastMath.PI, FastMath.PI)) < 0.42f) {
                    continue; // the mouth
                }
                stone(mb, cx + FastMath.cos(a) * 0.47f, 0.045f + course * 0.075f, FastMath.sin(a) * 0.47f, 0.085f, 0.048f, 0.085f, -a, 0.55f,
                        70 + seed, burnt.mix(dull, Noise.hash(seed, 3, 857)));
            }
            for (int side = -1; side <= 1; side += 2) {
                for (int i = 0; i < 6; i++, seed++) {
                    stone(mb, 0.11f + i * 0.155f, 0.045f + course * 0.070f, side * (0.25f - 0.008f * i), 0.082f, 0.046f, 0.075f, 0, 0.45f,
                            70 + seed, burnt.mix(dull, 0.4f + 0.5f * Noise.hash(seed, 3, 857)));
                }
            }
        }
        stone(mb, cx - 0.04f, 0.07f, 0, 0.17f, 0.075f, 0.10f, 0.1f, 0.5f, 7, burnt);
        Tint ash = linear(Tint.hex(0x4A3E36));
        Shapes.rock(mb, new Vector3f(cx, 0.030f, 0), new Vector3f(0.44f, 0.034f, 0.44f), Quaternion.IDENTITY, 1, 0.02f, 8, 5, ash);
        Shapes.rock(mb, new Vector3f(0.48f, 0.028f, 0), new Vector3f(0.52f, 0.032f, 0.20f), Quaternion.IDENTITY, 0.6f, 0.03f, 7, 9, ash);
    }

    /** One course of a rampart's front: three big squared blocks towards +z, and whatever came to hand behind them. */
    private static void facing(MeshBuilder mb) {
        Tint block = Tint.hex(0xBDB39C);
        float half = Feature.FACING.halfX;
        float high = Feature.FACING.rise / 2;
        float[] edges = {-half, -0.27f, 0.34f, half};
        for (int i = 0; i < 3; i++) {
            stone(mb, (edges[i] + edges[i + 1]) / 2, high, 0.17f, (edges[i + 1] - edges[i]) / 2 - 0.006f, high, 0.185f, 0, 0.09f, 700 + i, block);
        }
        for (int i = 0; i < 30; i++) {
            float r = 0.085f + 0.035f * Noise.hash(i, 1, 865);
            float x = -half + 0.09f + (i % 10 + 0.8f * Noise.hash(i, 4, 865)) * 2 * (half - 0.09f) / 10;
            float z = -0.06f - 0.105f * (i / 10) + 0.04f * (Noise.hash(i, 3, 865) - 0.5f);
            stone(mb, x, 2 * high - r * (0.80f + 0.35f * Noise.hash(i, 2, 865)), z, r, r * 0.9f, r * 0.85f, i, 0.45f, 720 + i,
                    block.mix(Tint.hex(0x8F7A5E), 0.25f + 0.5f * Noise.hash(i, 5, 865)));
        }
        Shapes.box(mb, new Vector3f(0, high * 0.7f, -0.09f), new Vector3f(half, high * 0.7f, 0.17f), Quaternion.IDENTITY, linear(MORTAR.scale(0.62f)));
    }

    private static void wall(MeshBuilder mb) {
        Tint lime = Tint.hex(0xB9AD94);
        int seed = 0;
        float half = Feature.WALL.halfX;
        for (int course = 0; course < 2; course++) {
            for (int side = -1; side <= 1; side += 2) {
                float x = -half;
                while (x < half - 0.10f) {
                    float length = Math.min(half - x, 0.20f + 0.15f * Noise.hash(seed, 3, 859));
                    if (course == 0 || Noise.fbm(x * 1.3f, side * 3 + 5, 2, 861) > 0.36f) { // a few have been robbed out
                        stone(mb, x + length / 2, 0.045f + course * 0.085f, side * 0.255f, length / 2 - 0.007f, 0.046f, 0.095f, 0, 0.14f, 120 + seed, lime);
                    }
                    x += length;
                    seed++;
                }
            }
        }
        for (int i = 0; i < 90; i++) {
            float x = (Noise.hash(i, 1, 863) * 2 - 1) * (half - 0.08f);
            float z = (Noise.hash(i, 2, 863) - 0.5f) * 0.30f;
            float r = 0.040f + 0.035f * Noise.hash(i, 4, 863);
            stone(mb, x, 0.085f + 0.03f * Noise.hash(i, 5, 863), z, r, r * 0.7f, r, i, 0.6f, 300 + i, lime.mix(Tint.hex(0x8F7A5E), 0.5f));
        }
        Shapes.box(mb, new Vector3f(0, 0.045f, 0), new Vector3f(half - 0.03f, 0.045f, 0.18f), Quaternion.IDENTITY, linear(MORTAR.scale(0.78f)));
    }
}
