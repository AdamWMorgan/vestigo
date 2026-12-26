package game.world;

import com.jme3.math.FastMath;
import com.jme3.math.Vector4f;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Where the turf has been opened or put back. The terrain shader cuts a true hole wherever the
 * first channel exceeds one half, muddies the rim below that, and the grass shader lies down
 * around it. The second channel marks refilled holes, drawn as scuffed, replaced turf. A faint level
 * of the first channel, too low to bare any soil, marks where a trench has grown over.
 */
public final class DigMap {
    private static final int SIZE = 2048;
    private static final float TEXELS_PER_METRE = SIZE / (2 * Valley.INNER);

    private final ByteBuffer data = BufferUtils.createByteBuffer(SIZE * SIZE * 2);
    private final Image image = new Image(Image.Format.Luminance8Alpha8, SIZE, SIZE, data, null, ColorSpace.Linear);
    private final Texture2D texture = new Texture2D(image);
    /** The shaders look for this level: well under anything that lays the grass down. */
    private static final int SCAR = 8;

    private final List<TrenchSite> trenches = new ArrayList<>();
    private final List<TrenchSite> scars = new ArrayList<>();

    public DigMap() {
        texture.setMinFilter(Texture.MinFilter.BilinearNoMipMaps);
        texture.setMagFilter(Texture.MagFilter.Bilinear);
        texture.setWrap(Texture.WrapMode.EdgeClamp);
    }

    public Texture2D texture() {
        return texture;
    }

    /** xy = world origin, zw = 1 / extent. */
    public Vector4f bounds() {
        float inv = 1 / (2 * Valley.INNER);
        return new Vector4f(-Valley.INNER, -Valley.INNER, inv, inv);
    }

    /** Opens a hole of the given radius; the muddy fringe reaches twice as far. */
    public void open(float x, float z, float radius) {
        stamp(x, z, radius, false);
    }

    /** Closes a hole opened here and leaves patched turf in its place. */
    public void patch(float x, float z, float radius) {
        stamp(x, z, radius, true);
        trenches.forEach(this::cut); // a patch beside a trench must not lay turf across its corner
        scars.forEach(this::scar);
    }

    /** Lays the turf back over a whole trench. Grass never grows quite the same there again. */
    void fill(TrenchSite trench) {
        scars.add(trench);
        if (trenches.remove(trench)) {
            redraw();
        } else { // it grew over in an earlier visit, and this season's holes are already here
            scar(trench);
        }
    }

    /** A winter's growth: every hole and patch is gone, and only open trenches and old scars show. */
    void heal() {
        redraw();
    }

    private void redraw() {
        for (int i = 0; i < data.capacity(); i += 8) {
            data.putLong(i, 0);
        }
        trenches.forEach(this::cut);
        scars.forEach(this::scar);
        image.setUpdateNeeded();
    }

    /** Lifts the turf off a whole trench. */
    public void open(TrenchSite trench) {
        trenches.add(trench);
        cut(trench);
    }

    /** Metres from this spot to the nearest open trench. */
    float trenchDistance(float x, float z) {
        float nearest = Float.MAX_VALUE;
        for (TrenchSite t : trenches) {
            nearest = Math.min(nearest, t.distance(x, z));
        }
        return nearest;
    }

    private void cut(TrenchSite trench) {
        raise(trench, 255, 0.8f);
    }

    private void scar(TrenchSite trench) {
        raise(trench, SCAR, 0.34f);
    }

    /** Half of {@code most} at the edge of the trench, all of it half a {@code fringe} further in. */
    private void raise(TrenchSite trench, int most, float fringe) {
        float reach = TrenchSite.HALF_X + TrenchSite.HALF_Z;
        int from = (int) ((trench.x() - reach + Valley.INNER) * TEXELS_PER_METRE);
        int top = (int) ((trench.z() - reach + Valley.INNER) * TEXELS_PER_METRE);
        int across = (int) Math.ceil(2 * reach * TEXELS_PER_METRE);
        for (int j = Math.max(0, top); j < Math.min(SIZE, top + across); j++) {
            for (int i = Math.max(0, from); i < Math.min(SIZE, from + across); i++) {
                float d = trench.distance((i + 0.5f) / TEXELS_PER_METRE - Valley.INNER, (j + 0.5f) / TEXELS_PER_METRE - Valley.INNER);
                int v = Math.round(most * FastMath.clamp(0.5f - d / fringe, 0, 1));
                int at = (j * SIZE + i) * 2;
                if (v > (data.get(at) & 255)) {
                    data.put(at, (byte) v);
                }
            }
        }
        image.setUpdateNeeded();
    }

    /** Both channels hold 1 at the centre, one half at the rim and 0 at twice the radius. */
    private void stamp(float x, float z, float radius, boolean patch) {
        float cx = (x + Valley.INNER) * TEXELS_PER_METRE;
        float cz = (z + Valley.INNER) * TEXELS_PER_METRE;
        int reach = (int) Math.ceil(radius * 2 * TEXELS_PER_METRE) + 1;
        for (int j = (int) cz - reach; j <= cz + reach; j++) {
            for (int i = (int) cx - reach; i <= cx + reach; i++) {
                if (i < 0 || j < 0 || i >= SIZE || j >= SIZE) {
                    continue;
                }
                float dist = FastMath.sqrt(FastMath.sqr(i + 0.5f - cx) + FastMath.sqr(j + 0.5f - cz))
                        / TEXELS_PER_METRE;
                int v = Math.round(255 * Math.max(0, 1 - 0.5f * dist / radius));
                int at = (j * SIZE + i) * 2;
                if (patch) {
                    data.put(at, (byte) 0);
                    at++;
                }
                if (v > (data.get(at) & 255)) {
                    data.put(at, (byte) v);
                }
            }
        }
        image.setUpdateNeeded();
    }
}
