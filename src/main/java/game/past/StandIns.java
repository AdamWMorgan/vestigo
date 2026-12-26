package game.past;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Spatial;
import game.world.Materials;
import game.world.MeshBuilder;
import game.world.Noise;
import game.world.Shapes;
import game.world.Tint;

import java.util.ArrayList;
import java.util.List;

/** What the past is built of until there are real models: simple shapes in metres, standing on y = 0. */
public final class StandIns {
    private static final Quaternion UPRIGHT = Quaternion.IDENTITY;
    private static final Tint IRON = Tint.hex(0x3B3733);
    private static final Tint DARK = Tint.hex(0x2A2019);

    private final MeshBuilder mb = new MeshBuilder();
    private final Tint main;
    private final Tint trim;
    /** Half the length and depth, and the whole height. */
    private final float x;
    private final float y;
    private final float z;
    private int seed = 1;

    private StandIns(Piece p) {
        main = p.main();
        trim = p.trim();
        x = p.length() / 2;
        y = p.height();
        z = p.depth() / 2;
    }

    public static Spatial build(AssetManager assets, Piece piece) {
        StandIns s = new StandIns(piece);
        s.shape(piece.form());
        Material m = Materials.pbr(assets, ColorRGBA.White, 0, 0.88f);
        m.setBoolean("UseVertexColor", true);
        Geometry g = new Geometry(piece.meshKey(), s.mb.build());
        g.setMaterial(m);
        return g;
    }

    private void shape(Form form) {
        switch (form) {
            case WALL -> wall(0, 0, 0);
            case WINDOW -> window();
            case DOORWAY -> doorway();
            case WATTLE -> wattle();
            case DRYSTONE -> courses(0, y, 0.21f, 0.32f, 0.35f, main, trim);
            case MASONRY -> masonry();
            case HURDLE -> hurdle();
            case RAMPART -> rampart();
            case TILES -> tiles();
            case THATCH -> thatch();
            case CONE -> cone();
            case GABLE -> gable();
            case HEARTH -> hearth();
            case KILN -> kiln();
            case TABLE -> table();
            case CLOAK_PEG -> cloak();
            case BOWL -> bowl();
            case CHEST -> chest();
            case SPEARS -> spears();
            case TIMBER -> timber();
            case FIGURE -> figure();
            case AS_FOUND -> throw new IllegalArgumentException("The feature itself has the model");
        }
    }

    // --- walls -------------------------------------------------------------------------------

    /** Two courses of stone, a red dado and limewash up to a plate under the eaves; with a hole left in it if need be. */
    private void wall(float gap, float from, float to) {
        float foot = 0.34f;
        if (gap > 0 && from <= foot) { // a doorway goes down to the ground
            for (int side = -1; side <= 1; side += 2) {
                float w = (x - gap) / 2;
                box(side * (gap + w), foot / 2, 0, w, foot / 2, z, trim.mix(main, 0.55f).scale(0.72f));
            }
        } else {
            courses(0, foot, 0.17f, 0.42f, 0.16f, Tint.hex(0xA79E8A), Tint.hex(0x857D6C));
        }
        float skin = z - 0.05f;
        float dado = 0.95f;
        float plate = y - 0.12f;
        for (float[] band : new float[][] {{foot, dado}, {dado, plate}}) {
            Tint t = band[0] < 0.5f ? trim : main;
            if (gap <= 0) {
                box(0, (band[0] + band[1]) / 2, 0, x, (band[1] - band[0]) / 2, skin, t);
                continue;
            }
            float w = (x - gap) / 2;
            for (int side = -1; side <= 1; side += 2) {
                box(side * (gap + w), (band[0] + band[1]) / 2, 0, w, (band[1] - band[0]) / 2, skin, t);
            }
            if (from > band[0]) {
                box(0, (band[0] + Math.min(from, band[1])) / 2, 0, gap, (Math.min(from, band[1]) - band[0]) / 2, skin, t);
            }
            if (to < band[1]) {
                box(0, (Math.max(to, band[0]) + band[1]) / 2, 0, gap, (band[1] - Math.max(to, band[0])) / 2, skin, t);
            }
        }
        box(0, y - 0.06f, 0, x, 0.06f, z - 0.01f, Tint.hex(0x6E563C));
    }

