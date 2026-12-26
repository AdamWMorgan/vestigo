package game.world;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.control.AbstractControl;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.ViewPort;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Opens muddy craters in the turf, heaps the spoil beside them, and puts it all back again. */
public final class Excavations {
    private static final Tint WET = Tint.hex(0x33210F);
    private static final Tint MUD = Tint.hex(0x644427);
    private static final Tint OCHRE = Tint.hex(0x8A6138);

    private final Heightfield ground;
    private final DigMap digs;
    private final Material earth;
    private final Mesh clod;
    private final Node node = new Node("Excavations");
    private final Random rnd = new Random();
    /** Every finished hole in the order it was dug, refilled or not. */
    private final List<Pit> dug = new ArrayList<>();
    private Runnable refillListener = () -> { };
    private final DirtSpray spray;

    Excavations(AssetManager am, Heightfield ground, DigMap digs) {
        this.ground = ground;
        this.digs = digs;
        this.earth = Materials.painterly(am);
        MeshBuilder mb = new MeshBuilder();
        Shapes.rock(mb, Vector3f.ZERO, new Vector3f(1, 0.8f, 0.9f), Quaternion.IDENTITY, 0.6f, 0.09f, 2, 3, MUD);
        this.clod = mb.build();
        this.spray = new DirtSpray(am, node);
    }

    Node node() {
        return node;
    }

    Material earth() {
        return earth;
    }

    /** A hole being dug. Call {@link #deepen} with rising progress; at 1 it is finished and can be refilled. */
    public final class Pit {
        private final float x;
        private final float z;
        private final float radius;
        private final int seed;
        private final float spoilAngle;
        private Geometry crater;
        private boolean refilled;

        private Pit(float x, float z, float radius, float spoilAngle, int seed) {
            this.x = x;
            this.z = z;
            this.radius = radius;
            this.spoilAngle = spoilAngle;
            this.seed = seed;
        }

        public void deepen(float progress) {
            float r = radius * (0.55f + 0.45f * progress);
            digs.open(x, z, r);
            shape(bowl(r, 0.10f + 0.18f * progress, progress));
            if (progress >= 1) {
                dug.add(this);
            }
        }

        /** Spoil goes back in: the floor rises to the brim while the heap beside it dwindles. */
        public void fill(float progress) {
            shape(bowl(radius, 0.28f - 0.26f * progress, Math.max(0.04f, 1 - progress)));
        }

        /** Lays the turf back over the filled hole; only a scuffed patch remains. */
        public void close() {
            layTurf();
            refillListener.run();
        }

        private void layTurf() {
            digs.patch(x, z, radius);
            crater.removeFromParent();
            refilled = true;
        }

        private void shape(Mesh mesh) {
            if (crater != null) {
                crater.removeFromParent();
            }
            crater = new Geometry("Crater", mesh);
            crater.setMaterial(earth);
            crater.setShadowMode(RenderQueue.ShadowMode.Receive);
            node.attachChild(crater);
        }

        public float x() {
            return x;
        }

        public float z() {
            return z;
        }

        public float radius() {
            return radius;
        }

        public float spoilAngle() {
            return spoilAngle;
        }

        /** Picks this hole's own lumps and crumbs. */
        public int shape() {
            return seed;
        }

        public boolean isRefilled() {
            return refilled;
        }

        public Vector3f mouth() {
            return new Vector3f(x, ground.height(x, z), z);
        }

