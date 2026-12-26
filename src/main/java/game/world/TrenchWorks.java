package game.world;

import com.jme3.asset.AssetManager;
import com.jme3.bounding.BoundingBox;
import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Ray;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.VertexBuffer;
import com.jme3.util.BufferUtils;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One trench as it stands in the meadow: pegs and string at first, then a square-cut hole whose floor
 * goes down layer by layer under the trowel. The land itself is untouched; the turf above is only hidden.
 */
public final class TrenchWorks {
    public static final int LAYERS = 3;
    /** Metres of soil in each layer. */
    public static final float LAYER_DEPTH = 0.26f;
    private static final float TURF = 0.03f;
    /** How far below the turf the clay begins, in centimetres. */
    public static final int CLAY = bottom(LAYERS - 1);
    /** Each layer's soil from the top down, then the natural clay nobody ever disturbed. */
    private static final Tint[] STRATA = {Tint.hex(0x4E3A27), Tint.hex(0x75633F), Tint.hex(0x7F4F3B), Tint.hex(0xB59A66)};
    /** Metres between the points of the floor, and the fewest and most along any side: a small trench gets a finer one. */
    private static final float CELL = 1 / 15f;
    private static final int FEWEST = 36;
    private static final int MOST = 75;
    /** Soil thinner than this share of a layer counts as gone. */
    private static final float THIN = 0.25f;
    private static final Tint SILT = Tint.hex(0x54483A);
    /** How far the soft fill of a ditch dips under the trowel. */
    private static final float DIP = 0.06f;
    /** The clay always lies at least this much deeper than the turf's own dips, in metres. */
    private static final float COVER = 0.33f;
    /** A stack of turves: the dark sods, and the clay thrown in between. */
    private static final Tint SOD = Tint.hex(0x463F2C);
    private static final Tint CLAY_FILL = Tint.hex(0xA78C58);
    private static final Tint RUBBLE_CORE = Tint.hex(0x9C8F76);
    /** How far the packing inside a wall lies below its topmost stones, and how far in from its faces. */
    private static final float PACKED = 0.07f;
    private static final float FACE = 0.20f;
    /** Soil this near a tall wall comes away with the rest. */
    private static final float LEE = 0.32f;

    /** What something in the ground is to a trowel. */
    public enum Make {
        /** Soil that somebody stacked, still showing every sod. */
        BANK,
        /** Stones lying loose in the topsoil. */
        SPILL,
        /** Dug out once, and silted up since. */
        CUT,
        /** Lies on the clay. */
        LAID,
        /** Stands up through later soil, solid from its top to its foot. */
        BUILT
    }

    /**
     * Something marked out in the ground.
     *
     * @param distances from each point of the floor to its edge, negative inside
     * @param yaw       which way it runs
     * @param top       and {@code base}, centimetres below the turf
     * @param crown     its top as an even slope: height in the middle of the trench, and the rise per metre each way
     */
    private record Bed(Make make, Extent extent, float[] distances, float yaw, int top, int base, Vector3f crown) {
        float crown(float along, float across) {
            return crown.y + crown.x * along + crown.z * across;
        }
    }

    private final AssetManager assets;
    private final Heightfield ground;
    private final DigMap digs;
    private final Excavations excavations;
    private final TrenchSite site;
    private final Node node = new Node("Trench");
    private final DirtSpray spray;
    private final Material earth;
    private final int seed;

    private final int nx;
    private final int nz;
    private final float[] turf;
    private final float[] level;
    private final float[] lumps;
    private final float[] flecks;
    /** What is left of the current layer at each point, 1 to 0. */
    private final float[] soil;
    private final FloatBuffer positions;
    private final FloatBuffer normals;
    private final ByteBuffer colours;
    /** How much of the spoil has gone back in, 0 to 1. */
    private float filled;
    private Mesh floor;
    private int layer;
    private final Map<String, Bed> beds = new LinkedHashMap<>();
    /** Height of whatever stands at each point, or far below everything. */
    private final float[] stands;
    /** The same for the packing inside walls and under roads, which the floor itself has to show. */
    private final float[] packing;
    /** True where the layer now being dug had soil to begin with, and nothing older already standing. */
    private final boolean[] dug;
    /** True in the lee of a tall wall, where the trowel can hardly be seen and nobody should have to hunt for crumbs. */
    private final boolean[] lee;
    /** The loose stones in the topsoil, or null. */
    private Geometry spill;
    /** How far the fill of an old ditch has sunk, in metres: gently, so that no edge catches the light. */
    private final float[] sunk;
    /** The slope behind {@link #level}: its height in the middle, and the rise per metre each way. */
    private float middle;
    private float dropAlong;
    private float dropAcross;

    TrenchWorks(AssetManager assets, Heightfield ground, DigMap digs, Excavations excavations, TrenchSite site) {
        this.assets = assets;
        this.ground = ground;
        this.digs = digs;
        this.excavations = excavations;
        this.site = site;
        this.seed = site.name().hashCode() & 0xFFFF;
        nx = points(site.halfX());
        nz = points(site.halfZ());
        int n = (nx + 1) * (nz + 1);
        turf = new float[n];
        level = new float[n];
        lumps = new float[n];
        flecks = new float[n];
        soil = new float[n];
        stands = new float[n];
        packing = new float[n];
        java.util.Arrays.fill(stands, -Float.MAX_VALUE);
        java.util.Arrays.fill(packing, -Float.MAX_VALUE);
        dug = new boolean[n];
        lee = new boolean[n];
        sunk = new float[n];
        positions = BufferUtils.createFloatBuffer(n * 3);
        normals = BufferUtils.createFloatBuffer(n * 3);
        colours = BufferUtils.createByteBuffer(n * 4);
        this.spray = new DirtSpray(assets, node);
        this.earth = Materials.painterly(assets, "Soil");
        earth.getAdditionalRenderState().setFaceCullMode(RenderState.FaceCullMode.Off);
        survey();
        pegsAndString();
    }