    private void window() {
        wall(0.24f, 1.45f, 1.95f);
        box(0, 1.42f, 0, 0.30f, 0.03f, z, Tint.hex(0x7D6549));
        for (int i = -1; i <= 1; i++) {
            box(i * 0.12f, 1.70f, 0, 0.012f, 0.25f, 0.012f, IRON);
        }
    }

    private void doorway() {
        wall(0.42f, 0, 1.95f);
        Tint wood = Tint.hex(0x6B5138);
        for (int side = -1; side <= 1; side += 2) {
            box(side * 0.44f, 0.98f, 0, 0.045f, 0.98f, z, wood);
        }
        box(0, 1.98f, 0, 0.52f, 0.055f, z, wood);
        // Half open, as if somebody had only just gone in.
        Quaternion ajar = Shapes.yaw(0.95f);
        for (int plank = 0; plank < 4; plank++) {
            Vector3f at = ajar.mult(new Vector3f(0.10f + plank * 0.195f, 0, 0)).addLocal(-0.39f, 0.96f, -0.05f);
            Shapes.box(mb, at, new Vector3f(0.095f, 0.93f, 0.022f), ajar, linear(Tint.hex(0x7F6244).scale(0.88f + 0.08f * plank)));
        }
    }

    private void masonry() {
        courses(0, y - 0.55f, 0.27f, 0.52f, 0.10f, main, trim);
        box(0, y - 0.47f, 0, x, 0.08f, z, trim);
        box(-x / 2, y - 0.20f, 0, x / 2, 0.20f, z - 0.06f, main); // one merlon to a bay
    }

    /** The front is towards +z. */
    private void rampart() {
        int rows = Math.round(y / 0.17f);
        float h = y / rows;
        for (int row = 0; row < rows; row++) {
            float back = -z + 0.95f * z * row / rows;
            box(0, (row + 0.5f) * h, (back + 0.12f + z) / 2, x, h / 2, (z - back - 0.12f) / 2, (row % 2 == 0 ? trim : main).scale(0.8f));
            for (int i = 0; i < 4; i++) { // the ends of the sods, grass still on them
                Shapes.rock(mb, new Vector3f(-x + (i + (row % 2 == 0 ? 0.35f : 0.65f)) * x / 2, (row + 0.5f) * h, back + 0.14f), new Vector3f(x / 4.2f, h * 0.54f, 0.17f),
                        UPRIGHT, 0.4f, 0.05f, 2, seed, linear(main.mix(trim, 0.6f * dice()).scale(0.84f + 0.3f * dice())));
            }
        }
        for (int i = 0; i < 7; i++) {
            box(-x + (i + 0.5f) * 2 * x / 7, y + 0.03f, 0.48f * z, x / 7 * 0.93f, 0.03f, 0.50f * z, Tint.hex(0x7A6247).scale(0.85f + 0.3f * dice()));
        }
    }

    /** Stones laid in rows from one height to another. */
    private void courses(float from, float to, float high, float wide, float round, Tint a, Tint b) {
        int rows = Math.max(1, Math.round((to - from) / high));
        float h = (to - from) / rows;
        for (int row = 0; row < rows; row++) {
            int n = Math.max(2, Math.round(2 * x / wide));
            float shift = row % 2 == 0 ? 0 : 0.5f;
            for (int i = 0; i < n + (row % 2); i++) {
                float left = Math.max(-x, -x + (i - shift) * 2 * x / n);
                float right = Math.min(x, -x + (i + 1 - shift) * 2 * x / n);
                float batter = 1 - 0.12f * round * row; // field walls lean in as they rise
                Shapes.rock(mb, new Vector3f((left + right) / 2, from + (row + 0.5f) * h, 0),
                        new Vector3f((right - left) / 2, h / 2 * 1.02f, z * batter), UPRIGHT, round, 0.02f, 2, seed,
                        linear(a.mix(b, dice()).scale(0.86f + 0.26f * dice())));
            }
        }
    }

