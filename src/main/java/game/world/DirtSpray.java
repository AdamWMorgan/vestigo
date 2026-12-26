package game.world;

import com.jme3.asset.AssetManager;
import com.jme3.effect.ParticleEmitter;
import com.jme3.effect.ParticleMesh;
import com.jme3.effect.shapes.EmitterSphereShape;
import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Node;
import com.jme3.texture.Image;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;

import java.nio.ByteBuffer;

/** Quick bursts of dark crumbs, torn grass and a breath of dust. Sprites are painted in code. */
public final class DirtSpray {
    private static final int CELL = 64;

    private final ParticleEmitter soil;
    private final ParticleEmitter grass;
    private final ParticleEmitter dust;

    DirtSpray(AssetManager am, Node parent) {
        soil = emitter(am, parent, "Soil", 160, sprites(DirtSpray::crumb));
        soil.setStartColor(new ColorRGBA(0.17f, 0.085f, 0.038f, 1));
        soil.setEndColor(new ColorRGBA(0.11f, 0.055f, 0.025f, 0.9f));
        soil.setStartSize(0.021f);
        soil.setEndSize(0.013f);
        soil.setGravity(0, 7.5f, 0);
        soil.setLowLife(0.55f);
        soil.setHighLife(0.95f);
        soil.setRotateSpeed(5);

        grass = emitter(am, parent, "Tufts", 60, sprites(DirtSpray::tuft));
        grass.setStartColor(new ColorRGBA(0.24f, 0.36f, 0.10f, 1));
        grass.setEndColor(new ColorRGBA(0.20f, 0.27f, 0.08f, 0.9f));
        grass.setStartSize(0.050f);
        grass.setEndSize(0.042f);
        grass.setGravity(0, 4.6f, 0);
        grass.setLowLife(0.75f);
        grass.setHighLife(1.25f);
        grass.setRotateSpeed(3.5f);

        dust = emitter(am, parent, "Dust", 24, sprites(DirtSpray::puff));
        dust.setStartColor(new ColorRGBA(0.42f, 0.29f, 0.17f, 0.20f));
        dust.setEndColor(new ColorRGBA(0.50f, 0.38f, 0.24f, 0));
        dust.setStartSize(0.08f);
        dust.setEndSize(0.26f);
        dust.setGravity(0, 0.25f, 0);
        dust.setLowLife(0.6f);
        dust.setHighLife(1.1f);
        dust.setRotateSpeed(0.6f);
    }

    /** The same earth at bench scale: dry flecks and little breaths of dust, no turf. */
    public static DirtSpray fine(AssetManager am, Node parent) {
        DirtSpray s = new DirtSpray(am, parent);
        s.soil.setStartColor(new ColorRGBA(0.30f, 0.19f, 0.105f, 1));
        s.soil.setEndColor(new ColorRGBA(0.24f, 0.15f, 0.08f, 0.8f));
        s.soil.setStartSize(0.0030f);
        s.soil.setEndSize(0.0018f);
        s.soil.setGravity(0, 1.5f, 0);
        s.soil.setLowLife(0.30f);
        s.soil.setHighLife(0.60f);
        s.soil.setShape(new EmitterSphereShape(Vector3f.ZERO, 0.012f));
        s.dust.setStartColor(new ColorRGBA(0.62f, 0.48f, 0.32f, 0.16f));
        s.dust.setStartSize(0.010f);
        s.dust.setEndSize(0.040f);
        s.dust.setGravity(0, -0.03f, 0);
        s.dust.setShape(new EmitterSphereShape(Vector3f.ZERO, 0.010f));
        return s;
    }

    /** Dust and flecks coming away under a brush. */
    public void brushed(Vector3f at, int flecks) {
        burst(soil, at, flecks, 0.30f);
        burst(dust, at, 1 + flecks / 5, 0.06f);
    }

    /** A whole crumb lets go. */
    public void pop(Vector3f at) {
        burst(soil, at, 12, 0.45f);
        burst(dust, at, 3, 0.09f);
    }

    /** A spadeful leaves the ground: crumbs every time, turf mostly on the first cut. */
    void dig(Vector3f at, boolean firstCut) {
        burst(soil, at, 46, 2.1f);
        burst(grass, at, firstCut ? 18 : 5, 1.9f);
        burst(dust, at, 6, 0.4f);
    }