    Node node() {
        return node;
    }

    public TrenchSite site() {
        return site;
    }

    // --- measuring up ------------------------------------------------------------------

    private static int points(float half) {
        return Math.clamp(Math.round(2 * half / CELL), FEWEST, MOST);
    }

    private float along(int i) {
        return (2f * i / nx - 1) * site.halfX();
    }

    private float across(int j) {
        return (2f * j / nz - 1) * site.halfZ();
    }

    /** The turf as it lies, and the even slope the layers settle towards further down. */
    private void survey() {
        float sum = 0;
        float sx = 0;
        float sz = 0;
        float xx = 0;
        float zz = 0;
        for (int j = 0, k = 0; j <= nz; j++) {
            for (int i = 0; i <= nx; i++, k++) {
                Vector2f p = site.toWorld(along(i), across(j));
                turf[k] = ground.height(p.x, p.y);
                sum += turf[k];
                sx += turf[k] * along(i);
                sz += turf[k] * across(j);
                xx += along(i) * along(i);
                zz += across(j) * across(j);
                lumps[k] = (Noise.value(p.x * 5, p.y * 5, seed) - 0.5f) * 0.030f + (Noise.value(p.x * 17, p.y * 17, seed + 1) - 0.5f) * 0.020f;
                flecks[k] = Noise.value(p.x * 21, p.y * 21, seed + 2);
            }
        }
        for (int j = 0, k = 0; j <= nz; j++) {
            for (int i = 0; i <= nx; i++, k++) {
                level[k] = sum / turf.length + sx / xx * along(i) + sz / zz * across(j);
            }
        }
        middle = sum / turf.length;
        dropAlong = sx / xx;
        dropAcross = sz / zz;
        float above = 0; // where the turf dips far below that slope, the whole slope goes down with it
        for (int k = 0; k < turf.length; k++) {
            above = Math.max(above, level[k] - turf[k] - (LAYERS * LAYER_DEPTH - COVER));
        }
        middle -= above;
        for (int k = 0; k < turf.length; k++) {
            level[k] -= above;
        }
    }

    /** How deep the soil of a layer goes, in centimetres below the turf. */
    public static int bottom(int which) {
        return Math.round(100 * (TURF + (which + 1) * LAYER_DEPTH));
    }

    /** The height of whatever lies this many centimetres down, by the same rule as {@link #top}. */
    private static float height(float cm, float turfHere, float levelHere) {
        return Noise.lerp(turfHere, levelHere, (cm / 100 - TURF) / (LAYERS * LAYER_DEPTH)) - cm / 100;
    }

    /** And back again: how many centimetres down this height is. */
    private static float depth(float y, float turfHere, float levelHere) {
        float bend = (levelHere - turfHere) / (LAYERS * LAYER_DEPTH);
        return 100 * (turfHere - y - bend * TURF) / (1 - bend);
    }

    /** Height of the top of a layer; {@link #LAYERS} is the natural clay under all of them. */
    private float top(int which, float turfHere, float levelHere) {
        return Noise.lerp(turfHere, levelHere, which / (float) LAYERS) - TURF - which * LAYER_DEPTH;
    }

    private float height(int k) {
        float left = layer < LAYERS ? soil[k] : 0;
        float under = top(Math.min(layer + 1, LAYERS), turf[k], level[k]) - (layer >= LAYERS - 1 ? sunk[k] : 0);
        float y = Math.max(packing[k], Noise.lerp(under, top(layer, turf[k], level[k]), left)) + lumps[k] * (0.45f + 0.55f * left);
        return filled == 0 ? y : Noise.lerp(y, turf[k] - 0.02f + lumps[k] * (1 - 0.7f * filled), filled);
    }

    /**
     * Whatever people left in the soil here, as a stain in it.
     *
     * @param k    a point of the floor, or -1 to measure afresh for a spot on the sides
     * @param cm   how deep the cut is here
     * @param bare 0 under loose soil, 1 where a trowel has cleaned it up
     */
    private Tint stain(Tint t, int k, float x, float z, float cm, float fleck, float bare) {
        for (Bed bed : beds.values()) {
            float d = k < 0 ? bed.extent.distance(x, z) : bed.distances[k];
            float shows = Noise.smooth(bed.top - 2, bed.top + 2, cm);
            if (d > 0.3f || shows == 0 || bed.make == Make.LAID) {
                continue;
            }
            float ragged = d + 0.12f * (fleck - 0.5f);
            switch (bed.make) {
                case BANK -> t = t.mix(turves(bed, x, z, cm, fleck, k < 0), (1 - Noise.smooth(-0.10f, 0.06f, ragged)) * shows * bare * (cm < CLAY - 1 ? 0.9f : 0.75f));
                case CUT -> { // its sides slope: wider at the top
                    float in = ragged - 0.0025f * Math.max(0, CLAY - cm);
                    t = t.mix(SILT.scale(0.85f + 0.3f * fleck), (1 - Noise.smooth(-0.10f, 0.06f, in)) * shows * bare);
                }
                case SPILL -> t = d < 0 && cm < bed.base && fleck > 0.76f ? t.mix(RUBBLE_CORE, 0.6f * shows * bare) : t;
                default -> t = d < 0 ? t.mix(RUBBLE_CORE.scale(0.72f + 0.45f * fleck), 0.9f * shows) : t;
            }
        }
        return t;
    }

