package game.world;

import com.jme3.asset.AssetManager;
import com.jme3.light.PointLight;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.math.Vector4f;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The restoration bench beside the path: weathered planks, a canvas mat, and a lantern on a
 * crook. Local axes: the player stands on the +z side facing -z; y = 0 is the turf.
 */
public final class Workbench {
    private static final float TOP = 0.84f;
    private static final float HALF_X = 0.86f;
    private static final float HALF_Z = 0.41f;
    private static final float MAT_Y = TOP + 0.008f;
    private static final Vector3f LANTERN = new Vector3f(0.30f, 1.60f, -0.20f);
    private static final float LAMP_REACH = 3.4f;
    private static final ColorRGBA AMBER = new ColorRGBA(1.0f, 0.56f, 0.20f, 1);
    private static final Tint NONE = Tint.hex(0xFFFFFF);
    private static final Tint OAK = Tint.hex(0x9C8464);
    private static final Tint OLD_OAK = Tint.hex(0x7E694F);
    private static final Tint CANVAS = Tint.hex(0x867F6C);
    private static final Tint TARP = Tint.hex(0x8D8A62);

    private final Node node = new Node("Workbench");
    private final Node brush = new Node("Brush");
    private final PointLight lantern = new PointLight();
    private final List<Material> lampLit = new ArrayList<>();
    private final AssetManager assets;
    private final Heightfield ground;
    private final Random rnd = new Random(1926);
    private final Material glass;
    private final Material timber;
    private final Material upright;
    private final Material cloth;
    private final Material iron;
    /** Whatever wears out and gets mended, made afresh each season. */
    private final Node worn = new Node("Worn");
    private float clock;
    private float glow = 1;
    private float presence = 1;
    /** A hearth of long ago that has the ground's lamplight while the bench is not there yet. */
    private Vector3f hearth;
    private ColorRGBA hearthGlow = ColorRGBA.Black;

    Workbench(AssetManager assets, Heightfield ground, Obstacles obstacles, Material... groundCover) {
        this.assets = assets;
        this.ground = ground;
        lampLit.addAll(List.of(groundCover));
        float level = ground.height(Valley.BENCH.x, Valley.BENCH.y);
        node.setLocalTranslation(Valley.BENCH.x, level, Valley.BENCH.y);
        node.setLocalRotation(Shapes.yaw(Valley.BENCH_YAW));

        Vector3f grain = node.getLocalRotation().mult(Vector3f.UNIT_X);
        timber = lit(Materials.painterly(assets));
        timber.setVector3("Grain", grain);
        upright = lit(Materials.painterly(assets));
        upright.setVector3("Grain", Vector3f.UNIT_Y);
        cloth = lit(Materials.painterly(assets, "Cloth"));
        cloth.setVector3("Grain", grain);
        Material tin = Materials.pbr(assets, Tint.linear(0xC9C6BB), 0.35f, 0.40f);
        iron = Materials.pbr(assets, Tint.linear(0x3A3631), 0.7f, 0.55f);
        Material dark = Materials.pbr(assets, Tint.linear(0x2A1A0E), 0, 0.6f);
        glass = Materials.pbr(assets, Tint.linear(0x7A4E1C), 0, 0.25f);

        node.attachChild(worn);
        table(rnd, new Years.Bench(0, new int[5], new int[4], List.of()));
        mat(cloth);
        tarpaulin(cloth);
        crate(timber);
        mug(tin, dark);
        lantern(iron);
        brush(lit(Materials.painterly(assets)), tin);

        lantern.setRadius(LAMP_REACH);
        lantern.setPosition(toWorld(LANTERN));
        node.addLight(lantern);
        shine();

        Vector3f left = toWorld(new Vector3f(-HALF_X + HALF_Z, 0, 0));
        Vector3f right = toWorld(new Vector3f(HALF_X - HALF_Z, 0, 0));
        obstacles.bar(new Vector2f(left.x, left.z), new Vector2f(right.x, right.z), HALF_Z + 0.02f);
    }

