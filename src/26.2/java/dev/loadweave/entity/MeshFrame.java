package dev.loadweave.entity;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderSystem;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.system.MemoryUtil;

final class MeshFrame {
    private static final BoneBuffer placed = new BoneBuffer();
    private static ByteBuffer staging = MemoryUtil.memAlloc(1 << 16);
    final BoneBuffer bones = placed;
    final PoseCache poses = new PoseCache();
    private final List<MeshGroup.Batch> batches = new ArrayList<>();
    GpuBuffer boneBuffer;
    GpuBufferSlice instances;
    int mostIndices;

    void add(MeshGroup.Batch batch) {
        batches.add(batch);
    }

    void upload() {
        if (batches.isEmpty()) {
            bones.drop(bones.size());
            return;
        }
        int bytes = 0;
        for (var batch : batches) bytes += batch.data.size() * Integer.BYTES;
        if (staging.capacity() < bytes) staging = MemoryUtil.memRealloc(staging, Math.max(bytes, staging.capacity() * 2));
        staging.clear();
        var values = staging.asIntBuffer();
        for (var batch : batches) {
            batch.first = values.position() / MeshGroup.INSTANCE_INTS;
            values.put(batch.data.elements(), 0, batch.data.size());
            mostIndices = Math.max(mostIndices, batch.mesh.indices);
        }
        instances = RenderSystem.getDevice().createCommandEncoder().transientMemory()
            .uploadGpu(staging.limit(bytes), MeshPipelines.INSTANCE.getVertexSize(), GpuBuffer.USAGE_VERTEX);
        boneBuffer = BonePool.acquire(bones.size() * BoneBuffer.BYTES);
        try (var view = boneBuffer.map(false, true)) {
            bones.moveTo(view.data());
        }
    }
}