    /** One sod or another, laid like bricks: each course shifted against the one below it. @param upright seen from the side */
    private Tint turves(Bed bed, float x, float z, float cm, float fleck, boolean upright) {
        float along = x * FastMath.cos(bed.yaw) - z * FastMath.sin(bed.yaw);
        float across = x * FastMath.sin(bed.yaw) + z * FastMath.cos(bed.yaw);
        int course = (int) Math.floor(cm / 10);
        float row = across / 0.32f + course * 0.37f;
        float sod = along / 0.48f + 0.5f * (float) Math.floor(row) + course * 0.61f;
        float seam = Math.min(edge(row) * 0.32f, edge(sod) * 0.48f);
        Tint body = SOD.mix(CLAY_FILL, 0.55f * Noise.hash((int) Math.floor(row), (int) Math.floor(sod), course + 11));
        float between = Math.max(1 - Noise.smooth(0.01f, 0.06f, seam), upright ? Noise.smooth(0.62f, 0.86f, cm / 10 - course) : 0); // clay in every joint
        return body.mix(CLAY_FILL, 0.85f * between).scale(0.88f + 0.24f * fleck);
    }

    /** How far into its cell a coordinate lies, 0 at either edge. */
    private static float edge(float t) {
        float f = t - (float) Math.floor(t);
        return Math.min(f, 1 - f);
    }

    private static Tint tint(int which, float fleck) {
        Tint t = STRATA[which].scale(0.90f + 0.20f * fleck);
        if (which == 2) { // charcoal and crumbs of mortar
            return fleck > 0.80f ? t.mix(Tint.hex(0xD6C8AA), 0.38f) : fleck < 0.20f ? t.mix(Tint.hex(0x33261F), 0.5f) : t;
        }
        return t;
    }

    // --- pegs, string and cutting ------------------------------------------------------

    private Vector3f onTurf(float along, float across, float lift) {
        Vector2f p = site.toWorld(along, across);
        return new Vector3f(p.x, ground.height(p.x, p.y) + lift, p.y);
    }

    private void pegsAndString() {
        MeshBuilder wood = new MeshBuilder();
        MeshBuilder twine = new MeshBuilder();
        float x = site.halfX() + 0.14f;
        float z = site.halfZ() + 0.14f;
        float[][] corners = {{-x, -z}, {x, -z}, {x, z}, {-x, z}};
        Tint ash = Tint.hex(0xC0A274);
        Tint cream = Tint.hex(0xF3E7C8);
        Tint rust = Tint.hex(0xB5532F);
        for (int i = 0; i < 4; i++) {
            float[] a = corners[i];
            float[] b = corners[(i + 1) % 4];
            float lean = (Noise.hash(i, 3, seed) - 0.5f) * 0.10f;
            Vector3f top = onTurf(a[0] + lean, a[1] - lean, 0.62f);
            Shapes.tube(wood, List.of(onTurf(a[0], a[1], -0.15f), top.add(0, -0.03f, 0), top), new float[] {0.017f, 0.021f, 0.016f}, 7, 1,
                    ash.scale(0.75f), ash);
            List<Vector3f> string = new ArrayList<>();
            float[] radii = new float[13];
            for (int s = 0; s <= 12; s++) {
                float t = s / 12f;
                Vector3f from = onTurf(a[0], a[1], 0.50f);
                Vector3f to = onTurf(b[0], b[1], 0.50f);
                string.add(from.interpolateLocal(to, t).addLocal(0, -0.10f * t * (1 - t), 0));
                radii[s] = 0.0045f;
            }
            Shapes.tube(twine, string, radii, 5, 1, cream, cream);
            // A rag on each peg, to find the place again across a field of tall grass.
            Vector3f knot = top.add(0, -0.03f, 0);
            Vector3f side = onTurf(b[0], b[1], 0.55f).subtractLocal(knot).normalizeLocal();
            Vector3f flat = side.cross(Vector3f.UNIT_Y).normalizeLocal();
            int p = twine.vertex(knot, flat, rust, 1, 0, 0);
            int q = twine.vertex(knot.add(0, -0.12f, 0), flat, rust.scale(0.85f), 1, 0, 0);
            int r = twine.vertex(knot.add(side.mult(0.21f)).addLocal(0, -0.09f, 0), flat, rust.scale(1.1f), 1, 0, 0);
            twine.tri(p, q, r);
        }
        Material plain = Materials.painterly(assets);
        plain.getAdditionalRenderState().setFaceCullMode(RenderState.FaceCullMode.Off);
        attach("Pegs", wood.build(), plain, RenderQueue.ShadowMode.CastAndReceive);
        attach("String", twine.build(), plain, RenderQueue.ShadowMode.Receive); // too thin for the shadow map to draw cleanly
    }

    private void attach(String name, Mesh mesh, Material material, RenderQueue.ShadowMode shadows) {
        Geometry g = new Geometry(name, mesh);
        g.setMaterial(material);
        g.setShadowMode(shadows);
        node.attachChild(g);
    }

