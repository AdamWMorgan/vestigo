package game.ui;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.math.ColorRGBA;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.shape.Quad;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.nio.ByteBuffer;
import java.util.function.Consumer;

/** A GUI rectangle painted with Java2D at native resolution and repainted only when told to. */
public final class PaintedPanel extends Geometry {
    private final Material look;
    private final ColorRGBA tint = new ColorRGBA(1, 1, 1, 1);
    private BufferedImage canvas;
    private ByteBuffer pixels;
    private Image image;

    public PaintedPanel(String name, AssetManager assets) {
        super(name);
        look = new Material(assets, "Common/MatDefs/Misc/Unshaded.j3md");
        look.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.Alpha);
        look.setColor("Color", tint);
        setMesh(new Quad(1, 1));
        setMaterial(look);
        setQueueBucket(RenderQueue.Bucket.Gui);
        setCullHint(CullHint.Never);
    }

    /**
     * @param width  design units
     * @param height design units
     * @param scale  pixels per design unit
     */
    public void paint(int width, int height, float scale, Consumer<Graphics2D> art) {
        int w = Math.max(1, Math.round(width * scale));
        int h = Math.max(1, Math.round(height * scale));
        if (canvas == null || canvas.getWidth() != w || canvas.getHeight() != h) {
            canvas = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            pixels = BufferUtils.createByteBuffer(w * h * 4);
            image = new Image(Image.Format.RGBA8, w, h, pixels, null, ColorSpace.sRGB);
            Texture2D texture = new Texture2D(image);
            texture.setMinFilter(Texture.MinFilter.BilinearNoMipMaps);
            texture.setMagFilter(Texture.MagFilter.Bilinear);
            look.setTexture("ColorMap", texture);
            setMesh(new Quad(w, h));
        }
        int[] argb = ((DataBufferInt) canvas.getRaster().getDataBuffer()).getData();
        java.util.Arrays.fill(argb, 0);
        Graphics2D g = canvas.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.scale(scale, scale);
        art.accept(g);
        g.dispose();

        pixels.clear();
        for (int y = h - 1; y >= 0; y--) { // OpenGL images start at the bottom row
            for (int x = 0; x < w; x++) {
                int p = argb[y * w + x];
                pixels.put((byte) (p >> 16)).put((byte) (p >> 8)).put((byte) p).put((byte) (p >>> 24));
            }
        }
        pixels.flip();
        image.setData(pixels);
        image.setUpdateNeeded();
    }

    /** Lower-left corner in window pixels; higher z draws on top. */
    public void at(float x, float y, float z) {
        setLocalTranslation(Math.round(x), Math.round(y), z);
    }

    public int pixelWidth() {
        return canvas == null ? 0 : canvas.getWidth();
    }

    public int pixelHeight() {
        return canvas == null ? 0 : canvas.getHeight();
    }

    public float getOpacity() {
        return tint.a;
    }

    public void setOpacity(float opacity) {
        tint.a = Math.max(0, Math.min(1, opacity));
        look.setColor("Color", tint);
        setCullHint(tint.a > 0.003f ? CullHint.Never : CullHint.Always);
    }
}