    private void wattle() {
        box(0, y / 2, 0, x, y / 2, z * 0.62f, main);
        for (int i = -1; i <= 1; i++) {
            rod(i * x * 0.94f, 0, 0, i * x * 0.94f, y, 0, z * 0.80f, trim.scale(0.9f + 0.2f * dice()));
        }
        for (float h : new float[] {0.12f, y - 0.09f}) {
            rod(-x, h, 0, x, h, 0, 0.055f, trim);
        }
        Shapes.rock(mb, new Vector3f(0.1f, 0.35f, 0), new Vector3f(x * 0.6f, 0.30f, z * 0.68f), UPRIGHT, 0.7f, 0.05f, 4, 5, linear(main.scale(0.86f)));
    }

    private void hurdle() {
        for (int i = 0; i < 5; i++) {
            float px = -x + (i + 0.5f) * 2 * x / 5;
            rod(px, -0.0f, 0, px + 0.02f, y * (0.92f + 0.08f * dice()), 0, 0.024f, trim);
        }
        for (int row = 0; row < 11; row++) {
            List<Vector3f> path = new ArrayList<>();
            float[] thick = new float[11];
            for (int k = 0; k <= 10; k++) {
                path.add(new Vector3f(-x + k * x / 5, 0.10f + row * 0.076f + 0.008f * dice(), (row % 2 == 0 ? 1 : -1) * 0.034f * FastMath.cos(k * FastMath.PI / 2 + FastMath.HALF_PI / 2)));
                thick[k] = 0.024f;
            }
            Tint t = linear(main.scale(0.8f + 0.4f * dice()));
            Shapes.tube(mb, path, thick, 5, 1, t, t);
        }
    }

    // --- roofs --------------------------------------------------------------------------------

    private float slope() {
        return FastMath.atan2(y, z);
    }

    /** One side of a pitched roof: {@code along} metres in x, {@code down} metres from the ridge, {@code out} from its face. */
    private Vector3f onSlope(int side, float along, float down, float out) {
        float a = slope();
        return new Vector3f(along, y - down * FastMath.sin(a) + out * FastMath.cos(a) - 0.04f, side * (down * FastMath.cos(a) + out * FastMath.sin(a)));
    }

    private void tiles() {
        float run = FastMath.sqrt(y * y + z * z);
        for (int side = -1; side <= 1; side += 2) {
            Quaternion lie = new Quaternion().fromAngleAxis(side * slope(), Vector3f.UNIT_X);
            int rows = 14;
            for (int row = 0; row < rows; row++) { // each row sits a little proud of the one below
                float down = (row + 0.5f) * run / rows;
                Shapes.box(mb, onSlope(side, 0, down, -0.03f), new Vector3f(x, 0.030f, run / rows / 2 * 1.10f),
                        lie.mult(new Quaternion().fromAngleAxis(side * 0.035f, Vector3f.UNIT_X)), linear(main.mix(trim, 0.7f * dice()).scale(0.88f + 0.2f * dice())));
            }
            for (int i = 0; i < 4; i++) { // half-round cover tiles over the joints
                float along = -x + (i + 0.5f) * x / 2;
                Tint t = main.mix(trim, 0.5f * dice()).scale(0.95f + 0.15f * dice());
                Vector3f a = onSlope(side, along, 0.05f, 0.015f);
                Vector3f b = onSlope(side, along, run, 0.015f);
                Shapes.rod(mb, a, b, 0.062f, 0.070f, 7, linear(t));
            }
        }
        rod(-x, y, 0, x, y, 0, 0.10f, main.scale(0.9f));
    }