    public boolean isOpen() {
        return floor != null;
    }

    /** Lifts the turf. @param layers how many layers have already been dug away */
    public void open(int layers) {
        layer = layers;
        lay();
        excavations.clearFor(site);
        digs.open(site);
        attach("Sections", sections(), earth, RenderQueue.ShadowMode.Off);
        attach("Shade", shade(), earth, RenderQueue.ShadowMode.Cast);
        floor = new Mesh();
        floor.setBuffer(VertexBuffer.Type.Position, 3, positions);
        floor.setBuffer(VertexBuffer.Type.Normal, 3, normals);
        floor.setBuffer(VertexBuffer.Type.Color, 4, colours);
        floor.getBuffer(VertexBuffer.Type.Color).setNormalized(true);
        int[] faces = new int[nx * nz * 6];
        for (int j = 0, n = 0; j < nz; j++) {
            for (int i = 0; i < nx; i++) {
                int k = j * (nx + 1) + i;
                for (int corner : new int[] {k, k + nx + 1, k + nx + 2, k, k + nx + 2, k + 1}) {
                    faces[n++] = corner;
                }
            }
        }
        floor.setBuffer(VertexBuffer.Type.Index, 3, BufferUtils.createIntBuffer(faces));
        floor.setDynamic();
        shape();
        floor.updateCounts();
        floor.updateBound();
        attach("Floor", floor, earth, RenderQueue.ShadowMode.Receive);
        if (spill != null && layer == 0) {
            node.attachChild(spill);
        }
    }

    /** Untouched soil over the whole of the layer, except where something already stands taller. */
    private void lay() {
        for (int k = 0; k < soil.length; k++) {
            dug[k] = layer < LAYERS && stands[k] < top(layer, turf[k], level[k]) - 0.01f;
            soil[k] = dug[k] ? 1 : 0;
            lee[k] = false;
        }
        for (Bed bed : beds.values()) {
            for (int j = 0, k = 0; bed.make == Make.BUILT && j <= nz; j++) {
                for (int i = 0; i <= nx; i++, k++) {
                    lee[k] |= bed.distances[k] < LEE && bed.crown(along(i), across(j)) > top(layer + 1, turf[k], level[k]) + 0.2f;
                }
            }
        }
    }

    /** Signed distance in metres from a spot in the world to the edge of something; negative inside. */
    public interface Extent {
        float distance(float x, float z);
    }

    /**
     * Marks out something in the ground, to come to light as soon as the trowel reaches its top. All of it has
     * to be marked before the turf is lifted.
     *
     * @param top  centimetres from the turf down to it
     * @param base and to its foot
     * @param yaw  which way it runs here
     */
    public void mark(String id, Make make, Extent extent, float yaw, int top, int base) {
        float[] distances = new float[turf.length];
        for (int j = 0, k = 0; j <= nz; j++) {
            for (int i = 0; i <= nx; i++, k++) {
                Vector2f p = site.toWorld(along(i), across(j));
                distances[k] = extent.distance(p.x, p.y);
                if (make == Make.CUT) {
                    sunk[k] = Math.max(sunk[k], DIP * (1 - Noise.smooth(-0.42f, 0.04f, distances[k])));
                }
            }
        }
        Bed bed = new Bed(make, extent, distances, yaw, top, base, crown(make, distances, top));
        beds.put(id, bed);
        if (make == Make.SPILL) {
            scatter(bed);
        }
        if (make != Make.LAID && make != Make.BUILT) {
            return;
        }
        for (int j = 0, k = 0; j <= nz; j++) {
            for (int i = 0; i <= nx; i++, k++) {
                if (distances[k] <= 0) {
                    float y = bed.crown(along(i), across(j));
                    stands[k] = Math.max(stands[k], y);
                    if (make == Make.BUILT && distances[k] < -FACE) {
                        packing[k] = Math.max(packing[k], y - PACKED);
                    }
                }
            }
        }
    }

    /** Builders level things: one even slope for the top of a wall, as near as can be to its depth and never through the turf. */
    private Vector3f crown(Make make, float[] distances, int top) {
        if (make != Make.BUILT) {
            return new Vector3f(dropAlong, middle - top / 100f, dropAcross);
        }
        float n = 0;
        float sum = 0;
        float sx = 0;
        float sz = 0;
        for (int j = 0, k = 0; j <= nz; j++) {
            for (int i = 0; i <= nx; i++, k++) {
                if (distances[k] <= 0) {
                    n++;
                    sum += height(top, turf[k], level[k]);
                    sx += along(i);
                    sz += across(j);
                }
            }
        }
        if (n == 0) {
            return new Vector3f(dropAlong, middle - top / 100f, dropAcross);
        }
        float x0 = sx / n;
        float z0 = sz / n;
        float xx = 0.05f * n;
        float zz = 0.05f * n;
        float xz = 0;
        float xy = 0;
        float zy = 0;
        for (int j = 0, k = 0; j <= nz; j++) {
            for (int i = 0; i <= nx; i++, k++) {
                if (distances[k] <= 0) {
                    float x = along(i) - x0;
                    float z = across(j) - z0;
                    float y = height(top, turf[k], level[k]) - sum / n - dropAlong * x - dropAcross * z;
                    xx += x * x;
                    zz += z * z;
                    xz += x * z;
                    xy += x * y;
                    zy += z * y;
                }
            }
        }
        float det = xx * zz - xz * xz;
        float a = dropAlong + (xy * zz - zy * xz) / det;
        float b = dropAcross + (zy * xx - xy * xz) / det;
        float y = sum / n - a * x0 - b * z0;
        float over = 0;
        for (int j = 0, k = 0; j <= nz; j++) {
            for (int i = 0; i <= nx; i++, k++) {
                if (distances[k] <= 0) {
                    over = Math.max(over, y + a * along(i) + b * across(j) - (turf[k] - 0.05f));
                }
            }
        }
        return new Vector3f(a, y - over, b);
    }

