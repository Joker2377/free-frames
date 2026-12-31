package dev.freeframes.entity;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

enum MeshInput {
    MESH_POSITION(0, "MeshPosition", "vec3", "RGB32_FLOAT", 12),
    MESH_UV(0, "MeshUV", "vec2", "RG32_FLOAT", 8),
    MESH_NORMAL(0, "MeshNormal", "vec3", "RGB32_FLOAT", 12),
    MESH_BONE(0, "MeshBone", "int", "R32_SINT", 4),
    INSTANCE_COLOR(1, "InstanceColor", "vec4", "RGBA8_UNORM", 4),
    INSTANCE_OVERLAY(1, "InstanceOverlay", "ivec2", "RG16_SINT", 4),
    INSTANCE_LIGHT(1, "InstanceLight", "ivec2", "RG16_SINT", 4),
    INSTANCE_BONES(1, "InstanceBones", "int", "R32_SINT", 4),
    INSTANCE_SPRITE(1, "InstanceSprite", "vec4", "RGBA32_FLOAT", 16);

    static final int VERTEX_BYTES = bytes(0);
    static final int INSTANCE_BYTES = bytes(1);
    private final int buffer;
    final String attribute;
    private final String type;
    final String format;
    private final int bytes;

    MeshInput(int buffer, String attribute, String type, String format, int bytes) {
        this.buffer = buffer;
        this.attribute = attribute;
        this.type = type;
        this.format = format;
        this.bytes = bytes;
    }

    static List<MeshInput> of(int buffer) {
        return Arrays.stream(values()).filter(input -> input.buffer == buffer).toList();
    }

    private static int bytes(int buffer) {
        return of(buffer).stream().mapToInt(input -> input.bytes).sum();
    }

    static String declarations(boolean located) {
        return Arrays.stream(values()).map(input -> (located ? "layout(location = " + input.ordinal() + ") in " : "in ") + input.type + " " + input.attribute + ";\n")
            .collect(Collectors.joining());
    }
}
