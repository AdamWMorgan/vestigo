package game.world;

import com.jme3.math.FastMath;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;

import java.nio.ByteBuffer;

/** Ground that feet once kept bare. The terrain and grass only look at it when they show the past. Laid out like {@link DigMap}. */
public final class Trodden {
    private static final int SIZE = 1024;
    private static final float TEXELS_PER_METRE = SIZE / (2 * Valley.INNER);
    private static final float FRINGE = 0.7f;

    private final ByteBuffer data = BufferUtils.createByteBuffer(SIZE * SIZE);
    private final Image image = new Image(Image.Format.Luminance8, SIZE, SIZE, data, null, ColorSpace.Linear);
    private final Texture2D texture = new Texture2D(image);

    Trodden() {
        texture.setMinFilter(Texture.MinFilter.BilinearNoMipMaps);
        texture.setMagFilter(Texture.MagFilter.Bilinear);
        texture.setWrap(Texture.WrapMode.EdgeClamp);
    }

    Texture2D texture() {
        return texture;
    }

    /** Grass everywhere. */
    public void clear() {
        for (int i = 0; i < data.capacity(); i += 8) {
            data.putLong(i, 0);
        }
        image.setUpdateNeeded();
    }

    /** Whether a boot would come down on floor or road here, rather than grass. */
    public boolean isWorn(float x, float z) {
        int i = (int) ((x + Valley.INNER) * TEXELS_PER_METRE);
        int j = (int) ((z + Valley.INNER) * TEXELS_PER_METRE);
        return i >= 0 && j >= 0 && i < SIZE && j < SIZE && (data.get(j * SIZE + i) & 255) > 127;
    }

    /** Wears the grass away within this rectangle, half gone at its edge. @param how 1 for bare earth, less for a thinning */
    public void tread(TrenchSite area, float how) {
        float reach = area.halfX() + area.halfZ() + FRINGE;
        int from = Math.max(0, (int) ((area.x() - reach + Valley.INNER) * TEXELS_PER_METRE));
        int top = Math.max(0, (int) ((area.z() - reach + Valley.INNER) * TEXELS_PER_METRE));
        int span = (int) Math.ceil(2 * reach * TEXELS_PER_METRE) + 1;
        for (int j = top; j < Math.min(SIZE, top + span); j++) {
            for (int i = from; i < Math.min(SIZE, from + span); i++) {
                float d = area.distance((i + 0.5f) / TEXELS_PER_METRE - Valley.INNER, (j + 0.5f) / TEXELS_PER_METRE - Valley.INNER);
                int v = Math.round(255 * how * FastMath.clamp(0.5f - d / FRINGE, 0, 1));
                int at = j * SIZE + i;
                if (v > (data.get(at) & 255)) {
                    data.put(at, (byte) v);
                }
            }
        }
        image.setUpdateNeeded();
    }
}