    /** Registers a material that should catch the lantern's light. */
    public Material lit(Material m) {
        m.setVector4("Lamp", new Vector4f(0, 0, 0, LAMP_REACH));
        m.setColor("LampColor", ColorRGBA.Black);
        lampLit.add(m);
        return m;
    }

    public void unlit(Material m) {
        lampLit.remove(m);
    }

    // --- carpentry ---------------------------------------------------------------------

    private void add(Node parent, String name, MeshBuilder mb, Material m) {
        Geometry g = new Geometry(name, mb.build());
        g.setMaterial(m);
        g.setShadowMode(RenderQueue.ShadowMode.CastAndReceive);
        parent.attachChild(g);
    }

    private float turfAt(float x, float z) {
        Vector3f p = toWorld(new Vector3f(x, 0, z));
        return ground.height(p.x, p.z) - node.getLocalTranslation().y;
    }

    private float jitter(float amount) {
        return jitter(rnd, amount);
    }

    private static float jitter(Random rnd, float amount) {
        return (rnd.nextFloat() - 0.5f) * 2 * amount;
    }

    /** Weathers the bench, and puts in whatever has been mended by now. It stays as level as it was. */
    void age(Years.Bench bench) {
        worn.detachAllChildren();
        table(new Random(1926), bench); // the same dice as at first, so every old board stays the board it was
        patches(bench);
    }

    /** New wood is pale, then honey-coloured like the rest was once, and silver in the end. */
    private static Tint wood(Tint seasoned, int age, Years.Bench bench) {
        Tint now = age < bench.age() ? Tint.hex(0xD9B27C).mix(seasoned, Math.min(1, age / 6f)) : seasoned;
        return now.mix(Tint.hex(0x8F8D84), 0.62f * (1 - FastMath.pow(2, -age / 8f)));
    }

    /** Squares of newer canvas, stitched on near the edges, clear of whatever is being cleaned. */
    private void patches(Years.Bench bench) {
        float[][] places = {{-0.345f, -0.205f, 0.055f, 0.045f, 0.12f}, {0.350f, 0.245f, 0.046f, 0.058f, -0.2f}, {0.330f, -0.215f, 0.060f, 0.040f, 0.06f}};
        MeshBuilder mb = new MeshBuilder();
        Tint thread = Tint.hex(0x4E4637);
        for (int i = 0; i < bench.patches().size(); i++) {
            float[] p = places[i];
            Quaternion turn = Shapes.yaw(p[4]);
            Vector3f mid = new Vector3f(p[0], MAT_Y + 0.0055f, p[1]);
            Tint fabric = Tint.hex(i == 1 ? 0x6F7F86 : 0xA79C7C).mix(CANVAS, 0.7f * (1 - FastMath.pow(2, -bench.patches().get(i) / 8f)));
            Shapes.rock(mb, mid, new Vector3f(p[2], 0.0030f, p[3]), turn, 0.10f, 0.012f, 4, 70 + i, fabric);
            for (int side = 0; side < 4; side++) {
                boolean along = side < 2;
                int count = 7;
                for (int k = 0; k < count; k++) {
                    float t = (k + 0.5f) / count * 2 - 1;
                    float edge = side % 2 == 0 ? 1 : -1;
                    Vector3f a = along ? new Vector3f(t * p[2], 0.0036f, edge * (p[3] - 0.006f)) : new Vector3f(edge * (p[2] - 0.006f), 0.0036f, t * p[3]);
                    Vector3f b = a.add(along ? new Vector3f(0.002f, -0.0015f, edge * 0.010f) : new Vector3f(edge * 0.010f, -0.0015f, 0.002f));
                    Shapes.rod(mb, turn.mult(a).addLocal(mid), turn.mult(b).addLocal(mid), 0.0011f, 0.0011f, 4, thread);
                }
            }
        }
        if (!mb.isEmpty()) {
            add(worn, "Patches", mb, cloth);
        }
    }

