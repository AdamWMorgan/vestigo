package game.world;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;

import java.util.List;
import java.util.stream.IntStream;

/** Chunked meadow plus a coarse ring of enclosing hills. */
final class TerrainBuilder {
    private static final int CHUNKS = 8;
    private static final int CELLS = (Heightfield.SIZE - 1) / CHUNKS;
    private static final float OUTER = 640;
    private static final float OUTER_CELL = 8;

    private final Valley valley;
    private final Heightfield ground;
    private Material turf;

    TerrainBuilder(Valley valley, Heightfield ground) {
        this.valley = valley;
        this.ground = ground;
    }

    Node build(AssetManager am, DigMap digs) {
        turf = Materials.painterly(am, "Terrain");
        turf.setTexture("DigMap", digs.texture());
        turf.setVector4("DigBounds", digs.bounds());

        Node node = new Node("Terrain");
        List<Mesh> chunks = IntStream.range(0, CHUNKS * CHUNKS).parallel()
                .mapToObj(c -> chunk(c % CHUNKS, c / CHUNKS)).toList();
        for (Mesh mesh : chunks) {
            node.attachChild(receive(new Geometry("Turf", mesh), turf));
        }
        node.attachChild(receive(new Geometry("Hills", hills()), Materials.painterly(am, "Hills")));
        return node;
    }

    Material turf() {
        return turf;
    }

    private static Geometry receive(Geometry g, Material m) {
        g.setMaterial(m);
        g.setShadowMode(RenderQueue.ShadowMode.Receive);
        return g;
    }

    private Mesh chunk(int cx, int cz) {
        MeshBuilder mb = new MeshBuilder();
        int[][] v = new int[CELLS + 1][CELLS + 1];
        for (int j = 0; j <= CELLS; j++) {
            for (int i = 0; i <= CELLS; i++) {
                int gi = cx * CELLS + i;
                int gj = cz * CELLS + j;
                float x = Heightfield.coord(gi);
                float z = Heightfield.coord(gj);
                Vector3f n = new Vector3f(ground.at(gi - 1, gj) - ground.at(gi + 1, gj),
                        2 * Heightfield.CELL, ground.at(gi, gj - 1) - ground.at(gi, gj + 1)).normalizeLocal();
                v[i][j] = mb.vertex(x, ground.at(gi, gj), z, n.x, n.y, n.z,
                        valley.grassTint(x, z), valley.bareness(x, z), 0, 0);
            }
        }
        for (int j = 0; j < CELLS; j++) {
            for (int i = 0; i < CELLS; i++) {
                mb.quad(v[i][j], v[i][j + 1], v[i + 1][j + 1], v[i + 1][j]);
            }
        }
        return mb.build();
    }

    private Mesh hills() {
        MeshBuilder mb = new MeshBuilder();
        int n = Math.round(2 * OUTER / OUTER_CELL);
        int[][] v = new int[n + 1][n + 1];
        for (int j = 0; j <= n; j++) {
            for (int i = 0; i <= n; i++) {
                float x = i * OUTER_CELL - OUTER;
                float z = j * OUTER_CELL - OUTER;
                float reach = Math.max(Math.abs(x), Math.abs(z));
                if (reach < Valley.INNER - OUTER_CELL * 1.5f) {
                    v[i][j] = -1;
                    continue;
                }
                float h = valley.height(x, z) - (reach < Valley.INNER - 1 ? 3 : 0.04f);
                float e = 4;
                Vector3f nrm = new Vector3f(valley.height(x - e, z) - valley.height(x + e, z), 2 * e,
                        valley.height(x, z - e) - valley.height(x, z + e)).normalizeLocal();
                v[i][j] = mb.vertex(x, h, z, nrm.x, nrm.y, nrm.z, valley.grassTint(x, z), 0, 0, 0);
            }
        }
        for (int j = 0; j < n; j++) {
            for (int i = 0; i < n; i++) {
                if (v[i][j] >= 0 && v[i][j + 1] >= 0 && v[i + 1][j + 1] >= 0 && v[i + 1][j] >= 0) {
                    mb.quad(v[i][j], v[i][j + 1], v[i + 1][j + 1], v[i + 1][j]);
                }
            }
        }
        return mb.build();
    }
}
