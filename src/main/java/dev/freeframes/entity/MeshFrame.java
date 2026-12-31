package dev.freeframes.entity;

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
    MeshBuffer boneBuffer;
    MeshSlice instances;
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
            batch.start = values.position() * Integer.BYTES;
            values.put(batch.data.elements(), 0, batch.data.size());
            mostIndices = Math.max(mostIndices, batch.mesh.indices);
        }
        MeshPass.reserveIndices(mostIndices);
        instances = new MeshSlice(RenderSystem.getDevice().createCommandEncoder().transientMemory()
            .uploadGpu(staging.limit(bytes), MeshInput.INSTANCE_BYTES, MeshBuffer.VERTICES));
        boneBuffer = BonePool.acquire(bones.size() * BoneBuffer.BYTES);
        try (var view = boneBuffer.gpu().map(false, true)) {
            bones.moveTo(view.data());
        }
    }
}
