package game.world;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;

import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

/** Real-blade meadow grass, stream reeds and wildflowers, one mesh per chunk. */
final class GrassBuilder {
    private static final int CHUNKS = 12;
    private static final float CHUNK = 2 * Valley.INNER / CHUNKS;
    /** Added to the phase of a blade that only shows in the past. The shader looks for it. */
    private static final float OLD = 2;
    private static final float SPACING = 0.29f;
    private static final float VISIBLE = 74;
    private static final int[] PETALS = {0xF4EBD0, 0xF4EBD0, 0xF2C230, 0xF2C230, 0xD9482B, 0x7C86D6, 0xC98BC0};

    private final Valley valley;
    private final Heightfield ground;
    private final Node node = new Node("Grass");
    private Material material;

    GrassBuilder(Valley valley, Heightfield ground) {
        this.valley = valley;
        this.ground = ground;
    }

    Node build(AssetManager am, DigMap digs) {
        material = Materials.painterly(am, "Grass");
        material.setTexture("DigMap", digs.texture());
        material.setVector4("DigBounds", digs.bounds());
        material.setVector3("Push", new Vector3f(0, -100, 0));
        material.getAdditionalRenderState().setFaceCullMode(RenderState.FaceCullMode.Off);

        List<Mesh> chunks = IntStream.range(0, CHUNKS * CHUNKS).parallel()
                .mapToObj(c -> chunk(c % CHUNKS, c / CHUNKS)).toList();
        for (Mesh mesh : chunks) {
            if (mesh.getTriangleCount() == 0) {
                continue;
            }
            Geometry g = new Geometry("Grass", mesh);
            g.setMaterial(material);
            g.setShadowMode(RenderQueue.ShadowMode.Off);
            node.attachChild(g);
        }
        return node;
    }

    Material material() {
        return material;
    }

    /** Hides distant chunks (blades have already shrunk away by then) and parts grass at the coil. */
    void update(Vector3f eye, Vector3f coil) {
        for (Spatial chunk : node.getChildren()) {
            Vector3f c = chunk.getWorldBound().getCenter();
            float d = FastMath.sqrt(FastMath.sqr(c.x - eye.x) + FastMath.sqr(c.z - eye.z)) - CHUNK * 0.71f;
            chunk.setCullHint(d > VISIBLE - 12 ? Spatial.CullHint.Always : Spatial.CullHint.Inherit);
        }
        material.setVector3("Push", coil);
    }

    private Mesh chunk(int cx, int cz) {
        MeshBuilder mb = new MeshBuilder(false);
        Random rnd = new Random(cx * 7919L + cz * 104729L);
        Random old = new Random(cx * 7919L + cz * 104729L + 1); // its own, so that today's grass stays as it was
        float x0 = cx * CHUNK - Valley.INNER;
        float z0 = cz * CHUNK - Valley.INNER;
        int steps = (int) (CHUNK / SPACING);
        for (int j = 0; j < steps; j++) {
            for (int i = 0; i < steps; i++) {
                float x = x0 + (i + rnd.nextFloat()) * SPACING;
                float z = z0 + (j + rnd.nextFloat()) * SPACING;
                float roll = rnd.nextFloat();
                float y = ground.height(x, z);
                if (y < 0.05f || roll < valley.bareness(x, z) * 1.6f) {
                    if (y >= 0.05f && valley.isTrampled(x, z)) { // nobody had walked here yet
                        float h = valley.plainHeight(x, z) * (0.75f + 0.5f * old.nextFloat());
                        oldTuft(mb, old, x, y, z, h, valley.grassTint(x, z));
                    }
                    continue;
                }
                float h = valley.grassHeight(x, z) * (0.75f + 0.5f * rnd.nextFloat());
                Tint tint = valley.grassTint(x, z);
                float bank = valley.streamDistance(x, z) - valley.streamHalfWidth(z);
                float reedBed = Noise.fbm(x * 0.17f, z * 0.17f, 2, 77);
                if (bank < 2.6f && reedBed > 0.55f && Math.abs(z - Valley.FORD_Z) > 9) {
                    tuft(mb, rnd, x, y, z, 0.8f + 0.5f * rnd.nextFloat(), 5, 0.020f, 0.10f,
                            tint.mix(Tint.hex(0x8A8F45), 0.5f));
                    continue;
                }
                tuft(mb, rnd, x, y, z, h, 5, 0.011f + 0.013f * h, 0.15f, tint);
                float patch = Noise.fbm(x * 0.11f, z * 0.11f, 2, 91);
                if (rnd.nextFloat() < 0.030f * Noise.smooth(0.50f, 0.68f, patch)) {
                    int kind = (int) (Noise.value(x * 0.09f, z * 0.09f, 97) * 6.99f);
                    flower(mb, rnd, x, y, z, h * 1.05f + 0.06f, Tint.hex(PETALS[kind]));
                }
            }
        }
        return mb.build();
    }

