package dev.freeframes.entity;

import com.mojang.renderpearl.api.buffers.GpuBuffer;

record MeshBuffer(GpuBuffer gpu) {
    static final int VERTICES = GpuBuffer.USAGE_VERTEX;
    static final int BONES = GpuBuffer.USAGE_MAP_WRITE | GpuBuffer.USAGE_UNIFORM_TEXEL_BUFFER;
}
