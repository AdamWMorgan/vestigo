package game.bench;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Mesh;
import com.jme3.scene.VertexBuffer;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture3D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * How much soil is left, as a small cube of voxels around the find in its own unit space. Being
 * a volume it needs no texture coordinates, so any model can be brushed clean.
 */
final class DirtMask {
    private static final int N = 64;
    static final float SPAN = 1.24f;
    private static final float CELL = SPAN / N;
    private static final float THIN = 2.2f; // depth counts this much extra, so brushing a coin's face spares its back
    private static final int SAMPLES = 1600;

    private final float[] soil = new float[N * N * N];
    private final ByteBuffer bytes = BufferUtils.createByteBuffer(soil.length);
    private final Image image;
    private final Texture3D texture;
    private final Vector3f[] skin;
    private final Random rnd = new Random(11);
    private boolean stale = true;

    DirtMask(Mesh coat) {
        java.util.Arrays.fill(soil, 1);
        ArrayList<ByteBuffer> data = new ArrayList<>(List.of(bytes));
        image = new Image(Image.Format.Luminance8, N, N, N, data, ColorSpace.Linear);
        texture = new Texture3D(image);
        texture.setMinFilter(Texture.MinFilter.BilinearNoMipMaps);
        texture.setMagFilter(Texture.MagFilter.Bilinear);
        texture.setWrap(Texture.WrapMode.EdgeClamp);
        skin = reachableSkin(coat);
        flush();
    }

    Texture3D texture() {
        return texture;
    }

    /** Even scatter of points over the surface a brush can get at. */
    Vector3f[] skin() {
        return skin;
    }

    /** One dab of the brush. Everything is in the find's unit space. */
    void brush(Vector3f at, Vector3f normal, float radius, float strength) {
        int reach = (int) Math.ceil(radius / CELL);
        int ci = cell(at.x);
        int cj = cell(at.y);
        int ck = cell(at.z);
        for (int k = Math.max(0, ck - reach); k <= Math.min(N - 1, ck + reach); k++) {
            for (int j = Math.max(0, cj - reach); j <= Math.min(N - 1, cj + reach); j++) {
                for (int i = Math.max(0, ci - reach); i <= Math.min(N - 1, ci + reach); i++) {
                    float dx = centre(i) - at.x;
                    float dy = centre(j) - at.y;
                    float dz = centre(k) - at.z;
                    float depth = dx * normal.x + dy * normal.y + dz * normal.z;
                    float e2 = (dx * dx + dy * dy + dz * dz + depth * depth * (THIN * THIN - 1)) / (radius * radius);
                    if (e2 < 1) {
                        int cell = (k * N + j) * N + i;
                        soil[cell] = Math.max(0, soil[cell] - strength * (1 - e2));
                    }
                }
            }
        }
        stale = true;
    }

    /** Loosens everything that is left, everywhere. */
    void shake(float amount) {
        for (int i = 0; i < soil.length; i++) {
            soil[i] = Math.max(0, soil[i] - amount);
        }
        stale = true;
    }

    /** Sends changes to the graphics card; call once a frame. */
    void flush() {
        if (!stale) {
            return;
        }
        stale = false;
        bytes.clear();
        for (float s : soil) {
            bytes.put((byte) Math.round(s * 255));
        }
        bytes.flip();
        image.setUpdateNeeded();
    }

    boolean isDirty(Vector3f p) {
        return soil[(cell(p.z) * N + cell(p.y)) * N + cell(p.x)] >= 0.5f;
    }

    /** Share of the reachable surface that is bare, 0..1. */
    float cleaned() {
        int bare = 0;
        for (Vector3f p : skin) {
            bare += isDirty(p) ? 0 : 1;
        }
        return bare / (float) skin.length;
    }

    /** Some spot that is still dirty, or null if a few tries find none. */
    Vector3f dirtySpot() {
        for (int i = 0; i < 40; i++) {
            Vector3f p = skin[rnd.nextInt(skin.length)];
            if (isDirty(p)) {
                return p;
            }
        }
        return null;
    }