    /** Grass on what are now paths. It keeps under the ground until the past comes. */
    private void oldTuft(MeshBuilder mb, Random rnd, float x, float y, float z, float h, Tint tint) {
        tuft(mb, rnd, x, y, z, h, 5, 0.011f + 0.013f * h, 0.15f, tint, OLD);
    }

    private void tuft(MeshBuilder mb, Random rnd, float x, float y, float z, float height, int blades,
                      float width, float spread, Tint tint) {
        tuft(mb, rnd, x, y, z, height, blades, width, spread, tint, 0);
    }

    private void tuft(MeshBuilder mb, Random rnd, float x, float y, float z, float height, int blades,
                      float width, float spread, Tint tint, float when) {
        for (int b = 0; b < blades; b++) {
            float a = rnd.nextFloat() * FastMath.TWO_PI;
            float r = spread * FastMath.sqrt(rnd.nextFloat());
            float bx = x + r * FastMath.cos(a);
            float bz = z + r * FastMath.sin(a);
            float h = height * (0.6f + 0.6f * rnd.nextFloat());
            float lean = h * (0.12f + 0.42f * rnd.nextFloat());
            float lx = FastMath.cos(a) * lean;
            float lz = FastMath.sin(a) * lean;
            float face = rnd.nextFloat() * FastMath.TWO_PI;
            float wx = FastMath.cos(face) * width;
            float wz = FastMath.sin(face) * width;
            float phase = rnd.nextFloat() + when;
            Tint root = tint.scale(0.66f);
            Tint mid = tint.scale(0.94f + 0.16f * rnd.nextFloat());
            Tint tip = mid.mix(Tint.hex(0xD8CF74), 0.22f + 0.25f * rnd.nextFloat());
            float my = h * 0.55f;
            int v0 = mb.vertex(bx - wx, y - 0.02f, bz - wz, 0, 1, 0, root, 0.1f, 0, phase);
            int v1 = mb.vertex(bx + wx, y - 0.02f, bz + wz, 0, 1, 0, root, 0.1f, 0, phase);
            int v2 = mb.vertex(bx + lx * 0.35f - wx * 0.8f, y + my, bz + lz * 0.35f - wz * 0.8f,
                    0, 1, 0, mid, 0.7f, my, phase);
            int v3 = mb.vertex(bx + lx * 0.35f + wx * 0.8f, y + my, bz + lz * 0.35f + wz * 0.8f,
                    0, 1, 0, mid, 0.7f, my, phase);
            int v4 = mb.vertex(bx + lx, y + h, bz + lz, 0, 1, 0, tip, 1, h, phase);
            mb.quad(v0, v1, v3, v2);
            mb.tri(v2, v3, v4);
        }
    }

    private void flower(MeshBuilder mb, Random rnd, float x, float y, float z, float h, Tint petal) {
        float phase = rnd.nextFloat();
        Tint stem = Tint.hex(0x5E8A3A);
        int a = mb.vertex(x - 0.006f, y, z, 0, 1, 0, stem, 0.2f, 0, phase);
        int b = mb.vertex(x + 0.006f, y, z, 0, 1, 0, stem, 0.2f, 0, phase);
        int c = mb.vertex(x, y + h, z, 0, 1, 0, stem, 0.6f, h, phase);
        mb.tri(a, b, c);
        float size = 0.030f + 0.018f * rnd.nextFloat();
        float tiltX = rnd.nextFloat() - 0.5f;
        float tiltZ = rnd.nextFloat() - 0.5f;
        int heart = mb.vertex(x, y + h + 0.006f, z, 0, 1, 0, Tint.hex(0xD9A02C), 1, h, phase);
        int first = -1;
        int last = -1;
        for (int k = 0; k < 10; k++) {
            float ang = FastMath.TWO_PI * k / 10;
            float r = size * (k % 2 == 0 ? 1 : 0.62f);
            float px = FastMath.cos(ang) * r;
            float pz = FastMath.sin(ang) * r;
            int p = mb.vertex(x + px, y + h + px * tiltX + pz * tiltZ, z + pz, 0, 1, 0, petal, 1, h, phase);
            if (last >= 0) {
                mb.tri(heart, p, last);
            } else {
                first = p;
            }
            last = p;
        }
        mb.tri(heart, first, last);
    }
}
