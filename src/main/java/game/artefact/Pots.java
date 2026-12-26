package game.artefact;

import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import game.world.MeshBuilder;
import game.world.Noise;
import game.world.Tint;

import java.util.Map;
import java.util.Set;

/**
 * Stand-ins for pottery. Each pot is thrown whole, as a profile turned on a wheel, and then broken along
 * wandering lines that depend only on the pot. So every piece fits its neighbours, on the bench and in
 * the mended pot alike.
 */
final class Pots {
    /** Pieces in the body and around the rim; the base is the one left over. */
    private static final int BODY = 3;
    private static final int RIM = Vessel.PIECES - 1 - BODY;
    private static final float CRACK = 0.006f;

    /**
     * @param profile radius and height from the middle of the base up to the rim
     * @param low     where along the profile the base ends, 0 to 1
     * @param high    where the rim pieces begin
     * @param paste   colour of the clay where it is broken
     */
    private record Form(float[][] profile, float wall, float low, float high, Tint paste, int seed) {
    }

    private static final Map<String, Form> FORMS = Map.of(
            "samian_bowl", new Form(new float[][] {{0, 0.06f}, {0.20f, 0.06f}, {0.27f, 0}, {0.33f, 0.01f}, {0.36f, 0.09f}, {0.58f, 0.18f},
                    {0.79f, 0.36f}, {0.90f, 0.58f}, {0.94f, 0.80f}, {0.97f, 0.98f}, {0.98f, 1.02f}}, 0.050f, 0.40f, 0.70f, Tint.hex(0xE0A98C), 821),
            "cooking_jar", new Form(new float[][] {{0, 0}, {0.30f, 0}, {0.40f, 0.03f}, {0.54f, 0.24f}, {0.67f, 0.52f}, {0.70f, 0.80f},
                    {0.61f, 1.06f}, {0.48f, 1.22f}, {0.46f, 1.32f}, {0.55f, 1.44f}, {0.62f, 1.50f}}, 0.055f, 0.26f, 0.60f, Tint.hex(0x9A8C7E), 823),
            "green_jug", new Form(new float[][] {{0, 0.02f}, {0.30f, 0.01f}, {0.41f, 0.02f}, {0.52f, 0.30f}, {0.61f, 0.65f}, {0.60f, 0.98f},
                    {0.47f, 1.28f}, {0.35f, 1.50f}, {0.31f, 1.68f}, {0.33f, 1.86f}, {0.37f, 1.96f}}, 0.050f, 0.26f, 0.58f, Tint.hex(0xD9B78E), 827),
            "slipware_dish", new Form(new float[][] {{0, 0.03f}, {0.25f, 0.02f}, {0.48f, 0}, {0.62f, 0.03f}, {0.76f, 0.13f}, {0.87f, 0.25f},
                    {0.97f, 0.33f}, {1.08f, 0.36f}, {1.13f, 0.40f}}, 0.050f, 0.36f, 0.66f, Tint.hex(0xC98A5E), 829));

    private Pots() {
    }

    /** All of the pot in plain plaster, very slightly sunk, so that it fills the cracks between pieces as well as the gaps. */
    static void core(MeshBuilder mb, String vessel, Set<Integer> found) {
        for (int piece = 0; piece < Vessel.PIECES; piece++) {
            piece(mb, vessel, piece, true, !found.contains(piece));
        }
    }

    static void piece(MeshBuilder mb, String vessel, int piece) {
        piece(mb, vessel, piece, false, true);
    }

