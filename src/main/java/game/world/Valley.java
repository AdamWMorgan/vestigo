package game.world;

import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;

import static game.world.Noise.fbm;
import static game.world.Noise.lerp;
import static game.world.Noise.smooth;

/**
 * The lie of the land. One pure description of the meadow (heights, stream, earthwork, wall,
 * tracks) that terrain, props, burials and the player all read, so nothing drifts apart.
 *
 * <p>Axes: +x east, -z north. The river-stream runs north to south down the east side; the
 * playing-card earthwork sits in the west; the modern fence and gate are to the south.
 */
public final class Valley {
    /** Half-width of the detailed, walkable terrain square. */
    public static final float INNER = 104;
    public static final float WATER_LEVEL = 0;
    public static final float FORD_Z = 30;

    public static final float FORT_X = -22;
    public static final float FORT_Z = -14;
    public static final float FORT_HALF_X = 24;
    public static final float FORT_HALF_Z = 17;
    private static final float FORT_COS = FastMath.cos(0.21f);
    private static final float FORT_SIN = FastMath.sin(0.21f);

    public static final Vector2f START = new Vector2f(-7, 49);

    /** The restoration bench: a level spot beside the path, in plain sight of the gate. */
    public static final Vector2f BENCH = new Vector2f(-10.6f, 39.8f);
    public static final float BENCH_YAW = 0.32f;

    /** Ancient field wall, broken by a gap wide enough to stroll through. */
    public static final Vector2f[][] WALL = {
        {v(-80, -49), v(-58, -46), v(-38, -50), v(-20, -48)},
        {v(-15.5f, -47.5f), v(0, -49), v(12, -45), v(21, -46)}
    };

    /** Post-and-rail boundary along the south, with the farm gate in the gap. */
    public static final Vector2f[][] FENCE = {
        {v(-88, 57), v(-60, 61), v(-34, 59), v(-9.2f, 61)},
        {v(-4.8f, 61), v(12, 60), v(29, 62)},
        {v(44, 61), v(66, 58), v(88, 60)}
    };

    public static final Vector2f GATE = v(-7, 61);

    public static final Vector2f[][] TRACKS = {
        {v(-7, 70), v(-7, 58), v(-4, 42), v(-10, 24), v(-18.5f, 3), v(-20, -6)},
        {v(-4, 42), v(10, 35), v(28, 31), v(47, 30), v(64, 27), v(90, 20)}
    };

    private static final int SEED = 4127;

    private final SurveyZones zones;

    /** The land itself never changes; the seed only decides what lies forgotten under the meadow. */
    public Valley(long seed) {
        zones = new SurveyZones(this, seed);
    }

    public SurveyZones zones() {
        return zones;
    }

    private static Vector2f v(float x, float z) {
        return new Vector2f(x, z);
    }

    public float streamX(float z) {
        return 36 + 13 * FastMath.sin(z * 0.038f + 0.6f) + 5 * FastMath.sin(z * 0.09f);
    }

    /** Unit downstream direction (towards the south). */
    public Vector3f streamFlow(float z) {
        return new Vector3f(streamX(z + 0.5f) - streamX(z - 0.5f), 0, 1).normalizeLocal();
    }

    /** Approximate perpendicular distance to the stream's centre line. */
    public float streamDistance(float x, float z) {
        float slope = streamX(z + 0.5f) - streamX(z - 0.5f);
        return Math.abs(x - streamX(z)) / FastMath.sqrt(1 + slope * slope);
    }

    private float fordness(float z) {
        float t = (z - FORD_Z) / 6.5f;
        return FastMath.exp(-t * t);
    }

    public float streamHalfWidth(float z) {
        return 2.5f + 2.4f * fordness(z) + 0.5f * FastMath.sin(z * 0.21f);
    }

    /** Position in the earthwork's own rotated frame. */
    public Vector2f toFort(float x, float z) {
        float dx = x - FORT_X;
        float dz = z - FORT_Z;
        return new Vector2f(dx * FORT_COS - dz * FORT_SIN, dx * FORT_SIN + dz * FORT_COS);
    }

    public Vector2f fromFort(float lx, float lz) {
        return new Vector2f(FORT_X + lx * FORT_COS + lz * FORT_SIN, FORT_Z - lx * FORT_SIN + lz * FORT_COS);
    }

    /** Signed distance to the rounded playing-card outline; negative inside. */
    public float fortDistance(float x, float z) {
        Vector2f p = toFort(x, z);
        return roundedBox(p.x, p.y, FORT_HALF_X, FORT_HALF_Z, 6);
    }

