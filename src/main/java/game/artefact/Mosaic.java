package game.artefact;

import game.world.Noise;
import game.world.Tint;

/** The pattern of the mosaic panel, cube by cube, for the floor itself and for its drawing in the journal. */
public final class Mosaic {
    public static final int COLUMNS = 73;
    public static final int ROWS = 57;
    private static final Tint CREAM = Tint.hex(0xE6D9BC);
    private static final Tint RED = Tint.hex(0xA54A30);
    private static final Tint SLATE = Tint.hex(0x47525C);
    private static final Tint OCHRE = Tint.hex(0xC79543);

    private Mosaic() {
    }

    /** Colour of one cube, or null where the floor has been broken away. */
    public static Tint at(int column, int row) {
        int in = Math.min(Math.min(column, COLUMNS - 1 - column), Math.min(row, ROWS - 1 - row));
        float ragged = Noise.fbm(column * 0.11f, row * 0.11f, 3, 811);
        if (in < 9 * (ragged - 0.38f) * 2.4f || Math.hypot(column - 57, row - 13) < 5 + 7 * (ragged - 0.3f)) {
            return null;
        }
        float shade = 0.88f + 0.22f * Noise.hash(column, row, 813);
        return colour(column, row, in).scale(shade);
    }

    private static Tint colour(int column, int row, int in) {
        if (in < 3) {
            return RED;
        }
        if (in == 4 || in == 13) {
            return SLATE;
        }
        if (in < 13 && in > 4) { // two strands plaited around the edge
            boolean side = Math.min(column, COLUMNS - 1 - column) < Math.min(row, ROWS - 1 - row);
            float along = side ? row - ROWS / 2f : column - COLUMNS / 2f;
            float off = in - 8.7f;
            float wave = 2.6f * (float) Math.sin(along * 0.42f);
            boolean over = Math.sin(along * 0.42f + 0.8f) > 0;
            boolean one = Math.abs(off - wave) < 1.25f;
            boolean two = Math.abs(off + wave) < 1.25f;
            return one && (over || !two) ? RED : two ? OCHRE : one ? RED : SLATE;
        }
        if (in < 13) {
            return CREAM;
        }
        float x = column - (COLUMNS - 1) / 2f;
        float y = row - (ROWS - 1) / 2f;
        float r = (float) Math.sqrt(x * x + y * y);
        float petal = 5.8f + 4.4f * Math.abs((float) Math.cos(4 * Math.atan2(y, x)));
        if (r < 2) {
            return OCHRE;
        }
        if (r < petal) {
            return r > petal - 1.4f ? SLATE : RED;
        }
        if (r > 11.6f && r < 13) {
            return SLATE;
        }
        // A small cross in each corner that the roundel leaves empty.
        float cx = Math.abs(x) - 18.5f;
        float cy = Math.abs(y) - 9.5f;
        return Math.abs(cx) + Math.abs(cy) < 3.4f && (Math.abs(cx) < 1 || Math.abs(cy) < 1) ? RED : CREAM;
    }
}
