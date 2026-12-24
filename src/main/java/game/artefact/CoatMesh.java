package game.artefact;

import com.jme3.math.Triangle;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.VertexBuffer;
import com.jme3.util.BufferUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Bakes any model, however many parts it has, into one skin in the model's own unit space.
 * Corners that touch are welded and share a normal, so soil can swell outwards without
 * splitting at hard edges. Needs only positions: no texture coordinates, no normals.
 */
final class CoatMesh {
    private static final float WELD = 1 / 4096f;

    private CoatMesh() {
    }

    /** @param parts geometries under an untransformed holder whose world transforms are up to date */
    static Mesh bake(List<Geometry> parts) {
        List<Vector3f> points = new ArrayList<>();
        List<Vector3f> normals = new ArrayList<>();
        Map<Long, Integer> welded = new HashMap<>();
        int[] index = new int[3072];
        int used = 0;
        Triangle t = new Triangle();
        Vector3f[] corner = {new Vector3f(), new Vector3f(), new Vector3f()};
        for (Geometry part : parts) {
            Mesh mesh = part.getMesh();
            for (int i = 0; i < mesh.getTriangleCount(); i++) {
                mesh.getTriangle(i, t);
                part.localToWorld(t.get1(), corner[0]);
                part.localToWorld(t.get2(), corner[1]);
                part.localToWorld(t.get3(), corner[2]);
                Vector3f facing = corner[1].subtract(corner[0]).crossLocal(corner[2].subtract(corner[0]));
                if (facing.lengthSquared() < 1e-16f) {
                    continue;
                }
                if (used + 3 > index.length) {
                    index = Arrays.copyOf(index, index.length * 2);
                }
                for (Vector3f c : corner) {
                    long key = cell(c.x) << 40 | cell(c.y) << 20 | cell(c.z);
                    Integer at = welded.get(key);
                    if (at == null) {
                        at = points.size();
                        welded.put(key, at);
                        points.add(c.clone());
                        normals.add(new Vector3f());
                    }
                    normals.get(at).addLocal(facing);
                    index[used++] = at;
                }
            }
        }
        for (int i = 0; i < normals.size(); i++) {
            Vector3f n = normals.get(i);
            if (n.lengthSquared() < 1e-18f) { // two skins back to back: any outward direction will do
                n.set(points.get(i));
            }
            n.normalizeLocal();
        }
        Mesh coat = new Mesh();
        coat.setBuffer(VertexBuffer.Type.Position, 3, BufferUtils.createFloatBuffer(points.toArray(new Vector3f[0])));
        coat.setBuffer(VertexBuffer.Type.Normal, 3, BufferUtils.createFloatBuffer(normals.toArray(new Vector3f[0])));
        coat.setBuffer(VertexBuffer.Type.Index, 3, BufferUtils.createIntBuffer(Arrays.copyOf(index, used)));
        coat.updateCounts();
        coat.updateBound();
        return coat;
    }

    private static long cell(float v) {
        return Math.round((v + 2) / WELD) & 0xFFFFF;
    }
}
