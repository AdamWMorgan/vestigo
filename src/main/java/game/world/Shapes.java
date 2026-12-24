package game.world;

import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;

import java.util.List;
import java.util.Random;

/** Composable organic primitives written into a {@link MeshBuilder}. */
public final class Shapes {
    private static final Vector3f[] FACE_N = {
        new Vector3f(1, 0, 0), new Vector3f(-1, 0, 0), new Vector3f(0, 1, 0),
        new Vector3f(0, -1, 0), new Vector3f(0, 0, 1), new Vector3f(0, 0, -1)};
    private static final Vector3f[] FACE_U = {
        new Vector3f(0, 1, 0), new Vector3f(0, 0, 1), new Vector3f(0, 0, 1),
        new Vector3f(1, 0, 0), new Vector3f(1, 0, 0), new Vector3f(0, 1, 0)};

    private Shapes() {
    }

    /**
     * A lumpy rounded box: roundness 0 is a crisp block, 1 a ball. Used for wall stones,
     * mud clods, sheep and tree hearts alike.
     */
    public static void rock(MeshBuilder mb, Vector3f centre, Vector3f half, Quaternion rot,
                            float roundness, float rough, int detail, int seed, Tint tint) {
        Vector3f p = new Vector3f();
        Vector3f n = new Vector3f();
        for (int f = 0; f < 6; f++) {
            Vector3f fn = FACE_N[f];
            Vector3f fu = FACE_U[f];
            Vector3f fv = fn.cross(fu);
            int[][] grid = new int[detail + 1][detail + 1];
            for (int i = 0; i <= detail; i++) {
                for (int j = 0; j <= detail; j++) {
                    float a = 2f * i / detail - 1;
                    float b = 2f * j / detail - 1;
                    Vector3f cube = fn.add(fu.mult(a)).addLocal(fv.mult(b));
                    Vector3f ball = cube.normalize();
                    p.interpolateLocal(cube, ball.mult(1 + 0.12f * (1 - roundness)), roundness);
                    float lump = FastMath.sin(cube.x * 2.1f + seed) * FastMath.cos(cube.y * 1.7f + seed * 1.3f)
                            + FastMath.sin(cube.z * 2.6f + seed * 0.7f) * 0.7f
                            + FastMath.sin((cube.x + cube.y - cube.z) * 4.1f + seed * 2.1f) * 0.35f;
                    p.multLocal(1 + lump * rough);
                    n.interpolateLocal(fn, ball, 0.35f + 0.65f * roundness);
                    n.set(n.x / half.x, n.y / half.y, n.z / half.z).normalizeLocal();
                    p.multLocal(half);
                    Vector3f wp = rot.mult(p).addLocal(centre);
                    Vector3f wn = rot.mult(n);
                    grid[i][j] = mb.vertex(wp, wn, tint.scale(1 + lump * 0.05f), 1, 0, 0);
                }
            }
            for (int i = 0; i < detail; i++) {
                for (int j = 0; j < detail; j++) {
                    mb.quad(grid[i][j], grid[i + 1][j], grid[i + 1][j + 1], grid[i][j + 1]);
                }
            }
        }
    }

    /** Crisp flat-shaded box. */
    public static void box(MeshBuilder mb, Vector3f centre, Vector3f half, Quaternion rot, Tint tint) {
        for (int f = 0; f < 6; f++) {
            Vector3f fn = FACE_N[f];
            Vector3f fu = FACE_U[f];
            Vector3f fv = fn.cross(fu);
            int[] c = new int[4];
            for (int k = 0; k < 4; k++) {
                float a = k == 1 || k == 2 ? 1 : -1;
                float b = k >= 2 ? 1 : -1;
                Vector3f p = fn.add(fu.mult(a)).addLocal(fv.mult(b)).multLocal(half);
                c[k] = mb.vertex(rot.mult(p).addLocal(centre), rot.mult(fn), tint, 1, 0, 0);
            }
            mb.quad(c[0], c[1], c[2], c[3]);
        }
    }

