package game.world;

import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;

/** Ground that hides something, known to everyone or to nobody yet. */
public interface Anomaly {
    String name();

    /** Roughly the signed distance to the edge in metres; negative inside. */
    float distance(float x, float z);

    default boolean contains(float x, float z) {
        return distance(x, z) <= 0;
    }

    /** A feature anyone can see, measured straight from the lie of the land. */
    record Known(String name, Outline outline) implements Anomaly {
        interface Outline {
            float distance(float x, float z);
        }

        @Override
        public float distance(float x, float z) {
            return outline.distance(x, z);
        }
    }

    /** What the plough left of a place nobody remembers. */
    enum Kind {
        BARROW("Levelled barrow", 5, 7.5f, 1, 1, false),
        ENCLOSURE("Lost farmstead", 7, 9.5f, 0.68f, 0.85f, false),
        LANE("Forgotten lane", 11, 14, 0.18f, 0.22f, false),
        BUILDING("Buried building", 6, 8.5f, 0.50f, 0.62f, true);

        final String label;
        final float minLength;
        final float maxLength;
        final float minSlim;
        final float maxSlim;
        /** Wall footings parch the grass above them; silted ditches keep it green. */
        final boolean stone;

        Kind(String label, float minLength, float maxLength, float minSlim, float maxSlim, boolean stone) {
            this.label = label;
            this.minLength = minLength;
            this.maxLength = maxLength;
            this.minSlim = minSlim;
            this.maxSlim = maxSlim;
            this.stone = stone;
        }
    }

    /** One such place, in its own turned frame. */
    record Hidden(Kind kind, Vector2f centre, float yaw, float halfX, float halfZ) implements Anomaly {
        private static final float MARGIN = 1.2f;
        /** Half the width of the way into a farmstead, at the far end of its long side. */
        public static final float WAY_IN = 1.3f;

        @Override
        public String name() {
            return kind.label;
        }

        /** Radius of a circle around the whole of it. */
        public float reach() {
            return (kind == Kind.BARROW ? halfX : FastMath.sqrt(halfX * halfX + halfZ * halfZ)) + MARGIN;
        }

        public float area() {
            return kind == Kind.BARROW ? FastMath.PI * halfX * halfX : 4 * halfX * halfZ;
        }

        @Override
        public float distance(float x, float z) {
            return edge(x, z) - MARGIN;
        }

        private float edge(float x, float z) {
            float dx = x - centre.x;
            float dz = z - centre.y;
            float c = FastMath.cos(yaw);
            float s = FastMath.sin(yaw);
            return kind == Kind.BARROW ? FastMath.sqrt(dx * dx + dz * dz) - halfX
                    : Valley.roundedBox(dx * c - dz * s, dx * s + dz * c, halfX, halfZ, kind.stone ? 0.3f : 1.5f);
        }

        /** How strongly its outline shows at the surface: up to 1 over stone, down to -1 over a ditch. */
        float trace(float x, float z) {
            float dx = x - centre.x;
            float dz = z - centre.y;
            float far = reach() + 2;
            if (dx * dx + dz * dz > far * far) {
                return 0;
            }
            float e = edge(x, z) / 0.85f;
            float broken = Noise.smooth(0.24f, 0.52f, Noise.fbm(x * 0.30f, z * 0.30f, 2, 1451));
            return (kind.stone ? 1 : -1) * FastMath.exp(-e * e) * broken * dug(dx, dz);
        }

        /** 1 along the ditch, 0 where there never was one: the open ends of a lane, and the way into a farmstead. */
        private float dug(float dx, float dz) {
            float c = FastMath.cos(yaw);
            float s = FastMath.sin(yaw);
            float along = dx * c - dz * s;
            float across = Math.abs(dx * s + dz * c);
            return switch (kind) {
                case LANE -> 1 - Noise.smooth(halfX - 1.6f, halfX - 0.4f, Math.abs(along));
                case ENCLOSURE -> along > 0 ? Noise.smooth(WAY_IN - 0.7f, WAY_IN + 0.5f, across) : 1;
                default -> 1;
            };
        }
    }
}