    private void thatch() {
        float run = FastMath.sqrt(y * y + z * z);
        for (int side = -1; side <= 1; side += 2) {
            Quaternion lie = new Quaternion().fromAngleAxis(side * slope(), Vector3f.UNIT_X);
            for (int row = 0; row < 7; row++) {
                Shapes.box(mb, onSlope(side, 0, (row + 0.5f) * run / 7, -0.09f), new Vector3f(x, 0.11f, run / 14 * 1.12f),
                        lie.mult(new Quaternion().fromAngleAxis(side * 0.05f, Vector3f.UNIT_X)), linear(main.mix(trim, 0.6f * dice()).scale(0.85f + 0.25f * dice())));
            }
        }
        rod(-x, y - 0.05f, 0, x, y - 0.05f, 0, 0.15f, trim);
    }

    private void cone() {
        int sides = 28;
        int rings = 7;
        for (int ring = 0; ring < rings; ring++) {
            float high = ring / (float) rings;
            float low = (ring + 1) / (float) rings;
            for (int i = 0; i < sides; i++) {
                float a0 = FastMath.TWO_PI * i / sides;
                float a1 = FastMath.TWO_PI * (i + 1) / sides;
                Tint t = linear(main.mix(trim, 0.6f * dice()).scale(0.82f + 0.28f * dice()));
                Vector3f p = around(a0, high, 0.02f);
                Vector3f q = around(a0, low, 0.07f);
                Vector3f r = around(a1, low, 0.07f);
                Vector3f s = around(a1, high, 0.02f);
                Vector3f n = p.subtract(q).crossLocal(r.subtract(q)).normalizeLocal();
                face(s, r, q, p, n, t);
                if (ring == rings - 1) { // the cut ends of the straw, and the shade beneath them
                    Vector3f down = new Vector3f(0, -0.20f, 0);
                    face(r, r.add(down), q.add(down), q, new Vector3f(n.x, 0, n.z).normalizeLocal(), linear(trim.scale(0.8f)));
                }
                // Underneath: the lip where this course laps over the next, and the lining, all of one piece.
                face(q, r, around(a1, low, -0.05f), around(a0, low, -0.05f), new Vector3f(0, -1, 0), linear(trim.scale(0.6f)));
                face(around(a1, high, -0.16f), around(a0, high, -0.16f), around(a0, low, -0.16f), around(a1, low, -0.16f), n.negate(), linear(trim.scale(0.5f)));
            }
        }
        rod(0, y - 0.12f, 0, 0, y, 0, 0.14f, trim);
    }

    private Vector3f around(float angle, float down, float out) {
        return new Vector3f(FastMath.cos(angle) * (x * down + out), 0.20f + (y - 0.25f) * (1 - down) + out * 0.5f, FastMath.sin(angle) * (z * down + out));
    }

    private void face(Vector3f a, Vector3f b, Vector3f c, Vector3f d, Vector3f n, Tint t) {
        mb.quad(mb.vertex(a, n, t, 1, 0, 0), mb.vertex(b, n, t, 1, 0, 0), mb.vertex(c, n, t, 1, 0, 0), mb.vertex(d, n, t, 1, 0, 0));
    }

    private void gable() {
        int steps = 10;
        for (int side = -1; side <= 1; side += 2) {
            Vector3f n = new Vector3f(side, 0, 0);
            Tint t = linear(main);
            int peak = mb.vertex(new Vector3f(side * x, y, 0), n, t, 1, 0, 0);
            int left = mb.vertex(new Vector3f(side * x, 0, side * z), n, t, 1, 0, 0);
            int right = mb.vertex(new Vector3f(side * x, 0, -side * z), n, t, 1, 0, 0);
            mb.tri(peak, left, right);
        }
        for (int i = 1; i < steps; i += 3) { // a timber or two showing
            float half = z * (1 - i / (float) steps);
            box(0, y * i / steps, 0, x + 0.015f, 0.045f, half, trim.mix(main, 0.35f));
        }
        box(0, y * 0.45f, 0, x + 0.02f, y * 0.45f, 0.05f, trim.mix(main, 0.35f));
    }

