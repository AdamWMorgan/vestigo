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

import java.util.ArrayList;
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
    /** The part of that which changes with the years, made afresh each season. */
    private final Node changing = new Node("Changing");

    private record Stone(Vector3f at, Vector3f half, Quaternion turn, float roundness, float rough, int seed, Tint tint,
                         int course, float standing, float yaw) {
    }

    private record Hedge(Geometry plant, float scale, float tall) {
    }

    /** Every stone of the field wall as it was at first, one list for each stretch, with the tumble at its foot. */
    private final List<List<Stone>> stones = new ArrayList<>();
    private final List<Hedge> hedges = new ArrayList<>();
    private final List<float[]> bushes = new ArrayList<>();
    private final float[] turned = new float[TREES.length];
    private TreeFactory flora;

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
        this.flora = flora;
        recent.attachChild(changing);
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

    /** x, z and size of every bush in the meadow. They grow where they always did. */
    List<float[]> bushes() {
        return bushes;
    }

    /** Puts up everything the years have changed, as it is this season. */
    void age(Years years) {
        changing.detachAllChildren();
        obstacles.clearNew();
        fieldWall(years);
        gate(years.gate());
        years.trees().forEach(this::tree);
        float wild = years.overgrown();
        for (Hedge h : hedges) { // taller, and broad enough to close every gap
            h.plant.setLocalScale(h.scale * (1 + 0.10f * wild), h.scale * (1 + (0.12f + 0.30f * h.tall) * wild), h.scale * (1 + 0.55f * wild));
        }
    }

    private void change(String name, MeshBuilder mb, Material m) {
        changing.attachChild(geometry(name, mb, m));
    }

    private void tree(Years.Tree t) {
        Vector3f foot = on(t.x(), t.z(), 0);
        int i = t.kind();
        float full = t.scale() * 1.12f;
        float yaw = t.first() ? turned[i] : t.yaw();
        switch (t.stage()) {
            case ALIVE -> {
                if (t.size() < 0.42f) {
                    if (t.first()) {
                        stump(t, foot);
                    }
                    changing.attachChild(flora.young(t.first(), foot, yaw, 0.55f + 2.0f * t.size()));
                } else {
                    changing.attachChild(flora.tree(i, foot, yaw, full * t.size()));
                }
                if (!t.first()) { // the others stand in a post that was always there, and so do those in the bushes
                    float trunk = 0.08f + 0.34f * t.scale() * t.size();
                    if (!obstacles.blockedFromTheStart(t.x(), t.z(), 0)) {
                        obstacles.post(t.x(), t.z(), trunk);
                    }
                }
            }
            case DEAD -> changing.attachChild(flora.bare(i, foot, yaw, full));
            case LYING -> lying(t, foot, full);
            case SAWN -> {
                stump(t, foot);
                sawn(t, foot);
            }
            case STUMP -> stump(t, foot);
        }
    }

    /** Roots in the air, and the whole length of it in the grass. The leaves last until the first winter. */
    private void lying(Years.Tree t, Vector3f foot, float full) {
        Vector3f way = Shapes.yaw(t.yaw()).mult(Vector3f.UNIT_X);
        Vector3f far = on(foot.x + way.x * 3.2f * full, foot.z + way.z * 3.2f * full, 0);
        float rise = FastMath.atan2(far.y - foot.y, 3.2f * full);
        Vector3f at = foot.add(way.mult(0.35f)).addLocal(0, 0.30f * full, 0);
        Node tree = t.since() == 0 ? flora.tree(t.kind(), at, 0, full) : flora.bare(t.kind(), at, 0, full);
        tree.setName("Fallen tree");
        // Up becomes along: first over onto its side, then round to the way it fell.
        tree.setLocalRotation(Shapes.yaw(t.yaw()).mult(new Quaternion().fromAngleAxis(rise - FastMath.HALF_PI + 0.05f, Vector3f.UNIT_Z)));
        changing.attachChild(tree);
        // From two steps beyond the roots: nearer than that somebody may still want to dig.
        obstacles.bar(new Vector2f(foot.x + way.x * 1.7f, foot.z + way.z * 1.7f), new Vector2f(far.x, far.z), 0.40f * full);
        Vector3f crown = foot.add(way.mult(4.0f * full));
        obstacles.post(crown.x, crown.z, 1.1f * full);
    }

    private void stump(Years.Tree t, Vector3f foot) {
        MeshBuilder mb = new MeshBuilder();
        int age = t.stage() == Years.Stage.ALIVE ? 9 : t.since();
        Tint bark = Tint.hex(0x4A3928);
        Tint cut = Tint.hex(0xD8B27A).mix(Tint.hex(0x7C7464), Math.min(1, age / 3f));
        float r = 0.36f * t.scale();
        float high = 0.34f;
        Shapes.tube(mb, List.of(foot.add(0, -0.25f, 0), foot.add(0, 0.05f, 0), foot.add(0.01f, high, 0)),
                new float[] {r * 1.5f, r * 1.22f, r}, 11, 1, bark, Tint.hex(0x6A563E));
        Shapes.tube(mb, List.of(foot.add(0.01f, high - 0.02f, 0), foot.add(0.01f, high + 0.012f, 0)), new float[] {r * 0.93f, r * 0.90f}, 11, 1, cut, cut);
        Shapes.tube(mb, List.of(foot.add(0.03f, high, 0.02f), foot.add(0.03f, high + 0.016f, 0.02f)), new float[] {r * 0.45f, r * 0.42f}, 9, 1,
                cut.scale(0.84f), cut.scale(0.84f));
        for (int k = 0; k < 5; k++) {
            float a = t.yaw() + FastMath.TWO_PI * k / 5;
            Vector3f out = new Vector3f(FastMath.cos(a), 0, FastMath.sin(a));
            Shapes.tube(mb, List.of(foot.add(out.mult(r * 0.7f)).addLocal(0, 0.14f, 0), foot.add(out.mult(r * 1.7f)).addLocal(0, 0.02f, 0),
                    foot.add(out.mult(r * 2.3f)).addLocal(0, -0.12f, 0)), new float[] {r * 0.42f, r * 0.30f, 0.04f}, 6, 1, bark, bark);
        }
        change("Stump", mb, mossy);
    }

    /** Rounds of the trunk, stacked against the stump and never further out than its roots were. */
    private void sawn(Years.Tree t, Vector3f foot) {
        MeshBuilder mb = new MeshBuilder();
        Quaternion q = Shapes.yaw(t.yaw());
        Tint bark = Tint.hex(0x5A4631);
        Tint fresh = Tint.hex(0xDDBB84).mix(Tint.hex(0x9A8B70), t.since() * 0.6f);
        float r = 0.115f * t.scale();
        float[][] rounds = {{-1, 0}, {0, 0}, {1, 0}, {-0.5f, 1}, {0.5f, 1}}; // a small pile, two on three
        for (int side = -1; side <= 1; side += 2) {
            for (int k = 0; k < rounds.length; k++) {
                Vector3f mid = q.mult(new Vector3f(rounds[k][0] * r * 2.02f, 0, side * 0.66f)).addLocal(foot);
                mid.y = on(mid.x, mid.z, 0).y + r * (0.85f + 1.75f * rounds[k][1]);
                Vector3f half = q.mult(new Vector3f(0, 0, 0.15f + 0.012f * (k % 3)));
                Shapes.tube(mb, List.of(mid.subtract(half), mid.add(half)), new float[] {r, r * 0.97f}, 9, 1, bark, bark.scale(1.1f));
                for (int end = -1; end <= 1; end += 2) {
                    Vector3f face = mid.add(half.mult(end * 1.004f));
                    Shapes.tube(mb, List.of(face.subtract(half.mult(end * 0.05f)), face.add(half.mult(end * 0.03f))),
                            new float[] {r * 0.88f, r * 0.86f}, 9, 1, fresh, fresh);
                }
            }
        }
        change("Logs", mb, plain);
    }

    /**
     * Everything that goes when the present slips away: walls, fence and hedges, but also the stones that hint at
     * something older, which would only tell tales. What is left is water, scrub and open ground.
     */
    Node recent() {
        return recent;
    }

    private void add(String name, MeshBuilder mb, Material m) {
        recent.attachChild(geometry(name, mb, m));
    }

    private static Geometry geometry(String name, MeshBuilder mb, Material m) {
        Geometry g = new Geometry(name, mb.build());
        g.setMaterial(m);
        g.setShadowMode(RenderQueue.ShadowMode.CastAndReceive);
        return g;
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

    /** The top courses go first, and some of what falls is still lying at the foot. */
    private void fieldWall(Years years) {
        for (List<Stone> stretch : stones) {
            MeshBuilder mb = new MeshBuilder();
            int n = 0;
            for (Stone s : stretch) {
                n++;
                Vector3f at = s.at;
                Quaternion turn = s.turn;
                if (s.course > 1 && s.course > Math.max(1.3f, s.standing - years.sunk(at.x, at.z))) {
                    float luck = Noise.hash(n, Math.round(at.x * 10), 971);
                    if (luck > 0.45f) {
                        continue; // carried off, for a gatepost or a garden
                    }
                    float side = (luck > 0.22f ? 1 : -1) * (0.52f + 0.9f * (luck > 0.22f ? luck - 0.22f : luck));
                    at = on(at.x + FastMath.sin(s.yaw) * side, at.z + FastMath.cos(s.yaw) * side, s.half.y * 0.35f);
                    turn = Shapes.yaw(luck * 40).mult(new Quaternion().fromAngles(luck * 0.9f, 0, 0.35f - luck));
                }
                Shapes.rock(mb, at, s.half, turn, s.roundness, s.rough, 2, s.seed, s.tint);
            }
            change("Field wall", mb, mossy);
        }
    }

    private void fieldWall() {
        for (Vector2f[] run : Valley.WALL) {
            for (int s = 0; s + 1 < run.length; s++) {
                List<Stone> stretch = new ArrayList<>();
                stones.add(stretch);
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
                        stretch.add(new Stone(c, new Vector3f(w * 0.53f, h, 0.29f - course * 0.022f), rot,
                                0.42f, 0.035f, rnd.nextInt(500), stone(), course, standing, yaw));
                    }
                }
                for (int k = 0; k < length / 2.6f; k++) { // tumble at the foot
                    float t = rnd.nextFloat();
                    float side = (rnd.nextBoolean() ? 1 : -1) * (0.55f + 0.7f * rnd.nextFloat());
                    float x = a.x + (b.x - a.x) * t + FastMath.sin(yaw) * side;
                    float z = a.y + (b.y - a.y) * t + FastMath.cos(yaw) * side;
                    float s0 = 0.10f + 0.12f * rnd.nextFloat();
                    stretch.add(new Stone(on(x, z, s0 * 0.3f), new Vector3f(s0 * 1.4f, s0 * 0.8f, s0),
                            Shapes.yaw(rnd.nextFloat() * 6), 0.55f, 0.05f, rnd.nextInt(500), stone(), 0, 9, yaw));
                }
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
        add("Fence", mb, plain);
    }

    /** The farm gate: five bars of old oak at first, then whatever the farmer hangs there next. */
    private void gate(Years.Gate gate) {
        MeshBuilder mb = new MeshBuilder();
        Vector3f hinge = on(-9.1f, 61, 0);
        Vector3f latch = on(-4.9f, 61, 0);
        float worn = Math.min(1, gate.age() / 9f);
        boolean steel = gate.make() == 2;
        Tint old = Tint.hex(0x9B8A6C);
        Tint bars = gate.make() == 0 ? old : steel ? Tint.hex(0xC3C8C8).mix(Tint.hex(0x959488), worn) : Tint.hex(0xD9AE72).mix(old, worn);
        Tint posts = gate.make() == 0 ? WOOD.scale(0.7f) : Tint.hex(0xB98F5C).mix(WOOD.scale(0.7f), worn);
        Shapes.rod(mb, hinge.add(0, -0.2f, 0), hinge.add(0, 1.5f, 0), 0.11f, 0.10f, 8, posts);
        Shapes.rod(mb, latch.add(0, -0.2f, 0), latch.add(0, 1.5f, 0), 0.11f, 0.10f, 8, posts);
        float drop = gate.tired() ? 0.11f : 0; // hanging off its top hinge by the end
        Vector3f h0 = hinge.add(0.2f, 0.2f, 0);
        Vector3f l0 = latch.add(-0.2f, 0.2f - drop, 0);
        float thick = steel ? 0.024f : 0.032f;
        int sides = steel ? 9 : 5;
        for (int bar = 0; bar < 5; bar++) {
            float y = bar * 0.235f;
            Vector3f end = l0.add(0, y, 0);
            if (gate.tired() && bar == 1) { // one has come away and rests in the grass
                end = new Vector3f().interpolateLocal(h0, l0, 0.72f).addLocal(0, -0.16f, 0.05f);
            }
            Shapes.rod(mb, h0.add(0, y, 0), end, thick, thick, sides, bars);
        }
        Shapes.rod(mb, h0, h0.add(0, 1.02f, 0), 0.042f, 0.042f, sides, bars);
        Shapes.rod(mb, l0, l0.add(0, 1.0f, 0), 0.042f, 0.042f, sides, bars);
        Vector3f mid = new Vector3f().interpolateLocal(h0, l0, 0.5f);
        switch (gate.make()) {
            case 0, 3 -> Shapes.rod(mb, h0.add(0, 0, 0.04f), l0.add(0, 0.95f, 0.04f), 0.03f, 0.03f, 5, bars);
            case 1 -> { // two braces meeting at the top, and a post between them
                Shapes.rod(mb, h0.add(0, 0, 0.04f), mid.add(0, 0.94f, 0.04f), 0.03f, 0.03f, 5, bars);
                Shapes.rod(mb, l0.add(0, 0, 0.04f), mid.add(0, 0.94f, 0.04f), 0.03f, 0.03f, 5, bars);
                Shapes.rod(mb, mid, mid.add(0, 0.94f, 0), 0.032f, 0.032f, 5, bars);
            }
            default -> {
                for (float t : new float[] {0.33f, 0.67f}) {
                    Vector3f up = new Vector3f().interpolateLocal(h0, l0, t);
                    Shapes.rod(mb, up, up.add(0, 0.94f, 0), 0.022f, 0.022f, sides, bars);
                }
            }
        }
        change("Gate", mb, plain);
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
            turned[i] = rnd.nextFloat() * 6;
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
                bushes.add(new float[] {x, z, s});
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
            Geometry plant = flora.hedge(rnd.nextInt(3), on(x, z, -0.15f), rot, 1.05f + 0.35f * rnd.nextFloat());
            recent.attachChild(plant);
            hedges.add(new Hedge(plant, plant.getLocalScale().x, Noise.hash(Math.round(x * 7), Math.round(z * 7), 977)));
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