    private void table(Random rnd, Years.Bench bench) {
        MeshBuilder planks = new MeshBuilder();
        MeshBuilder fittings = new MeshBuilder();
        int boards = 5;
        float width = 2 * HALF_Z / boards;
        for (int i = 0; i < boards; i++) {
            float z = -HALF_Z + width * (i + 0.5f);
            Shapes.rock(planks, new Vector3f(jitter(rnd, 0.015f), TOP - 0.022f + jitter(rnd, 0.0012f), z),
                    new Vector3f(HALF_X + jitter(rnd, 0.02f), 0.022f, width / 2 - 0.0025f),
                    new Quaternion().fromAngles(jitter(rnd, 0.002f), jitter(rnd, 0.002f), 0), 0.05f, 0.004f, 4, i * 13,
                    wood(OAK, bench.planks()[i], bench).scale(0.92f + 0.16f * rnd.nextFloat()));
            for (int k = 0; k < 4 && bench.planks()[i] < bench.age(); k++) { // a pair of new nails at either end
                Vector3f nail = new Vector3f((k < 2 ? -1 : 1) * (HALF_X - 0.07f), TOP - 0.0015f, z + (k % 2 == 0 ? 0.035f : -0.035f));
                Shapes.rod(fittings, nail, nail.add(0, 0.003f, 0), 0.006f, 0.005f, 8, NONE);
            }
        }
        Tint frame = wood(OLD_OAK, bench.age(), bench);
        // Aprons and a slatted shelf between the legs
        for (int side = -1; side <= 1; side += 2) {
            Shapes.box(planks, new Vector3f(0, TOP - 0.095f, side * (HALF_Z - 0.07f)), new Vector3f(HALF_X - 0.10f, 0.048f, 0.014f),
                    Quaternion.IDENTITY, frame);
            Shapes.rock(planks, new Vector3f(0, 0.24f, side * 0.13f), new Vector3f(HALF_X - 0.09f, 0.014f, 0.10f),
                    Quaternion.IDENTITY, 0.05f, 0.006f, 3, 60 + side, frame.scale(0.95f));
        }
        add(worn, "Planks", planks, timber);

        MeshBuilder legs = new MeshBuilder();
        int n = 0;
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                float x = sx * (HALF_X - 0.12f);
                float z = sz * (HALF_Z - 0.07f);
                float splay = 0.03f;
                float foot = turfAt(x, z) - 0.08f;
                Shapes.tube(legs, List.of(new Vector3f(x, TOP - 0.045f, z), new Vector3f(x + sx * splay, foot, z + sz * splay)),
                        new float[] {0.040f, 0.036f}, 6, 1, wood(OLD_OAK, bench.legs()[n], bench), wood(OLD_OAK, bench.legs()[n], bench).scale(0.7f));
                if (bench.legs()[n] < bench.age()) { // strapped to the apron, to be on the safe side
                    Shapes.box(fittings, new Vector3f(x, TOP - 0.115f, z + sz * 0.036f), new Vector3f(0.036f, 0.010f, 0.005f), Quaternion.IDENTITY, NONE);
                }
                n++;
            }
            float x = sx * (HALF_X - 0.11f);
            Shapes.box(legs, new Vector3f(x, 0.215f, 0), new Vector3f(0.018f, 0.030f, HALF_Z - 0.06f), Quaternion.IDENTITY, frame.scale(0.85f));
        }
        add(worn, "Legs", legs, upright);
        if (!fittings.isEmpty()) {
            add(worn, "Nails and straps", fittings, iron);
        }
    }

    /** Canvas laid over the planks, rumpled at the edges and hanging a hand's breadth over the front. */
    private void mat(Material cloth) {
        MeshBuilder mb = new MeshBuilder();
        int nx = 60;
        int nz = 56;
        float halfX = 0.47f;
        float back = -0.31f;
        float lip = HALF_Z + 0.006f;
        float length = lip - back + 0.17f;
        Vector3f[][] p = new Vector3f[nx + 1][nz + 1];
        for (int i = 0; i <= nx; i++) {
            for (int j = 0; j <= nz; j++) {
                float x = -halfX + 2 * halfX * i / nx;
                float run = length * j / nz;
                float z = back + run;
                float fold = Noise.fbm(x * 5 + 3, run * 4, 2, 901) - 0.5f;
                float edge = Math.max(Noise.smooth(halfX - 0.16f, halfX, Math.abs(x)), 1 - Noise.smooth(0, 0.14f, run));
                float y = MAT_Y + (0.0012f + 0.012f * edge) * Math.max(0, fold + 0.12f) * 2;
                if (z > lip) { // over the edge and down, with soft vertical folds
                    float drop = z - lip;
                    y = MAT_Y - 0.004f - drop;
                    z = lip + 0.012f + 0.016f * FastMath.sin(x * 21 + 1) * Math.min(1, drop * 9) + 0.02f * drop;
                }
                p[i][j] = new Vector3f(x + 0.006f * FastMath.sin(run * 13), y, z + 0.005f * FastMath.sin(x * 11));
            }
        }
        int[][] v = new int[nx + 1][nz + 1];
        for (int i = 0; i <= nx; i++) {
            for (int j = 0; j <= nz; j++) {
                Vector3f dx = p[Math.min(i + 1, nx)][j].subtract(p[Math.max(i - 1, 0)][j]);
                Vector3f dz = p[i][Math.min(j + 1, nz)].subtract(p[i][Math.max(j - 1, 0)]);
                boolean hem = i < 2 || i > nx - 2 || j < 2 || j > nz - 2;
                v[i][j] = mb.vertex(p[i][j], dz.cross(dx).normalizeLocal(), hem ? CANVAS.scale(0.80f) : CANVAS, 1, 0, 0);
            }
        }
        for (int i = 0; i < nx; i++) {
            for (int j = 0; j < nz; j++) {
                mb.quad(v[i][j], v[i][j + 1], v[i + 1][j + 1], v[i + 1][j]);
            }
        }
        add(node, "Mat", mb, cloth);
    }

    /** Spare tarpaulin, folded and squared away at the back corner. */
    private void tarpaulin(Material cloth) {
        MeshBuilder mb = new MeshBuilder();
        for (int layer = 0; layer < 4; layer++) {
            Shapes.rock(mb, new Vector3f(-0.655f + jitter(0.006f), TOP + 0.010f + layer * 0.017f, -0.20f + jitter(0.006f)),
                    new Vector3f(0.145f - layer * 0.003f, 0.0095f, 0.125f - layer * 0.002f),
                    Shapes.yaw(0.10f + jitter(0.025f)), 0.22f, 0.02f, 5, 40 + layer, TARP.scale(0.92f + 0.05f * layer));
        }
        add(node, "Tarpaulin", mb, cloth);
    }

    private void crate(Material timber) {
        MeshBuilder mb = new MeshBuilder();
        Quaternion turn = Shapes.yaw(-0.14f);
        Vector3f base = new Vector3f(0.665f, TOP, -0.185f);
        Vector3f half = new Vector3f(0.150f, 0.075f, 0.110f);
        for (int side = -1; side <= 1; side += 2) {
            for (int slat = 0; slat < 3; slat++) {
                float y = 0.028f + slat * 0.050f;
                Tint wood = OAK.scale(0.82f + 0.2f * rnd.nextFloat());
                board(mb, base, turn, new Vector3f(0, y, side * half.z), new Vector3f(half.x, 0.021f, 0.006f), wood);
                board(mb, base, turn, new Vector3f(side * half.x, y, 0), new Vector3f(0.006f, 0.021f, half.z), wood.scale(0.93f));
            }
            for (int end = -1; end <= 1; end += 2) {
                board(mb, base, turn, new Vector3f(end * (half.x - 0.012f), half.y, side * (half.z - 0.012f)),
                        new Vector3f(0.010f, half.y, 0.010f), OLD_OAK);
            }
        }
        board(mb, base, turn, new Vector3f(0, 0.008f, 0), new Vector3f(half.x, 0.006f, half.z), OLD_OAK.scale(0.7f));
        add(node, "Crate", mb, timber);
    }

    private static void board(MeshBuilder mb, Vector3f base, Quaternion turn, Vector3f at, Vector3f half, Tint tint) {
        Shapes.box(mb, turn.mult(at).addLocal(base), half, turn, tint);
    }

    private void mug(Material tin, Material tea) {
        Vector3f at = new Vector3f(-0.66f, TOP, 0.17f);
        MeshBuilder mb = new MeshBuilder();
        Shapes.tube(mb, List.of(at, at.add(0, 0.004f, 0), at.add(0, 0.080f, 0), at.add(0, 0.086f, 0), at.add(0, 0.080f, 0), at.add(0, 0.064f, 0)),
                new float[] {0.036f, 0.039f, 0.040f, 0.0415f, 0.037f, 0.0365f}, 26, 1, NONE, NONE);
        List<Vector3f> handle = new ArrayList<>();
        float[] r = new float[11];
        for (int i = 0; i <= 10; i++) {
            float a = -FastMath.HALF_PI + FastMath.PI * i / 10;
            handle.add(at.add(-0.038f - 0.026f * FastMath.cos(a), 0.044f + 0.026f * FastMath.sin(a), 0));
            r[i] = 0.0042f;
        }
        Shapes.tube(mb, handle, r, 7, 1, NONE, NONE);
        add(node, "Mug", mb, tin);
        MeshBuilder drink = new MeshBuilder();
        Shapes.rod(drink, at.add(0, 0.060f, 0), at.add(0, 0.0655f, 0), 0.0368f, 0.0368f, 22, NONE);
        add(node, "Tea", drink, tea);
    }

    private void lantern(Material iron) {
        MeshBuilder mb = new MeshBuilder();
        // Shepherd's crook planted behind the bench
        float x = 0.62f;
        float z = -HALF_Z - 0.10f;
        Shapes.tube(mb, List.of(new Vector3f(x, turfAt(x, z) - 0.2f, z), new Vector3f(x, 1.2f, z), new Vector3f(x - 0.005f, 1.86f, z + 0.01f),
                        new Vector3f(x - 0.06f, 1.985f, z + 0.06f), new Vector3f(x - 0.17f, 2.02f, z + 0.16f),
                        new Vector3f(LANTERN.x + 0.01f, 1.97f, LANTERN.z - 0.01f), new Vector3f(LANTERN.x, 1.90f, LANTERN.z),
                        new Vector3f(LANTERN.x + 0.02f, 1.875f, LANTERN.z)),
                new float[] {0.015f, 0.014f, 0.012f, 0.011f, 0.0105f, 0.010f, 0.009f, 0.007f}, 9, 1, NONE, NONE);
        Vector3f c = LANTERN;
        float r = 0.062f;
        Shapes.tube(mb, ringPath(c.add(0, 0.235f, 0), 0.036f, true), fill(17, 0.0035f), 5, 1, NONE, NONE);
        Shapes.tube(mb, List.of(c.add(0, 0.205f, 0), c.add(0, 0.17f, 0), c.add(0, 0.115f, 0), c.add(0, 0.098f, 0)),
                new float[] {0.012f, 0.028f, 0.078f, 0.080f}, 18, 1, NONE, NONE);
        Shapes.tube(mb, List.of(c.add(0, -0.098f, 0), c.add(0, -0.112f, 0), c.add(0, -0.135f, 0)),
                new float[] {0.074f, 0.078f, 0.070f}, 18, 1, NONE, NONE);
        for (int i = 0; i < 6; i++) {
            float a = FastMath.TWO_PI * i / 6;
            Vector3f out = new Vector3f(FastMath.cos(a) * r, 0, FastMath.sin(a) * r);
            Shapes.rod(mb, c.add(out).addLocal(0, -0.10f, 0), c.add(out).addLocal(0, 0.10f, 0), 0.0036f, 0.0036f, 5, NONE);
        }
        Shapes.tube(mb, ringPath(c, r + 0.002f, false), fill(17, 0.003f), 5, 1, NONE, NONE);
        add(node, "Lantern", mb, iron);

        MeshBuilder pane = new MeshBuilder();
        Shapes.tube(pane, List.of(c.add(0, -0.098f, 0), c.add(0, 0, 0), c.add(0, 0.098f, 0)), new float[] {0.046f, 0.053f, 0.044f}, 16, 1, NONE, NONE);
        Geometry flame = new Geometry("Lantern glass", pane.build());
        flame.setMaterial(glass);
        flame.setShadowMode(RenderQueue.ShadowMode.Off);
        node.attachChild(flame);
    }

    private static List<Vector3f> ringPath(Vector3f c, float r, boolean upright) {
        List<Vector3f> path = new ArrayList<>();
        for (int i = 0; i <= 16; i++) {
            float a = FastMath.TWO_PI * i / 16;
            path.add(upright ? c.add(FastMath.cos(a) * r, FastMath.sin(a) * r, 0) : c.add(FastMath.cos(a) * r, 0, FastMath.sin(a) * r));
        }
        return path;
    }

    private static float[] fill(int n, float r) {
        float[] a = new float[n];
        java.util.Arrays.fill(a, r);
        return a;
    }

    /** Origin at the bristle tips, handle along +y, so it can be pressed against things. */
    private void brush(Material wood, Material ferruleMetal) {
        MeshBuilder handle = new MeshBuilder();
        Tint beech = Tint.hex(0xB98A55);
        Shapes.tube(handle, List.of(new Vector3f(0, 0.052f, 0), new Vector3f(0, 0.075f, 0), new Vector3f(0, 0.115f, 0),
                        new Vector3f(0, 0.160f, 0), new Vector3f(0, 0.190f, 0), new Vector3f(0, 0.198f, 0)),
                new float[] {0.0115f, 0.0090f, 0.0070f, 0.0095f, 0.0075f, 0.0030f}, 12, 1, beech, beech.scale(1.1f));
        Random hair = new Random(5);
        for (int i = 0; i < 130; i++) {
            float a = hair.nextFloat() * FastMath.TWO_PI;
            float r = FastMath.sqrt(hair.nextFloat());
            Vector3f root = new Vector3f(FastMath.cos(a) * r * 0.0095f, 0.037f, FastMath.sin(a) * r * 0.0095f);
            Vector3f tip = new Vector3f(FastMath.cos(a) * r * 0.0165f, 0.004f * hair.nextFloat(), FastMath.sin(a) * r * 0.0165f);
            Tint t = Tint.hex(0xD9C08F).mix(Tint.hex(0x8A6A3E), hair.nextFloat() * 0.8f);
            Shapes.tube(handle, List.of(root, tip), new float[] {0.0013f, 0.0006f}, 3, 1, t.scale(0.7f), t);
        }
        add(brush, "Brush wood", handle, wood);
        MeshBuilder ferrule = new MeshBuilder();
        Shapes.tube(ferrule, List.of(new Vector3f(0, 0.034f, 0), new Vector3f(0, 0.058f, 0)), new float[] {0.0115f, 0.0122f}, 14, 1, NONE, NONE);
        add(brush, "Ferrule", ferrule, ferruleMetal);
        node.attachChild(brush);
        restBrush(1);
    }

    // --- in use ------------------------------------------------------------------------

    /** Lets the brush drift back to its corner of the table. @param amount 0..1 of the way there */
    public void restBrush(float amount) {
        Quaternion lie = Shapes.yaw(0.5f).multLocal(new Quaternion().fromAngleAxis(FastMath.HALF_PI + 0.05f, Vector3f.UNIT_X));
        moveBrush(new Vector3f(0.62f, TOP + 0.0165f, 0.10f), lie, amount);
    }

    /** Eases the brush towards a pose given in bench space. */
    public void moveBrush(Vector3f tip, Quaternion pose, float amount) {
        brush.setLocalTranslation(brush.getLocalTranslation().clone().interpolateLocal(tip, amount));
        Quaternion q = brush.getLocalRotation().clone();
        q.slerp(pose, amount);
        brush.setLocalRotation(q);
    }

    void update(float tpf) {
        clock += tpf;
        shine();
    }

    /** 1 = the usual friendly flame; the bench turns it up while somebody is working. */
    public void setGlow(float level) {
        glow = level;
    }

    /** Fades the lantern as the bench slips out of its own time. 1 = all here. */
    void setPresence(float presence) {
        this.presence = presence;
    }

    /** Lends the lamplight on the ground to a fire of the past. It shows once the bench has mostly gone. @param at null if none burns */
    public void lendLight(Vector3f at, ColorRGBA colour) {
        hearth = at;
        hearthGlow = colour;
    }

    private void shine() {
        float flicker = 0.94f + 0.04f * FastMath.sin(clock * 7.3f) * FastMath.sin(clock * 3.1f + 1) + 0.02f * FastMath.sin(clock * 17);
        float level = 1.25f * glow * flicker * Math.max(0, 2 * presence - 1);
        ColorRGBA colour = AMBER.mult(level);
        lantern.setColor(colour);
        Vector3f p = lantern.getPosition();
        if (presence < 0.5f && hearth != null) {
            p = hearth;
            colour = hearthGlow.mult(1 - 2 * presence);
        }
        for (Material m : lampLit) {
            m.setVector4("Lamp", new Vector4f(p.x, p.y, p.z, LAMP_REACH));
            m.setColor("LampColor", colour);
        }
        glass.setColor("Emissive", new ColorRGBA(3.0f * flicker, 1.20f * flicker, 0.26f * flicker, 1));
    }

    Node node() {
        return node;
    }

    /** Where things are placed to be worked on; attach them here to share the lantern's light. */
    public Node surface() {
        return node;
    }

    public Vector3f matCentre() {
        return new Vector3f(0, MAT_Y + 0.001f, 0.045f);
    }

    public Vector3f toWorld(Vector3f local) {
        return node.getLocalRotation().mult(local).addLocal(node.getLocalTranslation());
    }

    public Quaternion facing() {
        return node.getLocalRotation();
    }

    /** True when somebody at {@code eye} looking along {@code gaze} is looking at the bench from up close. */
    public boolean isRegarded(Vector3f eye, Vector3f gaze) {
        Quaternion home = facing().inverse();
        Vector3f from = home.mult(eye.subtract(node.getLocalTranslation()));
        float dx = Math.max(0, Math.abs(from.x) - HALF_X);
        float dz = Math.max(0, Math.abs(from.z) - HALF_Z);
        if (dx * dx + dz * dz > 1.7f * 1.7f) {
            return false;
        }
        // Slab test against the bench, grown a little so it need not be stared at.
        Vector3f d = home.mult(gaze);
        float[] lo = {-HALF_X - 0.15f, 0, -HALF_Z - 0.15f};
        float[] hi = {HALF_X + 0.15f, 1.35f, HALF_Z + 0.15f};
        float enter = 0;
        float leave = 6;
        for (int axis = 0; axis < 3; axis++) {
            float slope = Math.abs(d.get(axis)) < 1e-5f ? 1e-5f : d.get(axis);
            float a = (lo[axis] - from.get(axis)) / slope;
            float b = (hi[axis] - from.get(axis)) / slope;
            enter = Math.max(enter, Math.min(a, b));
            leave = Math.min(leave, Math.max(a, b));
        }
        return enter <= leave;
    }
}
