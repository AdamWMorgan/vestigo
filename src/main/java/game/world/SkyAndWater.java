package game.world;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Spatial;
import com.jme3.scene.shape.Sphere;

import java.util.Random;

/** The three things in the valley that are never still: sky, stream and drifting pollen. */
final class SkyAndWater {
    private SkyAndWater() {
    }

    static Geometry sky(AssetManager am) {
        Geometry sky = new Geometry("Sky", new Sphere(24, 48, 10));
        sky.setMaterial(Daylight.light(new Material(am, "Shaders/Sky.j3md")));
        sky.setQueueBucket(RenderQueue.Bucket.Sky);
        sky.setCullHint(Spatial.CullHint.Never);
        sky.setShadowMode(RenderQueue.ShadowMode.Off);
        return sky;
    }

    static Geometry stream(AssetManager am, Valley valley, Heightfield ground) {
        MeshBuilder mb = new MeshBuilder();
        int across = 26;
        float step = 0.5f;
        int rows = Math.round(2 * Valley.INNER / step);
        int[] last = null;
        for (int r = 0; r <= rows; r++) {
            float z = r * step - Valley.INNER;
            float reach = valley.streamHalfWidth(z) + 3.2f;
            Vector3f flow = valley.streamFlow(z);
            int[] row = new int[across + 1];
            for (int i = 0; i <= across; i++) {
                float x = valley.streamX(z) + reach * (2f * i / across - 1);
                float depth = Valley.WATER_LEVEL - ground.height(x, z);
                row[i] = mb.vertex(x, Valley.WATER_LEVEL, z, flow.x, flow.y, flow.z,
                        Tint.hex(0xFFFFFF), 1, z, Math.max(depth, -0.2f));
            }
            if (last != null) {
                for (int i = 0; i < across; i++) {
                    mb.quad(last[i], row[i], row[i + 1], last[i + 1]);
                }
            }
            last = row;
        }
        Geometry g = new Geometry("Stream", mb.build());
        g.setMaterial(Daylight.light(new Material(am, "Shaders/Water.j3md")));
        g.setQueueBucket(RenderQueue.Bucket.Transparent);
        g.setShadowMode(RenderQueue.ShadowMode.Off);
        return g;
    }

    static Geometry motes(AssetManager am) {
        MeshBuilder mb = new MeshBuilder(false);
        Random rnd = new Random(12);
        for (int i = 0; i < 420; i++) {
            float x = rnd.nextFloat();
            float y = rnd.nextFloat();
            float z = rnd.nextFloat();
            int[] c = new int[4];
            for (int k = 0; k < 4; k++) {
                c[k] = mb.vertex(x, y, z, 0, 0, 0, Tint.hex(0xFFFFFF), 1, k == 1 || k == 2 ? 1 : 0, k >= 2 ? 1 : 0);
            }
            mb.quad(c[0], c[1], c[2], c[3]);
        }
        Geometry g = new Geometry("Motes", mb.build());
        g.setMaterial(Daylight.light(new Material(am, "Shaders/Motes.j3md")));
        g.setQueueBucket(RenderQueue.Bucket.Transparent);
        g.setCullHint(Spatial.CullHint.Never);
        g.setShadowMode(RenderQueue.ShadowMode.Off);
        return g;
    }
}
