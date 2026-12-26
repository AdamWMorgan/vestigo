package game.world;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;

import java.util.List;
import java.util.Random;

/** Everything people (and sheep) have left standing in the valley. */
public final class PropBuilder {
    /** x, z, scale of the trees within the walkable meadow. */
    public static final float[][] TREES = {
        {11, 46, 1.05f}, {-27, 51, 1.15f}, {-50, 38, 0.95f}, {-64, 12, 1.1f}, {-72, -28, 1.2f},
        {-54, -62, 1.0f}, {-13, -66, 1.1f}, {13, -28, 0.9f}, {22, 9, 1.05f}, {-40, -24, 0.85f},
        {62, 6, 1.1f}, {68, -36, 1.0f}, {74, 40, 1.15f}, {50, 50, 0.95f}, {48, -66, 1.05f},
        {-76, 48, 1.0f}, {5, -78, 0.9f}, {58, -56, 0.85f}, {-33, 22, 0.8f}};

    private static final Tint WOOD = Tint.hex(0x8A775C);
    private static final Tint LIMESTONE = Tint.hex(0xB9AE96);

    private final Valley valley;
    private final Heightfield ground;
    private final Obstacles obstacles;
    private final Material plain;
    private final Material mossy;
    private final Random rnd = new Random(1899);
    private final Node node = new Node("Props");
    /** What was not there yet long ago, or not like this. */
    private final Node recent = new Node("Of this age");

    PropBuilder(Valley valley, Heightfield ground, Obstacles obstacles, AssetManager am, DigMap digs) {
        this.valley = valley;
        this.ground = ground;
        this.obstacles = obstacles;
        this.plain = Materials.painterly(am);
        this.mossy = Materials.painterly(am, "Moss");
        mossy.setTexture("DigMap", digs.texture()); // cobbles come away with the turf they lie in
        mossy.setVector4("DigBounds", digs.bounds());
    }

    Node build(TreeFactory flora) {
        fieldWall();
        fence();
        romanStones();
        steppingStones();
        cobbles();
        planting(flora);
        cottage();
        sheep();
        return node;
    }

    /**
     * Everything that goes when the present slips away: walls, fence and hedges, but also the stones that hint at
     * something older, which would only tell tales. What is left is water, scrub and open ground.
     */
    Node recent() {
        return recent;
    }

    private void add(String name, MeshBuilder mb, Material m) {
        Geometry g = new Geometry(name, mb.build());
        g.setMaterial(m);
        g.setShadowMode(RenderQueue.ShadowMode.CastAndReceive);
        recent.attachChild(g);
    }

    /** The same trees grown vast, and a deeper wood beyond. They stand only where trees stand now, or out past the hedges. */
    Node oldWood(TreeFactory flora) {
        Node wood = new Node("Old wood");
        Random dice = new Random(43);
        for (int i = 0; i < TREES.length; i++) {
            float[] t = TREES[i];
            wood.attachChild(flora.tree(i + 2, on(t[0], t[1], -0.15f), dice.nextFloat() * 6, t[2] * (1.55f + 0.35f * dice.nextFloat())));
        }
        for (int i = 0; i < 90; i++) {
            float a = FastMath.TWO_PI * (i + dice.nextFloat()) / 90;
            float r = 94 + 34 * dice.nextFloat();
            float x = FastMath.cos(a) * r * 1.12f;
            float z = FastMath.sin(a) * r * 1.08f;
            if (Math.max(Math.abs(x), Math.abs(z)) > 91 && valley.streamDistance(x, z) > 7) {
                wood.attachChild(flora.tree(dice.nextInt(6), on(x, z, -0.2f), dice.nextFloat() * 6, 1.5f + 0.9f * dice.nextFloat()));
            }
        }
        return wood;
    }

    private Vector3f on(float x, float z, float lift) {
        boolean inner = Math.max(Math.abs(x), Math.abs(z)) < Valley.INNER;
        return new Vector3f(x, (inner ? ground.height(x, z) : valley.height(x, z)) + lift, z);
    }

