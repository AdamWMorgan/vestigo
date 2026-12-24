package game.world;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;

import java.util.stream.IntStream;

/** Sampled heights of the walkable square; feet, coil and props stand on exactly what is drawn. */
public final class Heightfield {
    public static final float CELL = 0.5f;
    public static final int SIZE = Math.round(2 * Valley.INNER / CELL) + 1;

    private final float[] h = new float[SIZE * SIZE];

    public Heightfield(Valley valley) {
        IntStream.range(0, SIZE).parallel().forEach(j -> {
            for (int i = 0; i < SIZE; i++) {
                h[j * SIZE + i] = valley.height(coord(i), coord(j));
            }
        });
    }

    public static float coord(int i) {
        return i * CELL - Valley.INNER;
    }

    public float at(int i, int j) {
        i = Math.max(0, Math.min(i, SIZE - 1));
        j = Math.max(0, Math.min(j, SIZE - 1));
        return h[j * SIZE + i];
    }

    /** Height on the rendered triangle under (x, z). */
    public float height(float x, float z) {
        float gx = FastMath.clamp((x + Valley.INNER) / CELL, 0, SIZE - 1.001f);
        float gz = FastMath.clamp((z + Valley.INNER) / CELL, 0, SIZE - 1.001f);
        int i = (int) gx;
        int j = (int) gz;
        float fx = gx - i;
        float fz = gz - j;
        float a = at(i, j);
        float d = at(i + 1, j + 1);
        if (fz > fx) { // triangle (0,0) (0,1) (1,1)
            float b = at(i, j + 1);
            return a + (b - a) * fz + (d - b) * fx;
        }
        float c = at(i + 1, j);
        return a + (c - a) * fx + (d - c) * fz;
    }

    public Vector3f normal(float x, float z) {
        float e = 0.45f;
        return new Vector3f(height(x - e, z) - height(x + e, z), 2 * e,
                height(x, z - e) - height(x, z + e)).normalizeLocal();
    }
}