    private static void piece(MeshBuilder mb, String vessel, int piece, boolean filler, boolean handle) {
        Form f = FORMS.get(vessel);
        float crack = filler ? -CRACK : CRACK;
        int band = piece == 0 ? 0 : piece <= BODY ? 1 : 2;
        int count = band == 0 ? 1 : band == 1 ? BODY : RIM;
        int place = band == 0 ? 0 : band == 1 ? piece - 1 : piece - 1 - BODY;
        int across = band == 0 ? 90 : band == 1 ? 60 : 45;
        int up = band == 0 ? 18 : 28;
        float[][] us = new float[across + 1][up + 1];
        float[][] vs = new float[across + 1][up + 1];
        for (int i = 0; i <= across; i++) {
            for (int j = 0; j <= up; j++) {
                float t = j / (float) up;
                float s = i / (float) across;
                float gap = crack * count;
                float from = seam(f, band, count, place, t);
                float to = place + 1 == count ? 1 + seam(f, band, count, 0, t) : seam(f, band, count, place + 1, t);
                float u = band == 0 ? s : Noise.lerp(from, to, Noise.lerp(gap, 1 - gap, s));
                float bottom = band == 0 ? 0 : ledge(f, band - 1, u) + crack;
                float top = band == 2 ? 1 : ledge(f, band, u) - crack;
                us[i][j] = u;
                vs[i][j] = Noise.lerp(bottom, top, t);
            }
        }
        int[][] outer = skin(mb, vessel, f, us, vs, true, filler);
        int[][] inner = skin(mb, vessel, f, us, vs, false, filler);
        for (int i = 0; i < across; i++) {
            for (int j = 0; j < up; j++) {
                mb.quad(outer[i][j], outer[i][j + 1], outer[i + 1][j + 1], outer[i + 1][j]);
                mb.quad(inner[i][j], inner[i + 1][j], inner[i + 1][j + 1], inner[i][j + 1]);
            }
        }
        for (int i = 0; i < across; i++) {
            if (band > 0) {
                edge(mb, vessel, f, us[i][0], vs[i][0], us[i + 1][0], vs[i + 1][0], false, filler);
            }
            edge(mb, vessel, f, us[i + 1][up], vs[i + 1][up], us[i][up], vs[i][up], band == 2, filler);
        }
        for (int j = 0; j < up && band > 0; j++) {
            edge(mb, vessel, f, us[0][j + 1], vs[0][j + 1], us[0][j], vs[0][j], false, filler);
            edge(mb, vessel, f, us[across][j], vs[across][j], us[across][j + 1], vs[across][j + 1], false, filler);
        }
        if (handle && vessel.equals("green_jug") && piece == 1 + BODY) {
            handle(mb, f, (us[0][0] + us[across][0]) / 2, filler);
        }
    }

    /** Turns a loose piece so that its better side faces +z, the way everything else is presented. */
    static Quaternion presented(String vessel, int piece) {
        Form f = FORMS.get(vessel);
        boolean inside = vessel.equals("slipware_dish");
        if (piece == 0) {
            return new Quaternion().fromAngleAxis(inside ? FastMath.HALF_PI : -FastMath.HALF_PI, Vector3f.UNIT_X);
        }
        int band = piece <= BODY ? 1 : 2;
        int count = band == 1 ? BODY : RIM;
        int place = band == 1 ? piece - 1 : piece - 1 - BODY;
        float u = (seam(f, band, count, place, 0.5f) + (place + 1 == count ? 1 + seam(f, band, count, 0, 0.5f) : seam(f, band, count, place + 1, 0.5f))) / 2;
        float[] s = section(f, band == 1 ? (f.low + f.high) / 2 : (f.high + 1) / 2);
        float a = FastMath.TWO_PI * u;
        Vector3f out = new Vector3f(FastMath.cos(a) * s[2], s[3], FastMath.sin(a) * s[2]);
        Quaternion q = new Quaternion();
        // Straightens a view along `out` into one along z, with the rim still at the top.
        q.lookAt(inside ? out.negate() : out, inside ? new Vector3f(FastMath.cos(a), 0.2f, FastMath.sin(a)) : Vector3f.UNIT_Y);
        return q.inverse();
    }

    // --- where it broke ------------------------------------------------------------------

    /** Straight runs between random corners, joining up with itself after a full turn. */
    private static float zigzag(float at, int corners, int seed) {
        float x = (at - (float) Math.floor(at)) * corners;
        int k = (int) x;
        float a = Noise.hash(k % corners, 5, seed);
        float b = Noise.hash((k + 1) % corners, 5, seed);
        return Noise.lerp(a, b, x - k) - 0.5f;
    }

    /** The break running round the pot above a band. */
    private static float ledge(Form f, int band, float u) {
        return (band == 0 ? f.low : f.high) + 0.15f * zigzag(u, 11, f.seed + band) + 0.03f * zigzag(u, 47, f.seed + band + 10);
    }

    /** A break running up through a band. */
    private static float seam(Form f, int band, int count, int k, float t) {
        float slant = (Noise.hash(k, band, f.seed + 20) - 0.5f) * 0.16f * (t - 0.5f);
        return (k + 0.35f * band) / count + slant + 0.05f * zigzag(t * 0.98f, 5, f.seed + 30 + band * 7 + k)
                + 0.012f * zigzag(t * 0.98f, 17, f.seed + 60 + band * 7 + k);
    }

    // --- the pot itself ------------------------------------------------------------------