    static float roundedBox(float x, float z, float hx, float hz, float r) {
        float qx = Math.abs(x) - hx + r;
        float qz = Math.abs(z) - hz + r;
        float ox = Math.max(qx, 0);
        float oz = Math.max(qz, 0);
        return FastMath.sqrt(ox * ox + oz * oz) + Math.min(Math.max(qx, qz), 0) - r;
    }

    public float height(float x, float z) {
        float d = streamDistance(x, z);
        float roll = (fbm(x * 0.021f, z * 0.021f, 3, SEED) - 0.5f) * 4.6f;
        float bumps = (fbm(x * 0.13f, z * 0.13f, 2, SEED + 5) - 0.5f) * 0.34f;
        float h = 0.75f + smooth(5, 75, d) * 3.6f + roll * smooth(6, 34, d) + bumps * smooth(4, 10, d);
        h = Math.max(h, 0.42f + 0.1f * bumps);

        float r = FastMath.sqrt(x * x + z * z);
        float rise = Math.max(0, r - 90) / 130;
        float flank = 0.20f + 0.80f * smooth(20, 190, d);
        float broad = fbm(x * 0.0065f, z * 0.0065f, 3, SEED + 9);
        h += 74 * (1 - FastMath.exp(-0.80f * (float) Math.pow(rise, 1.25))) * flank * (0.45f + 1.0f * broad);

        h += earthwork(x, z);
        h += 0.10f * zones.trace(x, z);

        float track = trackDistance(x, z);
        h -= 0.07f * (1 - smooth(0.4f, 1.5f, track)) * smooth(5, 9, d);

        float channel = 1 - smooth(INNER - 8, INNER - 1, Math.abs(z)); // the stream slips under the end hedges
        if (channel > 0) {
            float half = streamHalfWidth(z);
            float ford = fordness(z);
            float bed = lerp(-0.62f, -0.13f, ford) + bumps * 0.35f;
            float t = smooth(half * 0.45f, half + 2.7f + ford * 2, d);
            h = lerp(h, lerp(bed, h, t), channel);
        }
        return h;
    }

    /** Weathered bank, silted ditch and the ghost of a barrack block under the turf. */
    private float earthwork(float x, float z) {
        float edge = fortDistance(x, z);
        if (edge > 9) {
            return 0;
        }
        Vector2f p = toFort(x, z);
        float gate = p.y > 0 ? smooth(1.6f, 4.2f, Math.abs(p.x - 1)) : 1;
        float worn = 0.72f + 0.5f * Noise.value(x * 0.16f, z * 0.16f, SEED + 21);
        float bank = 1.15f * FastMath.exp(-sq(edge / 1.9f)) * worn * gate;
        float ditch = -0.42f * FastMath.exp(-sq((edge - 4.1f) / 1.5f)) * gate;
        float platform = 0.22f * smooth(0.5f, -2, edge);
        float room = barrack(p);
        float footing = 0.24f * FastMath.exp(-sq(room / 0.55f)) + 0.17f * FastMath.exp(-sq((p.x + 7) / 0.6f))
                * smooth(0.3f, -0.6f, room);
        return bank + ditch + platform + footing;
    }

    private static float sq(float v) {
        return v * v;
    }

    public float trackDistance(float x, float z) {
        float best = Float.MAX_VALUE;
        for (Vector2f[] track : TRACKS) {
            best = Math.min(best, polylineDistance(track, x, z));
        }
        // A gentle wander so the path looks trodden rather than drawn.
        return Math.max(0, best + (fbm(x * 0.25f, z * 0.25f, 2, SEED + 31) - 0.5f) * 1.5f);
    }

    public static float polylineDistance(Vector2f[] line, float x, float z) {
        float best = Float.MAX_VALUE;
        for (int i = 0; i + 1 < line.length; i++) {
            best = Math.min(best, segmentDistance(line[i], line[i + 1], x, z));
        }
        return best;
    }

    public static float segmentDistance(Vector2f a, Vector2f b, float x, float z) {
        float dx = b.x - a.x;
        float dz = b.y - a.y;
        float t = FastMath.clamp(((x - a.x) * dx + (z - a.y) * dz) / (dx * dx + dz * dz), 0, 1);
        return FastMath.sqrt(sq(x - a.x - dx * t) + sq(z - a.y - dz * t));
    }

    public float wallDistance(float x, float z) {
        return Math.min(polylineDistance(WALL[0], x, z), polylineDistance(WALL[1], x, z));
    }

    /** z of the southern fence line at this x: the edge of our permission to detect. */
    public float southLimit(float x) {
        return 58.2f + 1.2f * FastMath.sin(x * 0.05f);
    }