        private Mesh bowl(float r, float depth, float progress) {
            MeshBuilder mb = new MeshBuilder();
            int rings = 14;
            int sides = 40;
            float outer = r * 1.32f;
            int[][] v = new int[rings + 1][sides + 1];
            Vector3f[][] p = new Vector3f[rings + 1][sides + 1];
            for (int k = 0; k <= rings; k++) {
                for (int s = 0; s <= sides; s++) {
                    float a = FastMath.TWO_PI * (s % sides) / sides;
                    float ragged = 1 + 0.16f * (Noise.value(s % sides * 0.55f, 0.5f, seed) - 0.5f) * k / rings;
                    float rr = outer * k / rings * ragged;
                    float px = x + FastMath.cos(a) * rr;
                    float pz = z + FastMath.sin(a) * rr;
                    float q = rr / r;
                    float lump = Noise.value(px * 13, pz * 13, seed) - 0.5f;
                    float crumb = Noise.value(px * 41, pz * 41, seed + 3) - 0.5f;
                    float profile = q < 1
                            ? -depth * (1 - q * q * q) + 0.012f * q
                            : 0.012f - 0.05f * Noise.smooth(1.02f, 1.28f, q);
                    float y = ground.height(px, pz) + profile + lump * 0.05f + crumb * 0.026f;
                    p[k][s] = new Vector3f(px, y, pz);
                }
            }
            for (int k = 0; k <= rings; k++) {
                for (int s = 0; s <= sides; s++) {
                    Vector3f along = p[k][(s + 1) % sides].subtract(p[k][(s + sides - 1) % sides]);
                    Vector3f outward = p[Math.min(k + 1, rings)][s].subtract(p[Math.max(k - 1, 0)][s]);
                    Vector3f n = k == 0 ? new Vector3f(0, 1, 0) : along.cross(outward).normalizeLocal();
                    float q = outer * k / rings / r;
                    float speck = Noise.value(p[k][s].x * 23, p[k][s].z * 23, seed + 9);
                    Tint t = WET.mix(MUD, Noise.smooth(0.35f, 1.05f, q)).mix(OCHRE, speck * 0.45f * Noise.smooth(0.5f, 1, q));
                    v[k][s] = mb.vertex(p[k][s], n, t, 1, 0, 0);
                }
            }
            for (int k = 0; k < rings; k++) {
                for (int s = 0; s < sides; s++) {
                    mb.quad(v[k][s], v[k][s + 1], v[k + 1][s + 1], v[k + 1][s]);
                }
            }
            // Spoil heap on the far side of the hole.
            float heap = radius * 0.62f * progress;
            float hx = x + FastMath.cos(spoilAngle) * radius * 1.75f;
            float hz = z + FastMath.sin(spoilAngle) * radius * 1.75f;
            Random clods = new Random(seed);
            Shapes.rock(mb, new Vector3f(hx, ground.height(hx, hz) - heap * 0.05f, hz),
                    new Vector3f(heap * 1.25f, heap * 0.52f, heap), Shapes.yaw(-spoilAngle + 1.57f), 1, 0.07f, 6, seed, MUD);
            for (int i = 0; i < 15 * progress; i++) {
                float a = clods.nextFloat() * FastMath.TWO_PI;
                float d = heap * (0.6f + 0.95f * clods.nextFloat());
                float s = 0.022f + 0.045f * clods.nextFloat();
                float cx = hx + FastMath.cos(a) * d;
                float cz = hz + FastMath.sin(a) * d;
                float y = ground.height(cx, cz) + heap * 0.36f * Math.max(0, 1 - d / heap * 0.75f);
                Shapes.rock(mb, new Vector3f(cx, y, cz), new Vector3f(s, s * 0.8f, s * 0.9f),
                        Shapes.yaw(a), 0.6f, 0.08f, 2, i, MUD.mix(OCHRE, clods.nextFloat()));
            }
            return mb.build();
        }
    }

    /** @param away horizontal direction the spoil is thrown, usually away from the digger */
    public Pit open(float x, float z, float radius, Vector3f away) {
        float angle = FastMath.atan2(away.z, away.x) + (rnd.nextFloat() - 0.5f) * 0.9f;
        float heap = radius * 1.75f;
        if (digs.trenchDistance(x + FastMath.cos(angle) * heap, z + FastMath.sin(angle) * heap) < 0.4f) {
            angle += FastMath.PI; // not into the trench
        }
        return new Pit(x, z, radius, angle, rnd.nextInt(1000));
    }