    private void fieldWall() {
        for (Vector2f[] run : Valley.WALL) {
            for (int s = 0; s + 1 < run.length; s++) {
                MeshBuilder mb = new MeshBuilder();
                Vector2f a = run[s];
                Vector2f b = run[s + 1];
                obstacles.bar(a, b, 0.42f);
                float length = a.distance(b);
                float yaw = -FastMath.atan2(b.y - a.y, b.x - a.x);
                for (int course = 0; course < 4; course++) {
                    float at = -rnd.nextFloat() * 0.3f;
                    while (at < length) {
                        float w = 0.34f + 0.34f * rnd.nextFloat();
                        float mid = at + w / 2;
                        at += w * 0.97f;
                        float x = a.x + (b.x - a.x) * mid / length;
                        float z = a.y + (b.y - a.y) * mid / length;
                        // The top courses have tumbled away unevenly over the centuries.
                        float standing = 1.7f + 3.0f * Noise.fbm(x * 0.17f, z * 0.17f, 2, 303);
                        if (course > standing) {
                            continue;
                        }
                        float h = 0.135f + 0.02f * rnd.nextFloat();
                        Vector3f c = on(x + (rnd.nextFloat() - 0.5f) * 0.07f, z + (rnd.nextFloat() - 0.5f) * 0.07f,
                                0.08f + course * 0.235f);
                        Quaternion rot = Shapes.yaw(yaw + (rnd.nextFloat() - 0.5f) * 0.16f)
                                .mult(new Quaternion().fromAngles((rnd.nextFloat() - 0.5f) * 0.1f, 0,
                                        (rnd.nextFloat() - 0.5f) * 0.12f));
                        Shapes.rock(mb, c, new Vector3f(w * 0.53f, h, 0.29f - course * 0.022f), rot,
                                0.42f, 0.035f, 2, rnd.nextInt(500), stone());
                    }
                }
                for (int k = 0; k < length / 2.6f; k++) { // tumble at the foot
                    float t = rnd.nextFloat();
                    float side = (rnd.nextBoolean() ? 1 : -1) * (0.55f + 0.7f * rnd.nextFloat());
                    float x = a.x + (b.x - a.x) * t + FastMath.sin(yaw) * side;
                    float z = a.y + (b.y - a.y) * t + FastMath.cos(yaw) * side;
                    float s0 = 0.10f + 0.12f * rnd.nextFloat();
                    Shapes.rock(mb, on(x, z, s0 * 0.3f), new Vector3f(s0 * 1.4f, s0 * 0.8f, s0),
                            Shapes.yaw(rnd.nextFloat() * 6), 0.55f, 0.05f, 2, rnd.nextInt(500), stone());
                }
                add("Field wall", mb, mossy);
            }
        }
    }

    private Tint stone() {
        return Tint.hex(0x8F8A7C).mix(rnd.nextBoolean() ? LIMESTONE : Tint.hex(0x6E6A62), rnd.nextFloat() * 0.8f);
    }

    private void fence() {
        MeshBuilder mb = new MeshBuilder();
        for (Vector2f[] run : Valley.FENCE) {
            for (int s = 0; s + 1 < run.length; s++) {
                Vector2f a = run[s];
                Vector2f b = run[s + 1];
                int bays = Math.max(1, Math.round(a.distance(b) / 2.5f));
                Vector3f last = null;
                for (int k = 0; k <= bays; k++) {
                    float t = k / (float) bays;
                    Vector3f foot = on(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t, 0);
                    if (k > 0 || s == 0) {
                        Vector3f top = foot.add((rnd.nextFloat() - 0.5f) * 0.09f, 1.18f, (rnd.nextFloat() - 0.5f) * 0.09f);
                        Shapes.rod(mb, foot.add(0, -0.2f, 0), top, 0.075f, 0.062f, 7, WOOD.scale(0.8f + 0.25f * rnd.nextFloat()));
                    }
                    if (last != null) {
                        for (float h : new float[] {0.45f, 0.78f, 1.06f}) {
                            Shapes.tube(mb, List.of(last.add(0, h + sag(), 0), foot.add(0, h + sag(), 0)),
                                    new float[] {0.05f, 0.05f}, 5, 0.55f, WOOD.scale(0.95f), WOOD);
                        }
                    }
                    last = foot;
                }
            }
        }
        // Five-bar farm gate.
        Vector3f hinge = on(-9.1f, 61, 0);
        Vector3f latch = on(-4.9f, 61, 0);
        Tint oak = Tint.hex(0x9B8A6C);
        Shapes.rod(mb, hinge.add(0, -0.2f, 0), hinge.add(0, 1.5f, 0), 0.11f, 0.10f, 8, WOOD.scale(0.7f));
        Shapes.rod(mb, latch.add(0, -0.2f, 0), latch.add(0, 1.5f, 0), 0.11f, 0.10f, 8, WOOD.scale(0.7f));
        Vector3f h0 = hinge.add(0.2f, 0.2f, 0);
        Vector3f l0 = latch.add(-0.2f, 0.2f, 0);
        for (int bar = 0; bar < 5; bar++) {
            float y = bar * 0.235f;
            Shapes.rod(mb, h0.add(0, y, 0), l0.add(0, y, 0), 0.032f, 0.032f, 5, oak);
        }
        Shapes.rod(mb, h0, h0.add(0, 1.02f, 0), 0.042f, 0.042f, 5, oak);
        Shapes.rod(mb, l0, l0.add(0, 1.0f, 0), 0.042f, 0.042f, 5, oak);
        Shapes.rod(mb, h0.add(0, 0, 0.04f), l0.add(0, 0.95f, 0.04f), 0.03f, 0.03f, 5, oak);
        add("Fence", mb, plain);
    }