    // --- fires -----------------------------------------------------------------------------------

    private void hearth() {
        for (int i = 0; i < 9; i++) {
            for (int j = 0; j < 7; j++) {
                box(-x + 0.10f + (i + 0.5f) * (2 * x - 0.2f) / 9, 0.045f, -z + 0.10f + (j + 0.5f) * (2 * z - 0.2f) / 7,
                        x / 10, 0.045f, z / 8, main.mix(trim, Math.max(0, 0.9f - 1.3f * FastMath.sqrt(FastMath.sqr((i - 4) / 4.5f) + FastMath.sqr((j - 3) / 3.5f)))).scale(0.85f + 0.3f * dice()));
            }
        }
        for (int side = -1; side <= 1; side += 2) {
            box(side * (x - 0.05f), 0.08f, 0, 0.05f, 0.08f, z, Tint.hex(0xA79B84));
        }
        box(0, 0.08f, -z + 0.05f, x, 0.08f, 0.05f, Tint.hex(0xA79B84));
        for (int i = 0; i < 5; i++) { // logs on the fire
            float a = i * 1.25f;
            rod(FastMath.cos(a) * 0.30f, 0.10f, FastMath.sin(a) * 0.26f, -FastMath.cos(a) * 0.06f, 0.20f, -FastMath.sin(a) * 0.06f, 0.038f, Tint.hex(0x4B3626));
        }
        Vector3f top = new Vector3f(0, y, 0);
        for (int i = 0; i < 3; i++) { // a pot hung over it from three irons
            float a = 0.5f + i * FastMath.TWO_PI / 3;
            Shapes.rod(mb, new Vector3f(FastMath.cos(a) * 0.46f, 0.05f, FastMath.sin(a) * 0.42f), top, 0.012f, 0.012f, 5, linear(IRON));
        }
        rod(0, 0.66f, 0, 0, y, 0, 0.007f, IRON);
        Shapes.rock(mb, new Vector3f(0, 0.54f, 0), new Vector3f(0.17f, 0.14f, 0.17f), UPRIGHT, 1, 0.01f, 5, 3, linear(DARK));
        ring(0, 0.645f, 0, 0.15f, 0.015f, IRON);
    }

    private void kiln() {
        float r = z;
        float cx = -x + r;
        Shapes.rock(mb, new Vector3f(cx, 0.42f * y, 0), new Vector3f(r, 0.50f * y, r), UPRIGHT, 1, 0.03f, 8, 4, linear(main));
        ring(cx, 0.90f * y, 0, 0.20f, 0.06f, main.scale(0.8f));
        disc(cx, 0.90f * y, 0, 0.19f, DARK);
        for (int side = -1; side <= 1; side += 2) {
            Shapes.rock(mb, new Vector3f(cx + r + 0.18f, 0.18f, side * 0.26f), new Vector3f(0.42f, 0.20f, 0.12f), UPRIGHT, 0.5f, 0.04f, 4, 7 + side, linear(main.scale(0.85f)));
        }
        Shapes.rock(mb, new Vector3f(cx + r * 0.95f, 0.42f, 0), new Vector3f(0.20f, 0.11f, 0.36f), UPRIGHT, 0.5f, 0.04f, 4, 9, linear(main.scale(0.9f)));
        box(cx + r + 0.18f, 0.02f, 0, 0.42f, 0.02f, 0.18f, trim);
    }

    // --- small things --------------------------------------------------------------------------