    /** A smooth tube swept along points, optionally flattened (squash &lt; 1) across its second axis. */
    public static void tube(MeshBuilder mb, List<Vector3f> path, float[] radii, int sides,
                            float squash, Tint from, Tint to) {
        int rings = path.size();
        int[][] ring = new int[rings][sides + 1];
        Vector3f axisA = null;
        for (int k = 0; k < rings; k++) {
            Vector3f t = path.get(Math.min(k + 1, rings - 1))
                    .subtract(path.get(Math.max(k - 1, 0))).normalizeLocal();
            if (axisA == null) {
                Vector3f ref = Math.abs(t.y) < 0.9f ? Vector3f.UNIT_Y : Vector3f.UNIT_X;
                axisA = ref.cross(t).normalizeLocal();
            } else {
                axisA = axisA.subtract(t.mult(axisA.dot(t))).normalizeLocal();
            }
            Vector3f axisB = t.cross(axisA);
            Tint tint = from.mix(to, k / (float) Math.max(1, rings - 1));
            for (int s = 0; s <= sides; s++) {
                float a = FastMath.TWO_PI * s / sides;
                float ca = FastMath.cos(a);
                float sa = FastMath.sin(a);
                Vector3f offset = axisA.mult(ca).addLocal(axisB.mult(sa * squash)).multLocal(radii[k]);
                Vector3f normal = axisA.mult(ca * squash).addLocal(axisB.mult(sa)).normalizeLocal();
                ring[k][s] = mb.vertex(path.get(k).add(offset), normal, tint, 1, 0, 0);
            }
        }
        for (int k = 0; k + 1 < rings; k++) {
            for (int s = 0; s < sides; s++) {
                mb.quad(ring[k][s], ring[k][s + 1], ring[k + 1][s + 1], ring[k + 1][s]);
            }
        }
        cap(mb, path.get(0), path.get(0).subtract(path.get(1)).normalizeLocal(), ring[0], true, from);
        cap(mb, path.get(rings - 1), path.get(rings - 1).subtract(path.get(rings - 2)).normalizeLocal(),
                ring[rings - 1], false, to);
    }

    private static void cap(MeshBuilder mb, Vector3f centre, Vector3f normal, int[] ring, boolean flip, Tint t) {
        // The rim is shared with the tube wall, which softens the edge like worn metal or wood.
        int c = mb.vertex(centre, normal, t, 1, 0, 0);
        for (int s = 0; s + 1 < ring.length; s++) {
            if (flip) {
                mb.tri(c, ring[s + 1], ring[s]);
            } else {
                mb.tri(c, ring[s], ring[s + 1]);
            }
        }
    }

    public static void rod(MeshBuilder mb, Vector3f a, Vector3f b, float ra, float rb, int sides, Tint t) {
        tube(mb, List.of(a, b), new float[] {ra, rb}, sides, 1, t, t);
    }

    /**
     * Fluffy foliage: loose leaf-cards over an ellipsoid whose normals follow the overall
     * volume, so a cloud of tiny quads shades like one soft painted mass.
     */
    public static void leaves(MeshBuilder mb, Vector3f centre, Vector3f radii, Vector3f volumeCentre,
                              float volumeHeight, int count, float leaf, Tint dark, Tint light,
                              float sway, Random rnd) {
        for (int i = 0; i < count; i++) {
            Vector3f dir = randomUnit(rnd);
            float shell = 0.72f + 0.34f * rnd.nextFloat();
            Vector3f p = dir.mult(shell).multLocal(radii).addLocal(centre);
            Vector3f n = p.subtract(volumeCentre).normalizeLocal()
                    .addLocal(dir.mult(0.9f)).addLocal(0, 0.25f, 0).normalizeLocal();
            Vector3f face = dir.add(randomUnit(rnd).multLocal(0.75f)).normalizeLocal();
            Vector3f u = face.cross(randomUnit(rnd)).normalizeLocal();
            Vector3f v = face.cross(u);
            float s = leaf * (0.6f + 0.7f * rnd.nextFloat());
            float up = FastMath.clamp((p.y - volumeCentre.y) / volumeHeight + 0.5f, 0, 1);
            Tint t = dark.mix(light, FastMath.clamp(up * 0.75f + dir.y * 0.18f + rnd.nextFloat() * 0.3f - 0.05f, 0, 1));
            float phase = rnd.nextFloat();
            int a = mb.vertex(p.subtract(u.mult(s)), n, t.scale(0.9f), 1, sway, phase);
            int b = mb.vertex(p.subtract(v.mult(s * 0.55f)), n, t, 1, sway, phase);
            int c = mb.vertex(p.add(u.mult(s)), n, t.scale(1.08f), 1, sway, phase);
            int d = mb.vertex(p.add(v.mult(s * 0.55f)), n, t, 1, sway, phase);
            mb.quad(a, b, c, d);
        }
    }

    public static Vector3f randomUnit(Random rnd) {
        float z = 2 * rnd.nextFloat() - 1;
        float a = FastMath.TWO_PI * rnd.nextFloat();
        float r = FastMath.sqrt(Math.max(0, 1 - z * z));
        return new Vector3f(r * FastMath.cos(a), z, r * FastMath.sin(a));
    }

    public static Quaternion yaw(float radians) {
        return new Quaternion().fromAngleAxis(radians, Vector3f.UNIT_Y);
    }
}