    /** Puts back any open holes a new trench would run into, spoil heaps and all. */
    void clearFor(TrenchSite trench) {
        for (Pit pit : dug) {
            if (!pit.refilled && trench.distance(pit.x, pit.z) < 1.3f) {
                pit.layTurf();
            }
        }
    }

    /** By next spring nobody could tell where the holes were. */
    void heal() {
        for (Pit pit : dug) {
            if (pit.crater != null) {
                pit.crater.removeFromParent();
            }
        }
        dug.clear();
        digs.heal();
    }

    /** Puts back a hole from an earlier visit exactly as it was left. */
    public void restore(float x, float z, float radius, float spoilAngle, int shape, boolean refilled) {
        Pit pit = new Pit(x, z, radius, spoilAngle, shape);
        if (refilled) {
            pit.refilled = true;
            digs.patch(x, z, radius);
            dug.add(pit);
        } else {
            pit.deepen(1);
        }
    }

    public List<Pit> dug() {
        return List.copyOf(dug);
    }

    public void onRefill(Runnable listener) {
        refillListener = listener;
    }

    /** The finished, still open hole at this spot on the ground, or null. */
    public Pit openPitAt(float x, float z) {
        for (Pit pit : dug) {
            if (!pit.refilled && FastMath.sqr(pit.x - x) + FastMath.sqr(pit.z - z) < FastMath.sqr(pit.radius + 0.22f)) {
                return pit;
            }
        }
        return null;
    }

    /** A soft puff as a palm lands on the turf. */
    public void puff(Vector3f at) {
        spray.pat(at.add(0, 0.03f, 0));
    }

    /** One spadeful of flying earth: a few tumbling clods inside a spray of crumbs and torn grass. */
    public void burst(float x, float z, boolean firstCut) {
        Vector3f from = new Vector3f(x, ground.height(x, z), z);
        spray.dig(from.add(0, 0.05f, 0), firstCut);
        for (int i = 0; i < 10; i++) {
            Geometry g = new Geometry("Clod", clod);
            g.setMaterial(earth);
            g.setLocalScale(0.012f + 0.034f * rnd.nextFloat() * rnd.nextFloat() + 0.006f);
            g.setLocalTranslation(from.add((rnd.nextFloat() - 0.5f) * 0.3f, 0.02f, (rnd.nextFloat() - 0.5f) * 0.3f));
            float a = rnd.nextFloat() * FastMath.TWO_PI;
            float out = 0.4f + 1.1f * rnd.nextFloat();
            g.addControl(new Flung(new Vector3f(FastMath.cos(a) * out, 1.5f + 1.7f * rnd.nextFloat(), FastMath.sin(a) * out)));
            g.setShadowMode(RenderQueue.ShadowMode.Cast);
            node.attachChild(g);
        }
    }

    private final class Flung extends AbstractControl {
        private final Vector3f velocity;
        private final float spin = 4 + 9 * rnd.nextFloat();
        private float age;

        private Flung(Vector3f velocity) {
            this.velocity = velocity;
        }

        @Override
        protected void controlUpdate(float tpf) {
            age += tpf;
            velocity.y -= 9.8f * tpf;
            Vector3f p = spatial.getLocalTranslation().add(velocity.mult(tpf));
            float floor = ground.height(p.x, p.z) + 0.01f;
            if (p.y < floor) {
                p.y = floor;
                velocity.zero();
            } else {
                spatial.rotate(spin * tpf, spin * 0.7f * tpf, 0);
            }
            spatial.setLocalTranslation(p);
            if (age > 2.6f) {
                spatial.removeFromParent();
            }
        }

        @Override
        protected void controlRender(RenderManager rm, ViewPort vp) {
        }
    }
}
