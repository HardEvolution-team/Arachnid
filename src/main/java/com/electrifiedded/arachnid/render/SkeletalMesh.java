package com.electrifiedded.arachnid.render;

import com.electrifiedded.arachnid.core.OriginalFiles;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.joml.Matrix4d;

/**
 * One .iksm mesh from the original jar plus its CPU skinning. Vertex influences are compacted on load
 * (zero weights dropped), so the per-frame loop only walks joints that really move the vertex.
 * Render thread only: the skinned arrays are reused by every call.
 */
public final class SkeletalMesh {
    public final String[] names;
    public final int[] parent;
    /** node rest transforms: translation xyz, rotation xyzw, scale xyz */
    public final float[][] trs;
    public final int[] jointNode;
    public final Matrix4d[] invBind;
    public final float[] uv;
    public final int[] idx;
    public final VertexStream buffer;
    /** joint with the largest weight, per vertex */
    public final int[] dominant;

    private final float[] pos, nrm;
    /** influences of vertex v are [first[v], first[v + 1]) */
    private final int[] first;
    private final int[] offset;
    private final float[] weight;

    public static SkeletalMesh load(String resource) {
        InputStream raw = OriginalFiles.open(resource);
        if (raw == null) throw new IllegalStateException("arachnid: original missing " + resource);
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(raw))) {
            return new SkeletalMesh(in);
        } catch (IOException | RuntimeException ex) {
            throw new IllegalStateException("arachnid: cannot load " + resource, ex);
        }
    }

    private SkeletalMesh(DataInputStream in) throws IOException {
        byte[] magic = new byte[4];
        in.readFully(magic);
        if (!"IKSM".equals(new String(magic, StandardCharsets.US_ASCII))) throw new IOException("bad magic");
        in.readInt(); // version

        int nodes = in.readInt();
        names = new String[nodes];
        parent = new int[nodes];
        trs = new float[nodes][10];
        for (int i = 0; i < nodes; i++) {
            byte[] name = new byte[in.readShort()];
            in.readFully(name);
            names[i] = new String(name, StandardCharsets.UTF_8);
            parent[i] = in.readInt();
            for (int k = 0; k < 10; k++) trs[i][k] = in.readFloat();
        }

        int joints = in.readInt();
        jointNode = new int[joints];
        invBind = new Matrix4d[joints];
        double[] m = new double[16];
        for (int j = 0; j < joints; j++) {
            jointNode[j] = in.readInt();
            for (int k = 0; k < 16; k++) m[k] = in.readFloat();
            invBind[j] = new Matrix4d().set(m);
        }

        int vertices = in.readInt();
        pos = new float[vertices * 3];
        nrm = new float[vertices * 3];
        uv = new float[vertices * 2];
        dominant = new int[vertices];
        first = new int[vertices + 1];
        int[] off = new int[vertices * 4];
        float[] wts = new float[vertices * 4];
        byte[] jts = new byte[4];
        float[] w = new float[4];
        int used = 0;
        for (int v = 0; v < vertices; v++) {
            for (int k = 0; k < 3; k++) pos[v * 3 + k] = in.readFloat();
            for (int k = 0; k < 3; k++) nrm[v * 3 + k] = in.readFloat();
            for (int k = 0; k < 2; k++) uv[v * 2 + k] = in.readFloat();
            in.readFully(jts);
            int best = 0;
            for (int k = 0; k < 4; k++) {
                w[k] = in.readFloat();
                if (w[k] > w[best]) best = k;
                if (w[k] > 0.0F) {
                    off[used] = (jts[k] & 255) * 12;
                    wts[used++] = w[k];
                }
            }
            dominant[v] = jts[best] & 255;
            first[v + 1] = used;
        }
        offset = java.util.Arrays.copyOf(off, used);
        weight = java.util.Arrays.copyOf(wts, used);

        idx = new int[in.readInt()];
        for (int i = 0; i < idx.length; i++) idx[i] = in.readInt();
        buffer = new VertexStream(pos.length, joints);
    }

    public int joints() { return jointNode.length; }

    public float[] restPositions() { return pos; }

    /** @param joint skinning matrix (world * inverse bind) of every joint; result is {positions, normals} */
    public float[][] skin(Matrix4d[] joint) {
        float[] m = buffer.matrices;
        for (int j = 0, o = 0; j < jointNode.length; j++, o += 12) {
            Matrix4d t = joint[j];
            m[o] = (float) t.m00(); m[o + 1] = (float) t.m10(); m[o + 2] = (float) t.m20(); m[o + 3] = (float) t.m30();
            m[o + 4] = (float) t.m01(); m[o + 5] = (float) t.m11(); m[o + 6] = (float) t.m21(); m[o + 7] = (float) t.m31();
            m[o + 8] = (float) t.m02(); m[o + 9] = (float) t.m12(); m[o + 10] = (float) t.m22(); m[o + 11] = (float) t.m32();
        }
        float[] outPos = buffer.pose[0], outNrm = buffer.pose[1];
        int end = 0;
        for (int v = 0, c = 0; v < dominant.length; v++, c += 3) {
            float px = pos[c], py = pos[c + 1], pz = pos[c + 2];
            float nx = nrm[c], ny = nrm[c + 1], nz = nrm[c + 2];
            float ox = 0, oy = 0, oz = 0, qx = 0, qy = 0, qz = 0;
            int i = end;
            end = first[v + 1];
            for (; i < end; i++) {
                int o = offset[i];
                float w = weight[i];
                float a = m[o], b = m[o + 1], d = m[o + 2];
                float e = m[o + 4], f = m[o + 5], g = m[o + 6];
                float h = m[o + 8], k = m[o + 9], l = m[o + 10];
                ox += w * (a * px + b * py + d * pz + m[o + 3]);
                oy += w * (e * px + f * py + g * pz + m[o + 7]);
                oz += w * (h * px + k * py + l * pz + m[o + 11]);
                qx += w * (a * nx + b * ny + d * nz);
                qy += w * (e * nx + f * ny + g * nz);
                qz += w * (h * nx + k * ny + l * nz);
            }
            float len = (float) Math.sqrt(qx * qx + qy * qy + qz * qz);
            if (len > 1.0E-6F) {
                float inv = 1.0F / len;
                qx *= inv; qy *= inv; qz *= inv;
            }
            outPos[c] = ox; outPos[c + 1] = oy; outPos[c + 2] = oz;
            outNrm[c] = qx; outNrm[c + 1] = qy; outNrm[c + 2] = qz;
        }
        return buffer.pose;
    }
}
