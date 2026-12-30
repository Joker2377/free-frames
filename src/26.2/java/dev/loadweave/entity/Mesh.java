package dev.loadweave.entity;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderSystem;
import java.nio.ByteBuffer;
import java.util.function.Consumer;
import org.joml.Vector3fc;
import org.lwjgl.system.MemoryUtil;

final class Mesh {
    static final int QUAD_VERTICES = 4;
    private static final int QUAD_INDICES = 6;
    final GpuBuffer vertices;
    final int indices;

    Mesh(int quads, Consumer<ByteBuffer> writer) {
        var data = MemoryUtil.memAlloc(quads * QUAD_VERTICES * MeshPipelines.VERTEX.getVertexSize());
        try {
            writer.accept(data);
            vertices = RenderSystem.getDevice().createBuffer(() -> "LoadWeave mesh", GpuBuffer.USAGE_VERTEX, data.flip());
            indices = quads * QUAD_INDICES;
        } finally {
            MemoryUtil.memFree(data);
        }
    }

    static void vertex(ByteBuffer out, float x, float y, float z, float u, float v, Vector3fc normal, int bone) {
        out.putFloat(x).putFloat(y).putFloat(z).putFloat(u).putFloat(v);
        out.put(signed(normal.x())).put(signed(normal.y())).put(signed(normal.z())).put((byte) 0).putInt(bone);
    }

    private static byte signed(float value) {
        return (byte) Math.round(Math.clamp(value, -1, 1) * 127);
    }

    void close() {
        vertices.close();
    }
}