    /** Old stone at or just under the surface: wall rubble, the gate road and the barrack footings. */
    public boolean cobbled(float x, float z) {
        if (wallDistance(x, z) < 1.7f) {
            return true;
        }
        float edge = fortDistance(x, z);
        if (edge > 5) {
            return false;
        }
        Vector2f p = toFort(x, z);
        boolean road = p.y > 2 && Math.abs(p.x - 1) < 1.6f;
        return road || Math.abs(barrack(p)) < 0.8f;
    }

    /** What a boot at this height and place comes down on. */
    public Surface surface(Vector3f feet) {
        if (feet.y < WATER_LEVEL - 0.02f || streamDistance(feet.x, feet.z) < streamHalfWidth(feet.z) + 0.5f) {
            return Surface.WATER;
        }
        return cobbled(feet.x, feet.z) ? Surface.STONE : Surface.TURF;
    }

    float barrackDistance(float x, float z) {
        return barrack(toFort(x, z));
    }

    private static float barrack(Vector2f p) {
        return roundedBox(p.x + 7, p.y + 3, 9, 4.2f, 0.6f);
    }

    /** Whether it is people of today who keep the grass down here, rather than the stream. */
    boolean isTrampled(float x, float z) {
        return streamDistance(x, z) > streamHalfWidth(z) + 1.9f;
    }

    /** 0 = turf, 1 = bare earth. */
    public float bareness(float x, float z) {
        float path = 1 - smooth(0.45f, 1.7f, trackDistance(x, z));
        float d = streamDistance(x, z);
        float shore = 1 - smooth(0.0f, 1.7f, d - streamHalfWidth(z) - 0.2f);
        if (Math.abs(z) > INNER - 4) {
            shore = 0;
        }
        float worn = 1 - smooth(0.7f, 1.9f, FastMath.sqrt(sq(x - BENCH.x - 0.2f) + sq(z - BENCH.y - 0.6f))); // where people stand
        return Math.max(Math.max(path * 0.86f, shore), worn * 0.62f);
    }

    /** Typical blade height in metres; sheep keep the earthwork short, the margins run wild. */
    public float grassHeight(float x, float z) {
        return (plainHeight(x, z) + 0.26f * (1 - smooth(0.5f, 2.2f, wallDistance(x, z)))) * (1 - 0.38f * zones.trace(x, z));
    }

    /** Whether the grass here says anything about what stands or lies beneath it. */
    boolean isTelling(float x, float z) {
        return zones.trace(x, z) != 0 || wallDistance(x, z) < 2.2f;
    }

    /** The same, if there were nothing beneath it. */
    float plainHeight(float x, float z) {
        float h = 0.17f + 0.20f * smooth(0.42f, 0.72f, fbm(x * 0.075f, z * 0.075f, 3, SEED + 41));
        h *= lerp(0.62f, 1, smooth(-3, 7, fortDistance(x, z)));
        float bank = streamDistance(x, z) - streamHalfWidth(z);
        h += 0.24f * (1 - smooth(1.5f, 6, bank));
        h += 0.22f * smooth(76, 87, Math.max(Math.abs(x), Math.abs(z)));
        return h;
    }

    public Tint grassTint(float x, float z) {
        Tint t = plainTint(x, z);
        float trace = zones.trace(x, z);
        // Greener than whatever grass is around it, or it would vanish wherever the meadow is mossy.
        Tint green = new Tint(t.r() * 0.56f, t.g() * 0.75f, t.b() * 0.70f);
        return trace >= 0 ? t.mix(Tint.hex(0xB9AC6C), 0.55f * trace) : t.mix(green, -0.62f * trace);
    }

    Tint plainTint(float x, float z) {
        Tint meadow = Tint.hex(0x628642);
        Tint moss = Tint.hex(0x48703A);
        Tint straw = Tint.hex(0xA3985A);
        float n = fbm(x * 0.045f, z * 0.045f, 3, SEED + 51);
        Tint t = moss.mix(meadow, smooth(0.32f, 0.62f, n));
        float dry = smooth(0.52f, 0.80f, fbm(x * 0.09f + 40, z * 0.09f, 2, SEED + 61)) * 0.55f;
        dry = Math.max(dry, 0.55f * FastMath.exp(-sq(fortDistance(x, z) / 1.8f)));
        float lush = 1 - smooth(2, 14, streamDistance(x, z));
        return t.mix(straw, dry * (1 - lush)).mix(Tint.hex(0x467540), lush * 0.6f);
    }
}
