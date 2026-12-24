package game.world;

/** Small deterministic value-noise toolkit used by everything that needs to look hand-made. */
public final class Noise {
    private Noise() {
    }

    /** Hash of an integer lattice point, 0..1. */
    public static float hash(int x, int z, int seed) {
        int h = x * 374761393 + z * 668265263 + seed * 1274126177;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= h >>> 16;
        return (h & 0xFFFFFF) / (float) 0x1000000;
    }

    /** Smooth value noise, 0..1. */
    public static float value(float x, float z, int seed) {
        int ix = (int) Math.floor(x);
        int iz = (int) Math.floor(z);
        float fx = x - ix;
        float fz = z - iz;
        fx = fx * fx * (3 - 2 * fx);
        fz = fz * fz * (3 - 2 * fz);
        float a = hash(ix, iz, seed);
        float b = hash(ix + 1, iz, seed);
        float c = hash(ix, iz + 1, seed);
        float d = hash(ix + 1, iz + 1, seed);
        return a + (b - a) * fx + (c - a) * fz + (a - b - c + d) * fx * fz;
    }

    /** Fractal sum of value noise, 0..1. */
    public static float fbm(float x, float z, int octaves, int seed) {
        float sum = 0;
        float amp = 0.5f;
        float norm = 0;
        for (int i = 0; i < octaves; i++) {
            sum += amp * value(x, z, seed + i * 17);
            norm += amp;
            amp *= 0.5f;
            x = x * 2.03f + 11.7f;
            z = z * 2.03f - 5.3f;
        }
        return sum / norm;
    }

    /** Hermite step from 0 at {@code from} to 1 at {@code to}. */
    public static float smooth(float from, float to, float v) {
        float t = Math.max(0, Math.min(1, (v - from) / (to - from)));
        return t * t * (3 - 2 * t);
    }

    public static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }
}