    private void table() {
        float top = y - 0.12f;
        for (int i = -1; i <= 1; i++) {
            box(0, top - 0.025f, i * z * 0.66f, x, 0.025f, z * 0.32f, main.scale(0.9f + 0.1f * i));
        }
        for (int end = -1; end <= 1; end += 2) {
            float px = end * x * 0.72f;
            rod(px, 0, -z * 0.8f, px, top - 0.04f, z * 0.45f, 0.035f, main.scale(0.7f));
            rod(px, 0, z * 0.8f, px, top - 0.04f, -z * 0.45f, 0.035f, main.scale(0.7f));
        }
        for (int i = 0; i < 9; i++) { // coins counted into little piles, and a cup to hold one down
            float px = -0.30f + 0.14f * (i % 3);
            float pz = -0.12f + 0.12f * (i / 3);
            float h = 0.008f + 0.012f * (i * 7 % 4);
            Shapes.rod(mb, new Vector3f(px, top, pz), new Vector3f(px, top + h, pz), 0.021f, 0.021f, 9, linear(trim.scale(0.85f + 0.3f * dice())));
        }
        Shapes.tube(mb, List.of(new Vector3f(0.33f, top, 0.05f), new Vector3f(0.33f, top + 0.05f, 0.05f), new Vector3f(0.33f, y, 0.05f)), new float[] {0.030f, 0.045f, 0.050f}, 12, 1,
                linear(Tint.hex(0xA8442C)), linear(Tint.hex(0xB9513A)));
    }

    /** A post with a cloak hanging from it. The back is left open, as cloth is. */
    private void cloak() {
        rod(0, 0, -0.08f, 0, y, -0.08f, 0.050f, trim);
        rod(0, y - 0.18f, -0.08f, 0, y - 0.12f, 0.12f, 0.018f, trim.scale(0.8f));
        int folds = 14;
        Vector3f[][] cloth = new Vector3f[5][folds + 1];
        for (int row = 0; row < 5; row++) {
            float t = row / 4f;
            float wide = 0.07f + (x - 0.08f) * FastMath.pow(t, 0.6f);
            for (int i = 0; i <= folds; i++) {
                float a = FastMath.PI * i / folds;
                float fold = 1 + 0.13f * t * FastMath.sin(i * 2.3f);
                cloth[row][i] = new Vector3f(-FastMath.cos(a) * wide * fold, y - 0.14f - t * (y - 0.55f), -0.03f + FastMath.sin(a) * (0.09f + 0.20f * t) * fold);
            }
        }
        for (int row = 0; row < 4; row++) {
            for (int i = 0; i < folds; i++) {
                Vector3f a = cloth[row][i];
                Vector3f b = cloth[row + 1][i];
                Vector3f c = cloth[row + 1][i + 1];
                Vector3f d = cloth[row][i + 1];
                Vector3f n = c.subtract(b).crossLocal(a.subtract(b)).normalizeLocal();
                Tint t = linear(main.scale(0.82f + 0.3f * (i % 2) * 0.6f + 0.05f * row));
                face(a, b, c, d, n, t);
                face(d, c, b, a, n.negate(), linear(main.scale(0.5f)));
            }
        }
        Shapes.rock(mb, new Vector3f(0.02f, y - 0.20f, 0.09f), new Vector3f(0.022f, 0.034f, 0.014f), UPRIGHT, 0.8f, 0, 3, 2, linear(Tint.hex(0xC79A45)));
    }

    /** On a flat stone, still with something in it. */
    private void bowl() {
        Shapes.rock(mb, new Vector3f(0, 0.07f, 0), new Vector3f(x, 0.07f, z * 0.88f), Shapes.yaw(0.4f), 0.45f, 0.04f, 4, 8, linear(trim));
        float foot = 0.135f;
        Shapes.tube(mb, List.of(new Vector3f(0, foot, 0), new Vector3f(0, foot + 0.03f, 0), new Vector3f(0, foot + 0.09f, 0), new Vector3f(0, y, 0)),
                new float[] {0.06f, 0.07f, 0.13f, 0.155f}, 18, 1, linear(main), linear(main));
        ring(0, y, 0, 0.150f, 0.009f, main.scale(1.15f));
        disc(0, y + 0.004f, 0, 0.142f, Tint.hex(0x8D7444));
        rod(0.02f, y, 0, 0.17f, y + 0.055f, 0.08f, 0.009f, Tint.hex(0x7A5F42));
    }