    /** Worn cobbles wherever the ground sounds of stone. Uses its own dice so nothing else moves. */
    private void cobbles() {
        MeshBuilder mb = new MeshBuilder();
        Random dice = new Random(212);
        for (float x = -84; x < 24; x += 0.40f) {
            for (float z = -54; z < 12; z += 0.40f) {
                float px = x + 0.36f * dice.nextFloat();
                float pz = z + 0.36f * dice.nextFloat();
                float size = 0.07f + 0.09f * dice.nextFloat();
                float turn = dice.nextFloat() * 6;
                float shade = dice.nextFloat();
                float gaps = Noise.fbm(px * 0.45f, pz * 0.45f, 2, 611);
                if (dice.nextFloat() > 1.9f * (gaps - 0.32f) || !valley.cobbled(px, pz) || valley.wallDistance(px, pz) < 0.4f) {
                    continue;
                }
                Shapes.rock(mb, on(px, pz, -0.012f), new Vector3f(size * 1.2f, 0.038f, size), Shapes.yaw(turn),
                        0.60f, 0.05f, 2, dice.nextInt(500), Tint.hex(0x857F70).mix(LIMESTONE, shade * 0.8f));
            }
        }
        add("Cobbles", mb, mossy);
        recent.getChild("Cobbles").setShadowMode(RenderQueue.ShadowMode.Receive); // or lifted ones would still cast theirs
    }

    private float sag() {
        return (rnd.nextFloat() - 0.5f) * 0.06f;
    }

    /** Dressed limestone peeping from the turf: the hint that something large once stood here. */
    private void romanStones() {
        MeshBuilder mb = new MeshBuilder();
        float[][] blocks = {{-3.4f, 17.2f, 0.4f}, {5.2f, 17.5f, -0.2f}, {6.4f, 18.8f, 0.9f}, {-17, -7, 0.1f},
            {-15.6f, -7.2f, 0.15f}, {-2, 1.6f, 1.5f}, {15, 9, 0.6f}, {21, -12, 0.3f}};
        for (float[] b : blocks) {
            Vector2f p = valley.fromFort(b[0], b[1]);
            Vector3f half = new Vector3f(0.42f + 0.15f * rnd.nextFloat(), 0.24f, 0.30f);
            Shapes.rock(mb, on(p.x, p.y, 0.10f), half,
                    Shapes.yaw(b[2]).mult(new Quaternion().fromAngles(0.08f, 0, (rnd.nextFloat() - 0.5f) * 0.3f)),
                    0.10f, 0.02f, 3, rnd.nextInt(300), LIMESTONE);
            obstacles.post(p.x, p.y, 0.35f);
        }
        // Broken column: one drum still upright, its neighbour rolled into the grass.
        Vector2f c = valley.fromFort(11, -4);
        Vector3f base = on(c.x, c.y, 0);
        Shapes.rock(mb, base.add(0, 0.05f, 0), new Vector3f(0.52f, 0.16f, 0.52f), Shapes.yaw(0.3f), 0.08f, 0.02f, 3, 8, LIMESTONE);
        Shapes.tube(mb, List.of(base.add(0, 0.15f, 0), base.add(0, 0.28f, 0), base.add(0, 0.34f, 0),
                        base.add(0.01f, 0.95f, 0), base.add(0.03f, 1.22f, 0.02f)),
                new float[] {0.42f, 0.42f, 0.33f, 0.315f, 0.29f}, 16, 1, LIMESTONE, LIMESTONE.scale(1.05f));
        obstacles.post(c.x, c.y, 0.42f);
        Vector2f f = valley.fromFort(13.4f, -2.6f);
        Vector3f lie = on(f.x, f.y, 0.20f);
        Shapes.tube(mb, List.of(lie.add(-0.5f, 0.02f, 0.2f), lie, lie.add(0.52f, -0.03f, -0.22f)),
                new float[] {0.32f, 0.325f, 0.315f}, 16, 1, LIMESTONE, LIMESTONE);
        obstacles.post(f.x, f.y, 0.45f);
        add("Roman stones", mb, mossy);
    }