    /** Stones off a standing wall, sitting at the bottom of the topsoil. */
    private void scatter(Bed bed) {
        MeshBuilder mb = new MeshBuilder();
        Vector2f origin = site.toWorld(0, 0);
        float apart = 0.3f;
        int cells = (int) Math.ceil((site.halfX() + site.halfZ()) / apart);
        for (int i = -cells; i <= cells; i++) {
            for (int j = -cells; j <= cells; j++) {
                int gx = Math.round(origin.x / apart) + i; // on a grid in the world, so the next trench finds its own
                int gz = Math.round(origin.y / apart) + j;
                float x = (gx + 0.7f * (Noise.hash(gx, gz, 881) - 0.5f)) * apart;
                float z = (gz + 0.7f * (Noise.hash(gx, gz, 882) - 0.5f)) * apart;
                float size = 0.05f + 0.08f * Noise.hash(gx, gz, 883);
                Vector2f p = site.toLocal(x, z);
                if (Noise.hash(gx, gz, 884) < 0.4f || bed.extent.distance(x, z) > 0
                        || Math.abs(p.x) > site.halfX() || Math.abs(p.y) > site.halfZ()) {
                    continue;
                }
                p.x = Math.clamp(p.x, 0.6f * size - site.halfX(), site.halfX() - 0.6f * size); // not half inside the side
                p.y = Math.clamp(p.y, 0.6f * size - site.halfZ(), site.halfZ() - 0.6f * size);
                Vector2f clear = site.toWorld(p.x, p.y);
                x = clear.x;
                z = clear.y;
                float even = level(p.x, p.y);
                float y = height(bottom(0), ground.height(x, z), even) + size * 0.45f;
                Shapes.rock(mb, new Vector3f(x, y, z), new Vector3f(size, size * 0.62f, size * 0.8f), Shapes.yaw(6.3f * Noise.hash(gx, gz, 885)), 0.35f,
                        0.05f, 4, (gx * 31 + gz) & 1023, Tint.hex(0xA9A08C).scale(0.72f + 0.3f * Noise.hash(gx, gz, 886)));
            }
        }
        spill = new Geometry("Spill", mb.build());
        spill.setMaterial(Materials.painterly(assets));
        spill.setShadowMode(RenderQueue.ShadowMode.CastAndReceive);
    }

    /** How many courses of a model this high it takes to build something up to its top. */
    public int courses(String id, float rise) {
        Bed bed = beds.get(id);
        return bed.make != Make.BUILT ? 1 : Math.max(1, (int) Math.ceil((bed.crown(0, 0) - clay(0, 0)) / rise - 0.2f));
    }

    /**
     * Sets a model in its place in something marked out before.
     *
     * @param model true to size and centred on its own middle
     * @param below how far its top lies below the top of the whole, in metres
     */
    public void plant(String id, Spatial model, Vector2f at, float turn, float below) {
        Bed bed = beds.get(id);
        Vector2f middle = site.toWorld(at.x, at.y);
        Vector2f east = site.toWorld(at.x + 0.5f, at.y);
        Vector2f south = site.toWorld(at.x, at.y + 0.5f);
        Vector3f along = new Vector3f(east.x - middle.x, 0.5f * bed.crown.x, east.y - middle.y);
        Vector3f across = new Vector3f(south.x - middle.x, 0.5f * bed.crown.z, south.y - middle.y);
        Vector3f up = across.cross(along).normalizeLocal();
        Vector3f axis = Vector3f.UNIT_Y.cross(up);
        Quaternion lie = new Quaternion();
        if (axis.length() > 1e-4f) { // builders level things, but the ground has crept since
            lie.fromAngleAxis(FastMath.acos(Math.min(1, up.y)), axis);
        }
        model.updateGeometricState();
        float half = ((BoundingBox) model.getWorldBound()).getYExtent();
        model.setLocalRotation(lie.mult(Shapes.yaw(site.yaw() + turn)));
        model.setLocalTranslation(new Vector3f(middle.x, bed.crown(at.x, at.y), middle.y).addLocal(up.mult(-below - half)));
        node.attachChild(model);
        Clip.toTrench(model, site, 0.08f);
    }

    /** The clay is one even slope, and what lies on it may well reach past the edge. */
    private float clay(float along, float across) {
        float here = level(along, across);
        return top(LAYERS, here, here);
    }

    /** Share of the top of something marked out that has come to light, 0 to 1. */
    public float bared(String id) {
        Bed bed = beds.get(id);
        if (bed == null || layer < LAYERS && bed.top >= bottom(layer)) {
            return 0;
        }
        int all = 0;
        int bare = 0;
        for (int k = 0; k < soil.length; k++) {
            if (bed.distances[k] <= 0) {
                all++;
                bare += layer >= LAYERS || !dug[k] || soil[k] < THIN || cut(k) > bed.top + 1 ? 1 : 0;
            }
        }
        return bare / (float) Math.max(1, all);
    }

