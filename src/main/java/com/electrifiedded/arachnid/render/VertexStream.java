package com.electrifiedded.arachnid.render;

import com.electrifiedded.archaiclib.modern.client.MeshEmitter;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexFormat;
import org.lwjgl.opengl.GL11;

import java.nio.ByteOrder;

/** Render-thread scratch space. Each pose is consumed before skinning the next entity. */
public final class VertexStream {
    public final float[][] pose;
    public final float[] matrices;
    private ByteBuffer vertices;
    private IntBuffer elements;

    VertexStream(int coordinates, int joints) {
        pose = new float[][]{new float[coordinates], new float[coordinates]};
        matrices = new float[joints * 12];
    }

    public void draw(float[][] sk, float[] uv, int[] indices, float r, float g, float b, float a,
              int[] light, int[] dominant) {
        VertexFormat format = light == null ? DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL : MeshEmitter.LIT;
        int stride = light == null ? 7 : 8;
        if (ByteOrder.nativeOrder() != ByteOrder.LITTLE_ENDIAN || format.getSize() != stride * 4) {
            if (light == null) MeshEmitter.triangles(sk[0], sk[1], uv, indices, r, g, b, a, null);
            else MeshEmitter.trianglesLit(sk[0], sk[1], uv, indices, r, g, b, a, light, dominant);
            return;
        }

        // Each buffer belongs to one mesh. Topology and UVs are pose-independent.
        int count = sk[0].length / 3;
        int bytes = format.getSize();
        if (vertices == null) {
            elements = ByteBuffer.allocateDirect(indices.length * 4).order(ByteOrder.nativeOrder()).asIntBuffer();
            elements.put(indices).flip();
            vertices = ByteBuffer.allocateDirect(count * bytes).order(ByteOrder.nativeOrder());
            for (int v = 0; v < count; v++) {
                vertices.putFloat(v * bytes + 12, uv[v * 2]);
                vertices.putFloat(v * bytes + 16, uv[v * 2 + 1]);
            }
        }
        int color = (int)(r * 255) & 255 | ((int)(g * 255) & 255) << 8
                | ((int)(b * 255) & 255) << 16 | (int)(a * 255) << 24;
        float[] p = sk[0], n = sk[1];
        for (int v = 0; v < count; v++) {
            int i = v * bytes;
            int j = v * 3;
            vertices.putFloat(i, p[j]);
            vertices.putFloat(i + 4, p[j + 1]);
            vertices.putFloat(i + 8, p[j + 2]);
            vertices.putInt(i + 20, color);
            if (light != null) vertices.putInt(i + 24, light[dominant[v]]);
            vertices.putInt(i + bytes - 4, (int)(n[j] * 127) & 255 | ((int)(n[j + 1] * 127) & 255) << 8
                    | ((int)(n[j + 2] * 127) & 255) << 16);
        }
        int enabled = 0;
        try {
            for (; enabled < format.getElementCount(); enabled++) {
                format.getElement(enabled).getUsage().preDraw(format, enabled, bytes, vertices);
            }
            GL11.glDrawElements(GL11.GL_TRIANGLES, elements);
        } finally {
            for (int i = 0; i < enabled; i++) {
                format.getElement(i).getUsage().postDraw(format, i, bytes, vertices);
            }
        }
    }
}