    private void steppingStones() {
        MeshBuilder mb = new MeshBuilder();
        float z = Valley.FORD_Z + 3.4f;
        float half = valley.streamHalfWidth(z) + 1.4f;
        int n = Math.round(half * 2 / 0.95f);
        for (int k = 0; k <= n; k++) {
            float x = valley.streamX(z) - half + 2 * half * k / n;
            float zz = z + (rnd.nextFloat() - 0.5f) * 0.4f;
            Shapes.rock(mb, new Vector3f(x, 0.0f, zz), new Vector3f(0.36f, 0.17f, 0.30f + 0.08f * rnd.nextFloat()),
                    Shapes.yaw(rnd.nextFloat() * 3), 0.5f, 0.03f, 3, rnd.nextInt(400), Tint.hex(0x8B8778));
        }
        add("Stepping stones", mb, plain);
        mb = new MeshBuilder();
        for (int k = 0; k < 150; k++) { // river-worn cobbles along both margins
            float cz = -95 + 190 * rnd.nextFloat();
            float side = rnd.nextBoolean() ? 1 : -1;
            float off = valley.streamHalfWidth(cz) * (0.55f + 0.75f * rnd.nextFloat());
            float x = valley.streamX(cz) + side * off;
            float s = 0.07f + 0.20f * rnd.nextFloat() * rnd.nextFloat();
            Shapes.rock(mb, on(x, cz, s * 0.2f), new Vector3f(s * 1.3f, s * 0.75f, s), Shapes.yaw(rnd.nextFloat() * 6),
                    0.8f, 0.03f, 2, rnd.nextInt(400), stone().mix(Tint.hex(0x9A7F63), rnd.nextFloat() * 0.5f));
        }
        add("River stones", mb, plain);
        node.attachChild(recent.getChild("River stones")); // the river has always had those
    }

    private void planting(TreeFactory flora) {
        for (int i = 0; i < TREES.length; i++) {
            float[] t = TREES[i];
            recent.attachChild(flora.tree(i, on(t[0], t[1], 0), rnd.nextFloat() * 6, t[2] * 1.12f));
            obstacles.post(t[0], t[1], 0.42f * t[2]);
        }
        for (int i = 0; i < 70; i++) { // woodland edge beyond the field
            float a = FastMath.TWO_PI * rnd.nextFloat();
            float r = 98 + 85 * rnd.nextFloat();
            float x = FastMath.cos(a) * r * 1.1f;
            float z = FastMath.sin(a) * r * 1.05f;
            if (Math.max(Math.abs(x), Math.abs(z)) > 93) {
                recent.attachChild(flora.tree(rnd.nextInt(6), on(x, z, -0.1f), rnd.nextFloat() * 6, 1.1f + 0.7f * rnd.nextFloat()));
            }
        }
        hedgeLine(flora, new Vector2f(-88, 62), new Vector2f(-89, -86));
        hedgeLine(flora, new Vector2f(-89, -86), new Vector2f(88, -87));
        hedgeLine(flora, new Vector2f(88, -87), new Vector2f(88, 62));
        hedgeLine(flora, new Vector2f(-100, 99), new Vector2f(100, 99));

        for (int i = 0; i < 46; i++) {
            float x;
            float z;
            if (i < 26) { // alder scrub along the banks
                z = -82 + 164 * rnd.nextFloat();
                if (Math.abs(z - Valley.FORD_Z) < 9) {
                    continue;
                }
                float side = rnd.nextBoolean() ? 1 : -1;
                x = valley.streamX(z) + side * (valley.streamHalfWidth(z) + 3 + 2.5f * rnd.nextFloat());
            } else {
                x = -84 + 168 * rnd.nextFloat();
                z = -80 + 135 * rnd.nextFloat();
            }
            boolean clear = valley.trackDistance(x, z) > 3 && valley.fortDistance(x, z) > 4
                    && valley.wallDistance(x, z) > 1.5f && !obstacles.blocks(x, z, 2)
                    && valley.streamDistance(x, z) > valley.streamHalfWidth(z) + 2
                    && new Vector2f(x, z).distance(Valley.START) > 7;
            if (clear) {
                float s = 0.8f + 0.7f * rnd.nextFloat();
                node.attachChild(flora.bush(i, on(x, z, -0.1f), rnd.nextFloat() * 6, s));
                obstacles.post(x, z, 0.65f * s);
            }
        }
    }

