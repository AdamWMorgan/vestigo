package game.world;

import com.jme3.math.FastMath;
import com.jme3.math.Vector4f;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;

import java.nio.ByteBuffer;

/**
 * Where the turf has been opened. The terrain shader cuts a true hole wherever this map exceeds
 * one half, muddies the rim below that, and the grass shader lies down around it.
 */
public final class DigMap {
    private static final int SIZE = 2048;
    private static final float TEXELS_PER_METRE = SIZE / (2 * Valley.INNER);

    private final ByteBuffer data = BufferUtils.createByteBuffer(SIZE * SIZE);
    private final Image image = new Image(Image.Format.Luminance8, SIZE, SIZE, data, null, ColorSpace.Linear);
    private final Texture2D texture = new Texture2D(image);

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
    public void stamp(float x, float z, float radius) {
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
                int at = j * SIZE + i;
                if (v > (data.get(at) & 255)) {
                    data.put(at, (byte) v);
                }
            }
        }
        image.setUpdateNeeded();
    }
}