    private static int cell(float v) {
        return Math.max(0, Math.min(N - 1, (int) ((v / SPAN + 0.5f) * N)));
    }

    private static float centre(int i) {
        return ((i + 0.5f) / N - 0.5f) * SPAN;
    }

    // --- which parts of the surface count ----------------------------------------------

    /**
     * Models are often built from overlapping parts whose buried faces no brush could ever
     * touch. Those must not hold the percentage back, so points only count if some straight
     * line leads from them to the open air.
     */
    private static Vector3f[] reachableSkin(Mesh coat) {
        FloatBuffer pos = coat.getFloatBuffer(VertexBuffer.Type.Position);
        IntBuffer index = (IntBuffer) coat.getBuffer(VertexBuffer.Type.Index).getData();
        int triangles = index.limit() / 3;
        float[] upTo = new float[triangles];
        float area = 0;
        Vector3f a = new Vector3f();
        Vector3f b = new Vector3f();
        Vector3f c = new Vector3f();
        for (int t = 0; t < triangles; t++) {
            corners(pos, index, t, a, b, c);
            area += b.subtract(a).crossLocal(c.subtract(a)).length();
            upTo[t] = area;
        }
        Random dice = new Random(3);
        boolean[] solid = new boolean[N * N * N];
        Vector3f p = new Vector3f();
        for (int i = 0; i < 30000; i++) {
            scatter(pos, index, upTo, area, dice, p, a, b, c);
            solid[(cell(p.z) * N + cell(p.y)) * N + cell(p.x)] = true;
        }
        List<Vector3f> all = new ArrayList<>();
        List<Vector3f> open = new ArrayList<>();
        for (int i = 0; i < SAMPLES; i++) {
            scatter(pos, index, upTo, area, dice, p, a, b, c);
            Vector3f n = b.subtract(a).crossLocal(c.subtract(a)).normalizeLocal();
            Vector3f kept = p.clone();
            all.add(kept);
            if (seesDaylight(solid, kept, n)) {
                open.add(kept);
            }
        }
        List<Vector3f> chosen = open.size() > SAMPLES / 10 ? open : all;
        return chosen.toArray(new Vector3f[0]);
    }

    private static void corners(FloatBuffer pos, IntBuffer index, int t, Vector3f a, Vector3f b, Vector3f c) {
        BufferUtils.populateFromBuffer(a, pos, index.get(t * 3));
        BufferUtils.populateFromBuffer(b, pos, index.get(t * 3 + 1));
        BufferUtils.populateFromBuffer(c, pos, index.get(t * 3 + 2));
    }

    private static void scatter(FloatBuffer pos, IntBuffer index, float[] upTo, float area, Random dice,
                                Vector3f p, Vector3f a, Vector3f b, Vector3f c) {
        int t = java.util.Arrays.binarySearch(upTo, dice.nextFloat() * area);
        corners(pos, index, Math.min(t < 0 ? -t - 1 : t, upTo.length - 1), a, b, c);
        float u = dice.nextFloat();
        float v = dice.nextFloat();
        if (u + v > 1) {
            u = 1 - u;
            v = 1 - v;
        }
        p.set(a.x + (b.x - a.x) * u + (c.x - a.x) * v, a.y + (b.y - a.y) * u + (c.y - a.y) * v,
                a.z + (b.z - a.z) * u + (c.z - a.z) * v);
    }

    private static boolean seesDaylight(boolean[] solid, Vector3f p, Vector3f n) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    float length = FastMath.sqrt(dx * dx + dy * dy + dz * dz);
                    if (length == 0 || (dx * n.x + dy * n.y + dz * n.z) / length < 0.15f) {
                        continue;
                    }
                    float step = CELL / length;
                    float x = p.x + n.x * CELL * 2.3f;
                    float y = p.y + n.y * CELL * 2.3f;
                    float z = p.z + n.z * CELL * 2.3f;
                    boolean clear = true;
                    while (clear && Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z))) < SPAN / 2) {
                        clear = !solid[(cell(z) * N + cell(y)) * N + cell(x)];
                        x += dx * step;
                        y += dy * step;
                        z += dz * step;
                    }
                    if (clear) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
