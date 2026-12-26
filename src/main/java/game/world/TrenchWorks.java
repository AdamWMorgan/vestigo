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
    /** What stands on the clay or was cut into it: which points of the floor each covers. */
    private final Map<String, boolean[]> beds = new LinkedHashMap<>();
    /** How far whatever stands at each point rises above the clay. */
    private final float[] stands;
    /** 1 where an old ditch was cut into the clay and filled up again, 0 in the clean yellow. */
    private final float[] silt;
    /** How far that fill has sunk, in metres: gently, so that no edge catches the light. */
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
        silt = new float[n];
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
    }

    /** Height of the top of a layer; {@link #LAYERS} is the natural clay under all of them. */
    private float top(int which, float turfHere, float levelHere) {
        return Noise.lerp(turfHere, levelHere, which / (float) LAYERS) - TURF - which * LAYER_DEPTH;
    }

    private float height(int k) {
        float left = layer < LAYERS ? soil[k] : 0;
        float under = top(Math.min(layer + 1, LAYERS), turf[k], level[k]) - (layer >= LAYERS - 1 ? sunk[k] : 0);
        float y = Noise.lerp(under, top(layer, turf[k], level[k]), left) + lumps[k] * (0.45f + 0.55f * left);
        return filled == 0 ? y : Noise.lerp(y, turf[k] - 0.02f + lumps[k] * (1 - 0.7f * filled), filled);
    }

    /** The soil of a layer at one point of the floor, or at the bottom, clay or whatever has silted up in it. */
    private Tint tint(int which, int k) {
        Tint t = tint(which, flecks[k]);
        return which < LAYERS ? t : t.mix(SILT.scale(0.85f + 0.3f * flecks[k]), silt[k]);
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
        java.util.Arrays.fill(soil, 1);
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
    }

    /** Signed distance in metres from a spot in the world to the edge of something; negative inside. */
    public interface Extent {
        float distance(float x, float z);
    }

    /**
     * Marks out something at the bottom, to come to light as the last layer goes.
     *
     * @param rise how far it stands above the clay
     * @param cut  whether it was dug into the clay instead, and has silted up
     */
    public void mark(String id, Extent extent, float rise, boolean cut) {
        boolean[] over = new boolean[turf.length];
        for (int j = 0, k = 0; j <= nz; j++) {
            for (int i = 0; i <= nx; i++, k++) {
                Vector2f p = site.toWorld(along(i), across(j));
                float d = extent.distance(p.x, p.y);
                over[k] = d <= 0;
                if (cut) {
                    sunk[k] = Math.max(sunk[k], DIP * (1 - Noise.smooth(-0.42f, 0.04f, d)));
                    silt[k] = Math.max(silt[k], 1 - Noise.smooth(-0.10f, 0.06f, d + 0.12f * (flecks[k] - 0.5f)));
                } else if (over[k]) {
                    stands[k] = Math.max(stands[k], rise);
                }
            }
        }
        beds.put(id, over);
        shape();
    }

    /**
     * Sets a model on the clay.
     *
     * @param model true to size and centred on its own middle
     * @param rise  how far it stands above the clay
     */
    public void plant(Spatial model, Vector2f at, float turn, float rise) {
        Vector2f middle = site.toWorld(at.x, at.y);
        Vector2f east = site.toWorld(at.x + 0.5f, at.y);
        Vector2f south = site.toWorld(at.x, at.y + 0.5f);
        Vector3f along = new Vector3f(east.x - middle.x, clay(at.x + 0.5f, at.y) - clay(at.x, at.y), east.y - middle.y);
        Vector3f across = new Vector3f(south.x - middle.x, clay(at.x, at.y + 0.5f) - clay(at.x, at.y), south.y - middle.y);
        Vector3f up = across.cross(along).normalizeLocal();
        Vector3f axis = Vector3f.UNIT_Y.cross(up);
        Quaternion lie = new Quaternion();
        if (axis.length() > 1e-4f) { // builders level things, but the ground has crept since
            lie.fromAngleAxis(FastMath.acos(Math.min(1, up.y)), axis);
        }
        model.updateGeometricState();
        float half = ((BoundingBox) model.getWorldBound()).getYExtent();
        model.setLocalRotation(lie.mult(Shapes.yaw(site.yaw() + turn)));
        model.setLocalTranslation(new Vector3f(middle.x, clay(at.x, at.y), middle.y).addLocal(up.mult(rise - half)));
        node.attachChild(model);
        Clip.toTrench(model, site, 0.08f);
    }

    /** The clay is one even slope, and what lies on it may well reach past the edge. */
    private float clay(float along, float across) {
        float here = level(along, across);
        return top(LAYERS, here, here);
    }

    /** Share of something marked out at the bottom that has come to light, 0 to 1. */
    public float bared(String id) {
        boolean[] over = beds.get(id);
        if (over == null || layer < LAYERS - 1) {
            return 0;
        }
        int all = 0;
        int bare = 0;
        for (int k = 0; k < over.length; k++) {
            if (over[k]) {
                all++;
                bare += layer >= LAYERS || soil[k] < THIN ? 1 : 0;
            }
        }
        return bare / (float) Math.max(1, all);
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
        int columns = Math.round((Math.abs(bx - ax) + Math.abs(bz - az)) / 0.10f);
        int rows = 18;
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
                float rough = corner ? 0 : (Noise.value(c * 0.9f, r * 0.8f, seed + 31) - 0.5f) * 0.035f * Math.min(1, down * 8);
                Vector2f here = site.toWorld(lx + inX * (0.05f * down + rough) - (corner ? Math.signum(lx) * 0.05f * down * (inX == 0 ? 1 : 0) : 0),
                        lz + inZ * (0.05f * down + rough) - (corner ? Math.signum(lz) * 0.05f * down * (inZ == 0 ? 1 : 0) : 0));
                float turfHere = ground.height(here.x, here.y);
                float y = r == 0 ? turfHere - 0.06f : r == 1 ? turfHere + 0.010f : turfHere - down;
                float even = level(lx, lz);
                float wobble = (Noise.value(c * 0.45f, 7, seed + 37) - 0.5f) * 0.05f;
                int which = 0;
                while (which < LAYERS && y + wobble < top(which + 1, turfHere, even)) {
                    which++;
                }
                Tint t0 = tint(which, Noise.value(c * 1.7f, r * 1.9f, seed + 41));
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
                Tint t = tint(LAYERS, k);
                if (layer < LAYERS) {
                    t = tint(layer + 1, k).mix(tint(layer, k), Noise.smooth(0.08f, 0.45f, soil[k]));
                }
                if (filled > 0) { // every layer goes back in at once, all mixed up
                    t = t.mix(tint(0, flecks[k]).mix(tint(2, flecks[k]), 0.5f * Noise.value(p.x * 9, p.y * 9, seed + 5)), Math.min(1, filled * 4));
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
        float y = height(nearest(0, 0));
        Vector2f at = null;
        for (int i = 0; i < 6; i++) {
            float reach = (y - ray.origin.y) / ray.direction.y;
            at = site.toLocal(ray.origin.x + ray.direction.x * reach, ray.origin.z + ray.direction.z * reach);
            y = height(nearest(at.x, at.y));
        }
        return Math.abs(at.x) < site.halfX() + 0.12f && Math.abs(at.y) < site.halfZ() + 0.12f ? at : null;
    }

    /** The surface at this spot in the trench's own coordinates. */
    public Vector3f surface(Vector2f at) {
        Vector2f p = site.toWorld(at.x, at.y);
        int k = nearest(at.x, at.y);
        float y = height(k);
        return new Vector3f(p.x, layer >= LAYERS - 1 && stands[k] > 0 ? Math.max(y, clay(at.x, at.y) + stands[k]) : y, p.y);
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
        java.util.Arrays.fill(soil, 1);
        shape();
    }

    /** Share of the current layer that is gone. */
    public float cleared() {
        int bare = 0;
        for (float s : soil) {
            bare += s < THIN ? 1 : 0;
        }
        return bare / (float) soil.length;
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