    /** How deep the trowel has gone at one point of the floor, in centimetres. */
    private float cut(int k) {
        return layer >= LAYERS ? CLAY : bottom(layer) - 100 * LAYER_DEPTH * soil[k];
    }

    /** Colour of one layer's soil, or of the clay below them all. */
    public static Tint soil(int which) {
        return STRATA[which];
    }

    /** The four cut sides, each layer showing as a band of its own colour. */
    private Mesh sections() {
        MeshBuilder mb = new MeshBuilder();
        float x = site.halfX();
        float z = site.halfZ();
        side(mb, -x, -z, x, -z, 0, 1);
        side(mb, x, -z, x, z, -1, 0);
        side(mb, x, z, -x, z, 0, -1);
        side(mb, -x, z, -x, -z, 1, 0);
        return mb.build();
    }

    /** Stands out of sight behind the cut sides and casts their shadow: casting it themselves, they would speckle. */
    private Mesh shade() {
        MeshBuilder mb = new MeshBuilder();
        float x = site.halfX() + 0.09f;
        float z = site.halfZ() + 0.09f;
        float[][] corners = {{-x, -z}, {x, -z}, {x, z}, {-x, z}};
        for (int i = 0; i < 4; i++) {
            float[] a = corners[i];
            float[] b = corners[(i + 1) % 4];
            int above = -1;
            int below = -1;
            for (int s = 0; s <= 8; s++) {
                Vector3f p = onTurf(Noise.lerp(a[0], b[0], s / 8f), Noise.lerp(a[1], b[1], s / 8f), -0.08f);
                int over = mb.vertex(p, Vector3f.UNIT_Y, STRATA[0], 1, 0, 0);
                int under = mb.vertex(p.add(0, -LAYERS * LAYER_DEPTH, 0), Vector3f.UNIT_Y, STRATA[0], 1, 0, 0);
                if (s > 0) {
                    mb.quad(above, below, under, over);
                }
                above = over;
                below = under;
            }
        }
        return mb.build();
    }

    /** @param inX direction into the trench, along
     *  @param inZ direction into the trench, across */
    private void side(MeshBuilder mb, float ax, float az, float bx, float bz, float inX, float inZ) {
        int columns = Math.round((Math.abs(bx - ax) + Math.abs(bz - az)) / 0.06f);
        int rows = 36;
        int[][] v = new int[columns + 1][rows + 1];
        Vector3f inward = new Vector3f(site.toWorld(inX, inZ).x - site.x(), 0, site.toWorld(inX, inZ).y - site.z());
        for (int c = 0; c <= columns; c++) {
            float t = c / (float) columns;
            // Where the turf stands above the even slope of the clay, the cut has further to go.
            float ex = Noise.lerp(ax, bx, t);
            float ez = Noise.lerp(az, bz, t);
            Vector2f edge = site.toWorld(ex, ez);
            float brink = ground.height(edge.x, edge.y);
            float depth = Math.max(LAYERS * LAYER_DEPTH, brink - top(LAYERS, brink, level(ex, ez))) + 0.08f;
            // The lip tucks under the turf outside, and corners stretch to meet the next side.
            for (int r = 0; r <= rows; r++) {
                float out = r == 0 ? 0.18f : r == 1 ? 0.06f : 0;
                float down = r < 2 ? 0 : depth * (r - 2) / (rows - 2);
                float stretch = 1 + (c == 0 || c == columns ? 1 : 0) * out;
                float lx = Noise.lerp(ax, bx, t) * (inX == 0 ? stretch : 1) - inX * out;
                float lz = Noise.lerp(az, bz, t) * (inZ == 0 ? stretch : 1) - inZ * out;
                boolean corner = c == 0 || c == columns;
                float rough = corner ? 0 : (Noise.value(c * 0.55f, r * 0.45f, seed + 31) - 0.5f) * 0.035f * Math.min(1, down * 8);
                Vector2f here = site.toWorld(lx + inX * (0.05f * down + rough) - (corner ? Math.signum(lx) * 0.05f * down * (inX == 0 ? 1 : 0) : 0),
                        lz + inZ * (0.05f * down + rough) - (corner ? Math.signum(lz) * 0.05f * down * (inZ == 0 ? 1 : 0) : 0));
                float turfHere = ground.height(here.x, here.y);
                float y = r == 0 ? turfHere - 0.06f : r == 1 ? turfHere + 0.010f : turfHere - down;
                float even = level(lx, lz);
                float wobble = (Noise.value(c * 0.27f, 7, seed + 37) - 0.5f) * 0.05f;
                int which = 0;
                while (which < LAYERS && y + wobble < top(which + 1, turfHere, even)) {
                    which++;
                }
                float fleck = Noise.value(c * 1.1f, r * 1.0f, seed + 41);
                Tint t0 = tint(which, fleck);
                if (r > 1) {
                    t0 = stain(t0, -1, here.x, here.y, depth(y + wobble * 0.5f, turfHere, even), fleck, 1);
                }
                Tint shade = down < 0.05f ? Tint.hex(0x3D2B18).mix(t0, 0.35f) : t0.scale(1 - 0.18f * down / depth);
                Vector3f n = r < 2 ? new Vector3f(0, 1, 0)
                        : inward.add(rough * 6, 0.12f, rough * 4).normalizeLocal();
                v[c][r] = mb.vertex(new Vector3f(here.x, y, here.y), n, shade, 1, 0, 0);
            }
        }
        for (int c = 0; c < columns; c++) {
            for (int r = 0; r < rows; r++) {
                mb.quad(v[c][r], v[c][r + 1], v[c + 1][r + 1], v[c + 1][r]);
            }
        }
    }

