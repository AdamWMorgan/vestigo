package game.world;

import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Spatial;
import com.jme3.scene.VertexBuffer;
import com.jme3.util.BufferUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Cuts models off at the edge of a trench, so that a wall running on under the turf stays out of the trench next door. */
final class Clip {
    private Clip() {
    }

    /** Leaves only what lies inside the trench, give or take a margin. The model must already stand where it belongs. */
    static void toTrench(Spatial model, TrenchSite site, float margin) {
        model.updateGeometricState();
        model.depthFirstTraversal(s -> {
            if (s instanceof Geometry g && g.getMesh().getMode() == Mesh.Mode.Triangles) {
                clip(g, site, margin);
            }
        });
        // Measuring it settled its lights as well, and in a trench just back from a save there are none above it yet.
        model.forceRefresh(true, true, true);
    }

    private static void clip(Geometry g, TrenchSite site, float margin) {
        Mesh mesh = g.getMesh();
        int vertices = mesh.getVertexCount();
        float[][] beyond = new float[vertices][4]; // how far past each of the four sides
        boolean whole = true;
        VertexBuffer positions = mesh.getBuffer(VertexBuffer.Type.Position);
        Vector3f p = new Vector3f();
        for (int v = 0; v < vertices; v++) {
            p.set(number(positions, v, 0), number(positions, v, 1), number(positions, v, 2));
            g.localToWorld(p, p);
            var at = site.toLocal(p.x, p.z);
            beyond[v][0] = at.x - site.halfX() - margin;
            beyond[v][1] = -at.x - site.halfX() - margin;
            beyond[v][2] = at.y - site.halfZ() - margin;
            beyond[v][3] = -at.y - site.halfZ() - margin;
            for (float b : beyond[v]) {
                whole &= b <= 0;
            }
        }
        if (whole) {
            return;
        }
        List<VertexBuffer> kinds = new ArrayList<>();
        for (VertexBuffer b : mesh.getBufferList()) {
            if (b.getBufferType() != VertexBuffer.Type.Index && b.getNumElements() == vertices) {
                kinds.add(b);
            }
        }
        // Every corner is a row of numbers: the four distances, then whatever the mesh keeps for each vertex.
        int width = 4 + kinds.stream().mapToInt(VertexBuffer::getNumComponents).sum();
        List<float[]> corners = new ArrayList<>();
        for (int t = 0; t < mesh.getTriangleCount(); t++) {
            int[] face = new int[3];
            mesh.getTriangle(t, face);
            List<float[]> shape = new ArrayList<>();
            for (int v : face) {
                float[] row = Arrays.copyOf(beyond[v], width);
                int n = 4;
                for (VertexBuffer b : kinds) {
                    for (int c = 0; c < b.getNumComponents(); c++) {
                        row[n++] = number(b, v, c);
                    }
                }
                shape.add(row);
            }
            for (int side = 0; side < 4 && !shape.isEmpty(); side++) {
                shape = cut(shape, side);
            }
            for (int i = 1; i + 1 < shape.size(); i++) {
                corners.add(shape.get(0));
                corners.add(shape.get(i));
                corners.add(shape.get(i + 1));
            }
        }
        if (corners.isEmpty()) {
            g.removeFromParent();
            return;
        }
        Mesh rest = new Mesh();
        int from = 4;
        for (VertexBuffer b : kinds) {
            int size = b.getNumComponents();
            float[] all = new float[corners.size() * size];
            for (int i = 0; i < corners.size(); i++) {
                System.arraycopy(corners.get(i), from, all, i * size, size);
            }
            rest.setBuffer(b.getBufferType(), size, BufferUtils.createFloatBuffer(all));
            from += size;
        }
        int[] order = new int[corners.size()];
        Arrays.setAll(order, i -> i);
        rest.setBuffer(VertexBuffer.Type.Index, 3, BufferUtils.createIntBuffer(order));
        rest.updateBound();
        g.setMesh(rest);
    }

    private static List<float[]> cut(List<float[]> shape, int side) {
        List<float[]> left = new ArrayList<>();
        for (int i = 0; i < shape.size(); i++) {
            float[] a = shape.get(i);
            float[] b = shape.get((i + 1) % shape.size());
            if (a[side] <= 0) {
                left.add(a);
            }
            if (a[side] <= 0 != b[side] <= 0) {
                float t = a[side] / (a[side] - b[side]);
                float[] edge = new float[a.length];
                for (int k = 0; k < edge.length; k++) {
                    edge[k] = a[k] + (b[k] - a[k]) * t;
                }
                left.add(edge);
            }
        }
        return left;
    }

    /** As the shader would see it: packed colours come out between 0 and 1. */
    private static float number(VertexBuffer b, int vertex, int component) {
        Object n = b.getElementComponent(vertex, component);
        if (n instanceof Byte packed && b.isNormalized()) {
            return b.getFormat() == VertexBuffer.Format.Byte ? Math.max(-1, packed / 127f) : (packed & 255) / 255f;
        }
        return ((Number) n).floatValue();
    }
}
