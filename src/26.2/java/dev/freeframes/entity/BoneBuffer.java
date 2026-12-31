package dev.freeframes.entity;

import java.nio.ByteBuffer;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

final class BoneBuffer {
    static final int TEXELS = 3;
    static final int BYTES = TEXELS * 16;
    private static final int MAX_BONES = 65536 / TEXELS;
    private ByteBuffer data = MemoryUtil.memAlloc(512 * BYTES);
    private long address = MemoryUtil.memAddress(data);
    private int size;

    int reserve(int bones) {
        if (size + bones > MAX_BONES) return -1;
        while ((size + bones) * BYTES > data.capacity()) {
            data = MemoryUtil.memRealloc(data, data.capacity() * 2);
            address = MemoryUtil.memAddress(data);
        }
        int start = size;
        size += bones;
        return start;
    }

    void drop(int bones) {
        size -= bones;
    }

    int size() {
        return size;
    }

    void hide(int bone) {
        MemoryUtil.memSet(address + (long) bone * BYTES, 0, BYTES);
    }

    void put(int bone, Matrix4f place) {
        long at = address + (long) bone * BYTES;
        row(at, place.m00(), place.m10(), place.m20(), place.m30());
        row(at + 16, place.m01(), place.m11(), place.m21(), place.m31());
        row(at + 32, place.m02(), place.m12(), place.m22(), place.m32());
    }

    private static void row(long at, float x, float y, float z, float w) {
        MemoryUtil.memPutFloat(at, x);
        MemoryUtil.memPutFloat(at + 4, y);
        MemoryUtil.memPutFloat(at + 8, z);
        MemoryUtil.memPutFloat(at + 12, w);
    }

    void moveTo(ByteBuffer target) {
        MemoryUtil.memCopy(address, MemoryUtil.memAddress(target), (long) size * BYTES);
        size = 0;
    }
}