    private float level(float along, float across) {
        return middle + dropAlong * along + dropAcross * across;
    }

    private int nearest(float along, float across) {
        int i = Math.round((along / site.halfX() + 1) / 2 * nx);
        int j = Math.round((across / site.halfZ() + 1) / 2 * nz);
        return Math.max(0, Math.min(j, nz)) * (nx + 1) + Math.max(0, Math.min(i, nx));
    }

    /** Rewrites the floor from what soil is left. */
    private void shape() {
        for (int j = 0, k = 0; j <= nz; j++) {
            for (int i = 0; i <= nx; i++, k++) {
                Vector2f p = site.toWorld(along(i), across(j));
                positions.put(k * 3, p.x).put(k * 3 + 1, height(k)).put(k * 3 + 2, p.y);
                Tint t = tint(LAYERS, flecks[k]);
                if (layer < LAYERS) {
                    t = tint(layer + 1, flecks[k]).mix(tint(layer, flecks[k]), Noise.smooth(0.08f, 0.45f, soil[k]));
                }
                t = stain(t, k, p.x, p.y, cut(k), flecks[k], 1 - 0.35f * soil[k]);
                if (filled > 0) { // every layer goes back in at once, all mixed up
                    Tint spoil = tint(0, flecks[k]).mix(tint(2, flecks[k]), 0.5f * Noise.value(p.x * 9, p.y * 9, seed + 5));
                    t = t.mix(spoil, Math.min(1, filled * 4));
                }
                colours.put(k * 4, tone(t.r())).put(k * 4 + 1, tone(t.g())).put(k * 4 + 2, tone(t.b())).put(k * 4 + 3, (byte) 255);
            }
        }
        float c = FastMath.cos(site.yaw());
        float s = FastMath.sin(site.yaw());
        float dx = 2 * site.halfX() / nx;
        float dz = 2 * site.halfZ() / nz;
        for (int j = 0, k = 0; j <= nz; j++) {
            for (int i = 0; i <= nx; i++, k++) {
                float slopeX = (y(Math.min(i + 1, nx), j) - y(Math.max(i - 1, 0), j)) / (2 * dx);
                float slopeZ = (y(i, Math.min(j + 1, nz)) - y(i, Math.max(j - 1, 0))) / (2 * dz);
                float length = FastMath.sqrt(1 + slopeX * slopeX + slopeZ * slopeZ);
                normals.put(k * 3, (-slopeX * c - slopeZ * s) / length).put(k * 3 + 1, 1 / length)
                        .put(k * 3 + 2, (slopeX * s - slopeZ * c) / length);
            }
        }
        floor.getBuffer(VertexBuffer.Type.Position).updateData(positions);
        floor.getBuffer(VertexBuffer.Type.Normal).updateData(normals);
        floor.getBuffer(VertexBuffer.Type.Color).updateData(colours);
    }

    private float y(int i, int j) {
        return positions.get((j * (nx + 1) + i) * 3 + 1);
    }

    private static byte tone(float f) {
        return (byte) Math.round(Math.max(0, Math.min(1, f)) * 255);
    }

    // --- under the trowel --------------------------------------------------------------

    /** The layer now being dug, or {@link #LAYERS} at the bottom. */
    public int layer() {
        return layer;
    }

    /** Where this ray meets the floor, in the trench's own coordinates, or null if it misses. */
    public Vector2f touch(Ray ray) {
        if (ray.direction.y > -0.05f) {
            return null;
        }
        boolean inside = false;
        for (float reach = 0; reach < 9; reach += 0.02f) { // whatever stands in the way is met first
            Vector2f at = site.toLocal(ray.origin.x + ray.direction.x * reach, ray.origin.z + ray.direction.z * reach);
            if (Math.abs(at.x) >= site.halfX() + 0.12f || Math.abs(at.y) >= site.halfZ() + 0.12f) {
                if (inside) {
                    return null;
                }
                continue;
            }
            int k = nearest(at.x, at.y);
            float under = Math.max(height(k), stands[k]) - ray.origin.y - ray.direction.y * reach;
            if (under > 0) {
                return inside || under < 0.1f ? at : null; // through the turf at the near edge
            }
            inside = true;
        }
        return null;
    }

    /** The surface at this spot in the trench's own coordinates. */
    public Vector3f surface(Vector2f at) {
        Vector2f p = site.toWorld(at.x, at.y);
        int k = nearest(at.x, at.y);
        return new Vector3f(p.x, Math.max(height(k), stands[k]), p.y);
    }

    /** Scrapes soil away around a spot. @return how much came loose, roughly 0 to 1 */
    public float scrape(Vector2f at, float radius, float strength) {
        float freed = 0;
        for (int j = 0, k = 0; j <= nz; j++) {
            for (int i = 0; i <= nx; i++, k++) {
                float d = FastMath.sqrt(FastMath.sqr(along(i) - at.x) + FastMath.sqr(across(j) - at.y)) / radius;
                if (d < 1 && soil[k] > 0) {
                    float bite = Math.min(soil[k], strength * (1 - d * d) * (0.75f + 0.5f * flecks[k]));
                    soil[k] -= bite;
                    freed += bite;
                }
            }
        }
        return freed * site.area() / (nx * nz) / (CELL * CELL) / 40;
    }

