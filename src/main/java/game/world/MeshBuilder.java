package game.world;

import com.jme3.math.Vector3f;
import com.jme3.scene.Mesh;
import com.jme3.scene.VertexBuffer;
import com.jme3.util.BufferUtils;

import java.nio.ByteBuffer;
import java.util.Arrays;

/** Growable triangle soup with position, normal, sRGB tint and one free texcoord pair. */
public final class MeshBuilder {
    private final boolean withNormals;
    private float[] pos = new float[3072];
    private float[] nrm;
    private float[] uv = new float[2048];
    private byte[] col = new byte[4096];
    private int[] idx = new int[6144];
    private int vertices;
    private int indices;

    public MeshBuilder() {
        this(true);
    }

    public MeshBuilder(boolean withNormals) {
        this.withNormals = withNormals;
        this.nrm = withNormals ? new float[3072] : null;
    }

    public int vertex(Vector3f p, Vector3f n, Tint c, float alpha, float u, float v) {
        return vertex(p.x, p.y, p.z, n.x, n.y, n.z, c, alpha, u, v);
    }

    public int vertex(float x, float y, float z, float nx, float ny, float nz,
                      Tint c, float alpha, float u, float v) {
        if (vertices * 3 + 3 > pos.length) {
            pos = Arrays.copyOf(pos, pos.length * 2);
            uv = Arrays.copyOf(uv, uv.length * 2);
            col = Arrays.copyOf(col, col.length * 2);
            if (withNormals) {
                nrm = Arrays.copyOf(nrm, nrm.length * 2);
            }
        }
        int i3 = vertices * 3;
        pos[i3] = x;
        pos[i3 + 1] = y;
        pos[i3 + 2] = z;
        if (withNormals) {
            nrm[i3] = nx;
            nrm[i3 + 1] = ny;
            nrm[i3 + 2] = nz;
        }
        int i2 = vertices * 2;
        uv[i2] = u;
        uv[i2 + 1] = v;
        int i4 = vertices * 4;
        col[i4] = unorm(c.r());
        col[i4 + 1] = unorm(c.g());
        col[i4 + 2] = unorm(c.b());
        col[i4 + 3] = unorm(alpha);
        return vertices++;
    }

    private static byte unorm(float f) {
        return (byte) Math.round(Math.max(0, Math.min(1, f)) * 255);
    }

    public void tri(int a, int b, int c) {
        if (indices + 3 > idx.length) {
            idx = Arrays.copyOf(idx, idx.length * 2);
        }
        idx[indices++] = a;
        idx[indices++] = b;
        idx[indices++] = c;
    }

    /** Counter-clockwise quad. */
    public void quad(int a, int b, int c, int d) {
        tri(a, b, c);
        tri(a, c, d);
    }

    public boolean isEmpty() {
        return indices == 0;
    }

    public Mesh build() {
        Mesh mesh = new Mesh();
        mesh.setBuffer(VertexBuffer.Type.Position, 3,
                BufferUtils.createFloatBuffer(Arrays.copyOf(pos, vertices * 3)));
        if (withNormals) {
            mesh.setBuffer(VertexBuffer.Type.Normal, 3,
                    BufferUtils.createFloatBuffer(Arrays.copyOf(nrm, vertices * 3)));
        }
        mesh.setBuffer(VertexBuffer.Type.TexCoord, 2,
                BufferUtils.createFloatBuffer(Arrays.copyOf(uv, vertices * 2)));
        ByteBuffer colours = BufferUtils.createByteBuffer(vertices * 4);
        colours.put(col, 0, vertices * 4).flip();
        mesh.setBuffer(VertexBuffer.Type.Color, 4, colours);
        mesh.getBuffer(VertexBuffer.Type.Color).setNormalized(true);
        mesh.setBuffer(VertexBuffer.Type.Index, 3,
                BufferUtils.createIntBuffer(Arrays.copyOf(idx, indices)));
        mesh.updateCounts();
        mesh.updateBound();
        mesh.setStatic();
        return mesh;
    }
}