    /** Radius and height along the profile, through its points in a smooth curve. */
    private static float[] profile(Form f, float v) {
        float[][] p = f.profile;
        float x = Math.max(0, Math.min(1, v)) * (p.length - 1);
        int k = Math.min((int) x, p.length - 2);
        float t = x - k;
        float[] at = new float[2];
        for (int axis = 0; axis < 2; axis++) {
            float a = p[Math.max(0, k - 1)][axis];
            float b = p[k][axis];
            float c = p[k + 1][axis];
            float d = p[Math.min(p.length - 1, k + 2)][axis];
            at[axis] = 0.5f * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t);
        }
        return at;
    }

    /** Radius, height, and the outward direction in the same two axes. */
    private static float[] section(Form f, float v) {
        float[] at = profile(f, v);
        float[] a = profile(f, v - 0.01f);
        float[] b = profile(f, v + 0.01f);
        float dr = b[0] - a[0];
        float dy = b[1] - a[1];
        float length = Math.max(1e-6f, FastMath.sqrt(dr * dr + dy * dy));
        return new float[] {at[0], at[1], dy / length, -dr / length};
    }

    private static Vector3f point(String vessel, Form f, float u, float v, boolean outside, boolean filler) {
        float[] s = section(f, v);
        float sunk = filler ? 0.009f : 0;
        float off = outside ? (filler ? -sunk : relief(vessel, u, s[1])) : sunk - f.wall;
        float r = Math.max(0, s[0] + s[2] * off);
        float a = FastMath.TWO_PI * u;
        return new Vector3f(FastMath.cos(a) * r, s[1] + s[3] * off, FastMath.sin(a) * r);
    }

    private static int[][] skin(MeshBuilder mb, String vessel, Form f, float[][] us, float[][] vs, boolean outside, boolean filler) {
        int[][] id = new int[us.length][us[0].length];
        float e = 0.004f;
        for (int i = 0; i < us.length; i++) {
            for (int j = 0; j < us[0].length; j++) {
                float u = us[i][j];
                float v = vs[i][j];
                float[] s = section(f, v);
                float a = FastMath.TWO_PI * u;
                Vector3f out = new Vector3f(FastMath.cos(a) * s[2], s[3], FastMath.sin(a) * s[2]);
                Vector3f n = out;
                if (outside && !filler && s[0] > 0.1f) {
                    Vector3f round = point(vessel, f, u + e, v, true, false).subtractLocal(point(vessel, f, u - e, v, true, false));
                    Vector3f up = point(vessel, f, u, v + e, true, false).subtractLocal(point(vessel, f, u, v - e, true, false));
                    Vector3f facing = up.crossLocal(round);
                    if (facing.lengthSquared() > 1e-14f) {
                        n = facing.normalizeLocal();
                        if (n.dot(out) < 0) {
                            n.negateLocal();
                        }
                    }
                }
                Vector3f p = point(vessel, f, u, v, outside, filler);
                Tint t = filler ? Tint.hex(0xFFFFFF) : linear(colour(vessel, u, v, s[1], outside));
                id[i][j] = mb.vertex(p, outside ? n : out.negate(), t, 1, 0, 0);
            }
        }
        return id;
    }

    /** The thickness of the wall between two points on a piece's outline. */
    private static void edge(MeshBuilder mb, String vessel, Form f, float u0, float v0, float u1, float v1, boolean lip, boolean filler) {
        Vector3f a = point(vessel, f, u0, v0, true, filler);
        Vector3f b = point(vessel, f, u1, v1, true, filler);
        Vector3f c = point(vessel, f, u1, v1, false, filler);
        Vector3f d = point(vessel, f, u0, v0, false, filler);
        Vector3f n = b.subtract(a).crossLocal(d.subtract(a));
        if (n.lengthSquared() < 1e-14f) {
            return;
        }
        n.normalizeLocal();
        if (lip && n.y < 0) {
            n.negateLocal();
        }
        Tint t = filler ? Tint.hex(0xFFFFFF) : linear(lip ? colour(vessel, u0, 1, 9, true) : f.paste);
        mb.quad(mb.vertex(a, n, t, 1, 0, 0), mb.vertex(b, n, t, 1, 0, 0), mb.vertex(c, n, t, 1, 0, 0), mb.vertex(d, n, t, 1, 0, 0));
    }

    /** A strap from just under the rim, snapped off where it met the shoulder. */
    private static void handle(MeshBuilder mb, Form f, float u, boolean filler) {
        float a = FastMath.TWO_PI * u;
        float[][] path = {{0.30f, 1.80f}, {0.47f, 1.84f}, {0.62f, 1.72f}, {0.70f, 1.50f}, {0.69f, 1.28f}, {0.60f, 1.10f}};
        java.util.List<Vector3f> strap = new java.util.ArrayList<>();
        for (float[] p : path) {
            strap.add(new Vector3f(FastMath.cos(a) * p[0], p[1], FastMath.sin(a) * p[0]));
        }
        Tint glaze = filler ? Tint.hex(0xFFFFFF) : linear(Tint.hex(0x5E8238));
        Tint clay = filler ? glaze : linear(f.paste);
        game.world.Shapes.tube(mb, strap, new float[] {0.07f, 0.075f, 0.07f, 0.066f, 0.062f, 0.060f}, 12, 0.55f, glaze, glaze.mix(clay, 0.35f));
    }

    // --- decoration ----------------------------------------------------------------------

    /** What the mould or the potter's fingers left standing on the outside. */
    private static float relief(String vessel, float u, float y) {
        return switch (vessel) {
            case "samian_bowl" -> {
                float b = (y - 0.42f) / 0.155f;
                float beads = 0.012f * bump(y - 0.63f, 0.016f) * (0.55f + 0.45f * FastMath.cos(FastMath.TWO_PI * u * 40))
                        + 0.012f * bump(y - 0.235f, 0.016f);
                if (Math.abs(b) > 1.05f) {
                    yield beads;
                }
                float x = u * 9;
                float a = 2 * (x - (float) Math.floor(x)) - 1;
                float d = FastMath.sqrt(a * a + b * b);
                float leaf = bump(d - 0.30f - 0.10f * FastMath.cos(5 * FastMath.atan2(b, a)), 0.12f);
                yield beads + 0.020f * Math.max(bump(d - 0.80f, 0.09f), Math.max(0.8f * leaf, 0.7f * bump(Math.abs(a) - 1, 0.07f)));
            }
            case "green_jug" -> {
                float x = u * 8;
                float a = x - (float) Math.floor(x) - 0.5f;
                yield y > 0.35f && y < 1.18f ? 0.022f * bump(a, 0.07f) * (0.7f + 0.3f * FastMath.cos(y * 70)) : 0;
            }
            case "slipware_dish" -> y > 0.34f ? 0.010f * FastMath.cos(FastMath.TWO_PI * u * 36) : 0;
            default -> 0;
        };
    }

    private static float bump(float off, float width) {
        return FastMath.exp(-off * off / (width * width));
    }

    /** Multiplies the vessel's own surface colour. */
    private static Tint colour(String vessel, float u, float v, float y, boolean outside) {
        float mottle = Noise.fbm(FastMath.cos(FastMath.TWO_PI * u) * 3 + 9, FastMath.sin(FastMath.TWO_PI * u) * 3 + y * 5, 3, 831);
        return switch (vessel) {
            case "cooking_jar" -> {
                Tint soot = Tint.hex(0xA6A29C).scale(0.75f + 0.45f * mottle);
                float a = u * 12 + y * 2.2f;
                float b = u * 12 - y * 2.2f;
                float off = Math.min(Math.abs(a - Math.round(a)), Math.abs(b - Math.round(b)));
                float zone = Noise.smooth(0.40f, 0.46f, y) * (1 - Noise.smooth(0.94f, 1.00f, y));
                yield outside ? soot.mix(Tint.hex(0xFFFFFF), zone * (1 - Noise.smooth(0.03f, 0.12f, off))) : soot;
            }
            case "green_jug" -> {
                Tint buff = Tint.hex(0xCFA878).scale(0.88f + 0.24f * mottle);
                float run = 0.62f - 0.30f * Noise.smooth(0.45f, 0.75f, Noise.hash(Math.floorMod(Math.round(u * 22), 22), 3, 833));
                Tint glaze = Tint.hex(0x47692C).mix(Tint.hex(0x8FA046), Noise.smooth(0.35f, 0.7f, mottle));
                yield !outside && v < 0.9f ? buff : buff.mix(glaze, Noise.smooth(run - 0.03f, run + 0.03f, y));
            }
            case "slipware_dish" -> {
                if (outside && y < 9) {
                    yield Tint.hex(0xB97F50).scale(0.88f + 0.24f * mottle);
                }
                Tint honey = Tint.hex(0xE3AC3E).scale(0.90f + 0.18f * mottle);
                float wave = 0.024f * FastMath.sin(FastMath.TWO_PI * u * 14);
                boolean trailed = Math.abs(v - 0.30f) < 0.018f || Math.abs(v - 0.55f - wave) < 0.018f
                        || Math.abs(v - 0.63f - wave) < 0.018f || Math.abs(v - 0.90f) < 0.022f
                        || v < 0.22f && Math.abs(FastMath.sin(FastMath.TWO_PI * u * 3)) * 0.2f > v - 0.02f && v > 0.05f;
                yield trailed ? Tint.hex(0x5B2C16) : honey;
            }
            default -> Tint.hex(0xFFFFFF).scale(0.92f + 0.12f * mottle);
        };
    }

    /** The engine's own materials want vertex colours in linear light. */
    static Tint linear(Tint t) {
        var c = t.linear();
        return new Tint(c.r, c.g, c.b);
    }
}
