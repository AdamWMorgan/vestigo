package game.world;

import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;

import java.nio.ByteBuffer;
import java.util.stream.IntStream;

/**
 * What to multiply today's grass by to get grass that gives nothing away: no parched lines over buried walls, no lush
 * ones over ditches, no tall fringe where the field wall stands. RGB is colour and A is height, with {@link #EVEN}
 * for no change, one texel to each corner of the {@link Heightfield}.
 */
final class OldTurf {
    private static final int SIZE = Heightfield.SIZE;
    private static final int EVEN = 128;

    private OldTurf() {
    }

    static Texture2D of(Valley valley) {
        ByteBuffer data = BufferUtils.createByteBuffer(SIZE * SIZE * 4);
        IntStream.range(0, SIZE).parallel().forEach(j -> {
            for (int i = 0; i < SIZE; i++) {
                float x = Heightfield.coord(i);
                float z = Heightfield.coord(j);
                int at = (j * SIZE + i) * 4;
                boolean telling = valley.isTelling(x, z);
                Tint now = telling ? valley.grassTint(x, z) : null;
                Tint then = telling ? valley.plainTint(x, z) : null;
                data.put(at, telling ? share(then.r(), now.r()) : (byte) EVEN);
                data.put(at + 1, telling ? share(then.g(), now.g()) : (byte) EVEN);
                data.put(at + 2, telling ? share(then.b(), now.b()) : (byte) EVEN);
                data.put(at + 3, telling ? share(valley.plainHeight(x, z), valley.grassHeight(x, z)) : (byte) EVEN);
            }
        });
        Texture2D texture = new Texture2D(new Image(Image.Format.RGBA8, SIZE, SIZE, data, null, ColorSpace.Linear));
        texture.setMinFilter(Texture.MinFilter.BilinearNoMipMaps);
        texture.setMagFilter(Texture.MagFilter.Bilinear);
        texture.setWrap(Texture.WrapMode.EdgeClamp);
        return texture;
    }

    private static byte share(float then, float now) {
        return (byte) Math.clamp(Math.round(EVEN * then / now), 0, 255);
    }
}