    /** Throws the spoil back in. @param progress 0 as it was dug, 1 level with the turf */
    public void fill(float progress) {
        filled = progress;
        shape();
    }

    /** A spot on the turf over the trench, along its middle. @param t -1 at one end, 1 at the other */
    public Vector3f above(float t) {
        return onTurf(t * site.halfX(), 0, 0);
    }

    /** Lets the last crumbs go, everywhere at once. @return true when the layer is bare */
    public boolean settle(float amount) {
        boolean bare = true;
        for (int k = 0; k < soil.length; k++) {
            soil[k] = Math.max(0, soil[k] - amount);
            bare &= soil[k] == 0;
        }
        shape();
        return bare;
    }

    /** Shows what has been scraped since the last call. */
    public void show() {
        shape();
    }

    public void nextLayer() {
        layer = Math.min(layer + 1, LAYERS);
        lay();
        if (spill != null) {
            spill.removeFromParent(); // out with the topsoil they lay in
        }
        shape();
    }

    /** Share of the current layer that is gone. What already stands above it is no work at all. */
    public float cleared() {
        int all = 0;
        int bare = 0;
        int open = 0;
        int plain = 0;
        for (int k = 0; k < soil.length; k++) {
            if (dug[k]) {
                int gone = soil[k] < THIN ? 1 : 0;
                all++;
                bare += gone;
                open += lee[k] ? 0 : 1;
                plain += lee[k] ? 0 : gone;
            }
        }
        // Unless the lee of a wall is most of what there is.
        return all == 0 ? 1 : open > 0.25f * all ? plain / (float) open : Math.min(1, 1.6f * bare / all);
    }

    /** What still covers this spot, 1 to 0. */
    public float covering(Vector2f at) {
        return soil[nearest(at.x, at.y)];
    }

    public void crumbs(Vector2f at, int count) {
        spray.scrape(surface(at).addLocal(0, 0.03f, 0), count);
    }

    /** Turf and topsoil thrown up along the whole length. */
    public void burst() {
        for (int i = -1; i <= 1; i++) {
            spray.dig(surface(new Vector2f(i * 0.65f * site.halfX(), 0)).addLocal(0, 0.05f, 0), true);
        }
    }

    /** Where to lean over it from: the long side nearest to {@code from}. */
    public Vector3f viewpoint(Vector3f from) {
        float side = site.toLocal(from.x, from.z).y < 0 ? -1 : 1;
        float size = Math.max(site.halfX() / 2, site.halfZ() / 1.5f); // further back for a big one, on hands and knees for a small one
        float back = 0.55f + 0.7f * Math.max(0, site.halfZ() - 1.5f); // or the near edge would drop out of sight
        return onTurf(0, side * (site.halfZ() + back), 2.35f * Math.max(0.4f + 0.6f * size, size));
    }

    public Vector3f centre() {
        return new Vector3f(site.x(), top(1, level(0, 0), level(0, 0)), site.z());
    }

    /** A pointing trowel: tip at the origin, handle along +z, blade flat. */
    public static Node trowel(AssetManager assets) {
        Node trowel = new Node("Trowel");
        Tint none = Tint.hex(0xFFFFFF);
        MeshBuilder steel = new MeshBuilder();
        float thin = 0.0016f;
        for (int side = -1; side <= 1; side += 2) {
            Vector3f up = new Vector3f(0, side, 0);
            int tip = steel.vertex(new Vector3f(0, side * thin, 0), up, none, 1, 0, 0);
            int left = steel.vertex(new Vector3f(-0.042f, side * thin, 0.085f), up, none, 1, 0, 0);
            int right = steel.vertex(new Vector3f(0.042f, side * thin, 0.085f), up, none, 1, 0, 0);
            int heel = steel.vertex(new Vector3f(0, side * thin, 0.125f), up, none, 1, 0, 0);
            steel.quad(tip, left, heel, right);
        }
        Shapes.tube(steel, List.of(new Vector3f(0, 0, 0.118f), new Vector3f(0, 0.022f, 0.145f), new Vector3f(0, 0.036f, 0.175f)),
                new float[] {0.006f, 0.0055f, 0.005f}, 8, 1, none, none);
        Material metal = Materials.pbr(assets, Tint.linear(0xB9BBB8), 0.6f, 0.38f);
        metal.getAdditionalRenderState().setFaceCullMode(RenderState.FaceCullMode.Off);
        Geometry blade = new Geometry("Blade", steel.build());
        blade.setMaterial(metal);
        MeshBuilder wood = new MeshBuilder();
        Tint beech = Tint.hex(0xB98A55);
        Shapes.tube(wood, List.of(new Vector3f(0, 0.036f, 0.172f), new Vector3f(0, 0.038f, 0.20f), new Vector3f(0, 0.040f, 0.25f),
                new Vector3f(0, 0.041f, 0.285f), new Vector3f(0, 0.041f, 0.292f)), new float[] {0.010f, 0.014f, 0.0155f, 0.014f, 0.006f}, 12, 1,
                beech.scale(0.8f), beech);
        Geometry handle = new Geometry("Handle", wood.build());
        handle.setMaterial(Materials.painterly(assets));
        trowel.attachChild(blade);
        trowel.attachChild(handle);
        trowel.setShadowMode(RenderQueue.ShadowMode.CastAndReceive);
        trowel.setLocalScale(1.7f); // seen from standing height, a true one all but disappears
        return trowel;
    }
}