    private void hedgeLine(TreeFactory flora, Vector2f a, Vector2f b) {
        float length = a.distance(b);
        int n = Math.round(length / 3.5f);
        float yaw = -FastMath.atan2(b.y - a.y, b.x - a.x);
        for (int i = 0; i < n; i++) {
            float t = (i + 0.5f) / n;
            float x = a.x + (b.x - a.x) * t + (rnd.nextFloat() - 0.5f) * 0.7f;
            float z = a.y + (b.y - a.y) * t + (rnd.nextFloat() - 0.5f) * 0.7f;
            Quaternion rot = Shapes.yaw(yaw + (rnd.nextBoolean() ? 0 : FastMath.PI) + (rnd.nextFloat() - 0.5f) * 0.15f);
            recent.attachChild(flora.hedge(rnd.nextInt(3), on(x, z, -0.15f), rot, 1.05f + 0.35f * rnd.nextFloat()));
        }
    }

    /** A lime-washed cottage on the far slope with somebody home. */
    private void cottage() {
        MeshBuilder mb = new MeshBuilder();
        Vector3f o = on(-66, -128, 0.2f);
        Quaternion q = Shapes.yaw(0.35f);
        Tint wash = Tint.hex(0xEADFC6);
        Tint slate = Tint.hex(0x6B6470);
        Tint glow = Tint.hex(0xFFC860);
        Shapes.box(mb, o.add(q.mult(new Vector3f(0, 1.6f, 0))), new Vector3f(5.2f, 2.2f, 2.7f), q, wash);
        for (int side = -1; side <= 1; side += 2) {
            Quaternion pitch = q.mult(new Quaternion().fromAngles(side * 0.78f, 0, 0));
            Shapes.box(mb, o.add(q.mult(new Vector3f(0, 4.85f, side * 1.45f))), new Vector3f(5.6f, 0.12f, 2.15f), pitch, slate);
        }
        for (int side = -1; side <= 1; side += 2) { // gable ends, stepped to meet the roof
            for (int k = 0; k < 6; k++) {
                float w = 2.6f * (1 - k / 6f);
                Shapes.box(mb, o.add(q.mult(new Vector3f(side * 5.0f, 3.95f + k * 0.42f, 0))),
                        new Vector3f(0.18f, 0.24f, w), q, wash);
            }
        }
        Shapes.box(mb, o.add(q.mult(new Vector3f(4.3f, 6.6f, 0))), new Vector3f(0.5f, 1.3f, 0.5f), q, Tint.hex(0x9A8D7C));
        for (float x : new float[] {-3.4f, -1.4f, 2.8f}) {
            Shapes.box(mb, o.add(q.mult(new Vector3f(x, 1.9f, 2.72f))), new Vector3f(0.45f, 0.55f, 0.04f), q, glow);
        }
        Shapes.box(mb, o.add(q.mult(new Vector3f(0.8f, 1.1f, 2.72f))), new Vector3f(0.5f, 1.05f, 0.05f), q, Tint.hex(0x4F6B4A));
        add("Cottage", mb, plain);
    }

    private void sheep() {
        MeshBuilder mb = new MeshBuilder();
        Tint wool = Tint.hex(0xEDE3CC);
        Tint face = Tint.hex(0x4A4038);
        float[][] flock = {{-30, -104}, {-24, -109}, {-36, -112}, {-15, -106}, {-44, -106}, {-8, -114}, {2, -108}, {-20, -118}};
        for (float[] s : flock) {
            Vector3f o = on(s[0], s[1], 0);
            Quaternion q = Shapes.yaw(rnd.nextFloat() * 6.28f);
            Shapes.rock(mb, o.add(0, 0.78f, 0), new Vector3f(0.68f, 0.42f, 0.42f), q, 0.95f, 0.045f, 5, rnd.nextInt(90), wool);
            Shapes.rock(mb, o.add(q.mult(new Vector3f(0.78f, 0.62f, 0))), new Vector3f(0.22f, 0.15f, 0.13f),
                    q.mult(new Quaternion().fromAngles(0, 0, -0.6f)), 0.9f, 0, 3, 4, face);
            for (int leg = 0; leg < 4; leg++) {
                Vector3f hip = o.add(q.mult(new Vector3f(leg < 2 ? 0.38f : -0.38f, 0.5f, leg % 2 == 0 ? 0.2f : -0.2f)));
                Shapes.rod(mb, hip.add(0, -0.6f, 0), hip, 0.045f, 0.06f, 5, face);
            }
        }
        add("Sheep", mb, plain);
    }
}