    /** Crumbs rolling off a trowel. */
    void scrape(Vector3f at, int crumbs) {
        burst(soil, at, crumbs, 0.55f);
        burst(dust, at, 1, 0.15f);
    }

    /** Turf patted down: a low, small puff. */
    void pat(Vector3f at) {
        burst(soil, at, 8, 0.8f);
        burst(grass, at, 5, 0.9f);
        burst(dust, at, 4, 0.25f);
    }

    private static void burst(ParticleEmitter e, Vector3f at, int count, float speed) {
        e.setLocalTranslation(at);
        e.getParticleInfluencer().setInitialVelocity(new Vector3f(0, speed, 0));
        e.getParticleInfluencer().setVelocityVariation(0.38f);
        e.emitParticles(count);
    }

    private static ParticleEmitter emitter(AssetManager am, Node parent, String name, int most, Texture2D sprites) {
        ParticleEmitter e = new ParticleEmitter(name, ParticleMesh.Type.Triangle, most);
        Material m = new Material(am, "Common/MatDefs/Misc/Particle.j3md");
        m.setTexture("Texture", sprites);
        m.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.Alpha);
        e.setMaterial(m);
        e.setImagesX(2);
        e.setImagesY(2);
        e.setSelectRandomImage(true);
        e.setRandomAngle(true);
        e.setShape(new EmitterSphereShape(Vector3f.ZERO, 0.15f));
        e.setParticlesPerSec(0);
        e.setShadowMode(RenderQueue.ShadowMode.Off);
        parent.attachChild(e);
        return e;
    }

    // --- sprites: u and v run -1..1 across each of the four cells, v upwards -------------

    private interface Brush {
        /** @return shade in x (0..1) and opacity in y */
        float[] at(float u, float v, int cell);
    }

    private static float[] crumb(float u, float v, int cell) {
        float a = FastMath.atan2(v, u);
        float lumpy = 0.78f + 0.10f * FastMath.sin(a * 2 + cell * 1.7f) + 0.05f * FastMath.sin(a * 5 + cell * 2.9f);
        float d = FastMath.sqrt(u * u + v * v) / lumpy;
        return new float[] {0.55f + 0.38f * FastMath.clamp(v - u * 0.5f + 0.3f, 0, 1), 1 - Noise.smooth(0.72f, 1, d)};
    }

    /** Three curved blades from one root. */
    private static float[] tuft(float u, float v, int cell) {
        float t = (v + 0.85f) / 1.7f;
        float cover = 0;
        for (int blade = -1; blade <= 1 && t > 0 && t < 1; blade++) {
            float reach = 0.42f + 0.10f * ((cell + blade + 4) % 3);
            float middle = blade * reach * t * t + 0.10f * (cell % 2 == 0 ? t : -t);
            float half = 0.13f * (1 - t) + 0.02f;
            cover = Math.max(cover, 1 - Noise.smooth(half * 0.6f, half + 0.05f, Math.abs(u - middle)));
        }
        return new float[] {0.55f + 0.45f * FastMath.clamp(t, 0, 1), cover};
    }

    private static float[] puff(float u, float v, int cell) {
        float d = FastMath.sqrt(u * u + v * v);
        float wisps = 0.65f + 0.7f * (Noise.fbm(u * 2.2f + cell * 9, v * 2.2f, 2, 55) - 0.5f);
        return new float[] {1, wisps * (1 - Noise.smooth(0.1f, 0.95f, d))};
    }

    private static Texture2D sprites(Brush brush) {
        int size = CELL * 2;
        ByteBuffer data = BufferUtils.createByteBuffer(size * size * 4);
        for (int j = 0; j < size; j++) {
            for (int i = 0; i < size; i++) {
                float u = (i % CELL + 0.5f) / CELL * 2 - 1;
                float v = (j % CELL + 0.5f) / CELL * 2 - 1;
                float[] ink = brush.at(u, v, j / CELL * 2 + i / CELL);
                byte shade = (byte) Math.round(255 * FastMath.clamp(ink[0], 0, 1));
                data.put(shade).put(shade).put(shade).put((byte) Math.round(255 * FastMath.clamp(ink[1], 0, 1)));
            }
        }
        data.flip();
        return new Texture2D(new Image(Image.Format.RGBA8, size, size, data, null, ColorSpace.Linear));
    }
}