    private void chest() {
        float lid = y * 0.70f;
        box(0, lid / 2 + 0.03f, 0, x, lid / 2 - 0.03f, z, main);
        for (int i = 0; i < 4; i++) {
            box((i < 2 ? 1 : -1) * (x - 0.05f), 0.04f, (i % 2 == 0 ? 1 : -1) * (z - 0.05f), 0.05f, 0.04f, 0.05f, main.scale(0.7f));
        }
        Shapes.tube(mb, List.of(new Vector3f(-x, lid, 0), new Vector3f(x, lid, 0)), new float[] {z, z}, 14, 0.66f, linear(main.scale(0.92f)), linear(main.scale(0.92f)));
        for (int side = -1; side <= 1; side += 2) {
            box(side * x * 0.6f, lid / 2 + 0.02f, 0, 0.022f, lid / 2, z + 0.008f, trim.scale(0.6f));
        }
        box(0, lid - 0.06f, z + 0.006f, 0.055f, 0.07f, 0.010f, trim);
    }

    /** Leaned together with a shield against them. */
    private void spears() {
        Vector3f tie = new Vector3f(0, y * 0.72f, -0.06f);
        for (int i = 0; i < 3; i++) {
            float a = 0.4f + i * FastMath.TWO_PI / 3;
            Vector3f foot = new Vector3f(FastMath.cos(a) * 0.36f, 0, FastMath.sin(a) * 0.22f - 0.06f);
            Vector3f up = tie.subtract(foot).normalizeLocal();
            float reach = (y - 0.22f) / up.y;
            Vector3f neck = foot.add(up.mult(reach));
            Shapes.rod(mb, foot, neck, 0.016f, 0.014f, 6, linear(Tint.hex(0x8A6D4A)));
            Shapes.tube(mb, List.of(neck, neck.add(up.mult(0.07f)), neck.add(up.mult(0.22f))), new float[] {0.014f, 0.030f, 0.003f}, 6, 0.4f, linear(trim), linear(trim));
        }
        Quaternion lean = new Quaternion().fromAngleAxis(-0.26f, Vector3f.UNIT_X);
        Vector3f middle = new Vector3f(0, 0.56f, 0.20f);
        for (int i = -3; i <= 3; i++) { // curved, so built of staves
            Vector3f at = lean.mult(new Vector3f(i * 0.098f, 0, -0.012f * i * i)).addLocal(middle);
            Shapes.box(mb, at, new Vector3f(0.051f, 0.54f, 0.014f), lean.mult(Shapes.yaw(i * 0.16f)), linear(main.scale(1 - 0.03f * Math.abs(i))));
        }
        Shapes.rock(mb, middle.add(lean.mult(new Vector3f(0, 0, 0.03f))), new Vector3f(0.10f, 0.10f, 0.06f), lean, 1, 0, 4, 2, linear(trim));
        for (int side = -1; side <= 1; side += 2) {
            Shapes.box(mb, middle.add(lean.mult(new Vector3f(0, side * 0.30f, 0.018f))), new Vector3f(0.020f, 0.18f, 0.006f), lean, linear(Tint.hex(0xC79A45)));
        }
    }

    private void timber() {
        for (int row = 0; row < 3; row++) {
            for (int i = 0; i < 4 - row; i++) {
                float pz = (i - (3 - row) / 2f) * 0.19f;
                float turn = (dice() - 0.5f) * 0.05f;
                Shapes.box(mb, new Vector3f((dice() - 0.5f) * 0.12f, 0.12f + row * 0.13f, pz), new Vector3f(x * 0.92f, 0.058f, 0.088f), Shapes.yaw(turn), linear(main.scale(0.82f + 0.3f * dice())));
            }
        }
        for (int side = -1; side <= 1; side += 2) {
            box(side * x * 0.6f, 0.03f, 0, 0.05f, 0.03f, z, trim);
        }
        rod(x * 0.3f, 0.48f, -0.05f, x * 0.62f, 0.48f, 0.10f, 0.016f, trim); // somebody's hammer
        Shapes.box(mb, new Vector3f(x * 0.62f, 0.48f, 0.10f), new Vector3f(0.022f, 0.022f, 0.07f), Shapes.yaw(-0.4f), linear(IRON));
    }

    /** Hood, cloak and nothing more. There is no face to see. */
    private void figure() {
        Shapes.tube(mb, List.of(new Vector3f(0, 0, 0), new Vector3f(0, 0.25f, 0), new Vector3f(0, 0.75f, 0), new Vector3f(0, 1.15f, -0.01f), new Vector3f(0, 1.36f, 0), new Vector3f(0, 1.45f, 0.01f)),
                new float[] {0.27f, 0.265f, 0.235f, 0.235f, 0.19f, 0.09f}, 14, 0.74f, linear(main.scale(0.8f)), linear(main));
        Shapes.rock(mb, new Vector3f(0, 1.55f, 0.015f), new Vector3f(0.118f, 0.150f, 0.135f), UPRIGHT, 1, 0.01f, 6, 3, linear(main));
        Shapes.rock(mb, new Vector3f(0, 1.42f, 0), new Vector3f(0.20f, 0.09f, 0.15f), UPRIGHT, 0.9f, 0.02f, 5, 6, linear(trim));
        rod(0.29f, 0, 0.12f, 0.27f, 1.32f, 0.10f, 0.014f, Tint.hex(0x6B5138));
    }

    // --- tools ----------------------------------------------------------------------------------

    private float dice() {
        return Noise.hash(seed++, 5, 1217);
    }

    private void box(float cx, float cy, float cz, float hx, float hy, float hz, Tint t) {
        Shapes.box(mb, new Vector3f(cx, cy, cz), new Vector3f(hx, hy, hz), UPRIGHT, linear(t));
    }

    private void rod(float ax, float ay, float az, float bx, float by, float bz, float r, Tint t) {
        Shapes.rod(mb, new Vector3f(ax, ay, az), new Vector3f(bx, by, bz), r, r, 7, linear(t));
    }

    private void ring(float cx, float cy, float cz, float r, float thick, Tint t) {
        List<Vector3f> path = new ArrayList<>();
        float[] radii = new float[19];
        for (int i = 0; i <= 18; i++) {
            float a = FastMath.TWO_PI * i / 18;
            path.add(new Vector3f(cx + r * FastMath.cos(a), cy, cz + r * FastMath.sin(a)));
            radii[i] = thick;
        }
        Shapes.tube(mb, path, radii, 6, 1, linear(t), linear(t));
    }

    private void disc(float cx, float cy, float cz, float r, Tint t) {
        int middle = mb.vertex(new Vector3f(cx, cy, cz), Vector3f.UNIT_Y, linear(t), 1, 0, 0);
        int last = -1;
        for (int i = 0; i <= 18; i++) {
            float a = -FastMath.TWO_PI * i / 18;
            int p = mb.vertex(new Vector3f(cx + r * FastMath.cos(a), cy, cz + r * FastMath.sin(a)), Vector3f.UNIT_Y, linear(t), 1, 0, 0);
            if (last >= 0) {
                mb.tri(middle, last, p);
            }
            last = p;
        }
    }

    /** The engine's own materials want vertex colours in linear light. */
    private static Tint linear(Tint t) {
        ColorRGBA c = t.linear();
        return new Tint(c.r, c.g, c.b);
    }
}
