package dev.freeframes.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MeshShaderTest {
    private static final String MAIN = "void main() { gl_Position = vec4(Position, 1.0); }\n";

    @Test
    void replacesEveryKnownInput() {
        var result = MeshShader.rewrite("#version 330\nin vec3 Position;\nin vec4 Color;\nin vec2 UV0;\nin ivec2 UV1;\nin ivec2 UV2;\nin vec3 Normal;\n" + MAIN);
        assertNotNull(result);
        assertFalse(result.contains("in vec3 Position;"));
        assertTrue(result.contains("\nvec3 Position;"));
        assertTrue(result.contains("void freeframes_original()"));
        assertTrue(result.indexOf("Normal = facing()") < result.lastIndexOf("freeframes_original();"));
    }

    @Test
    void onlyFillsWhatTheShaderReads() {
        assertFalse(MeshShader.rewrite("in vec3 Position;\n" + MAIN).contains("Color ="));
    }

    @Test
    void acceptsAVoidParameterList() {
        assertNotNull(MeshShader.rewrite("in vec3 Position;\nvoid main(void) {}\n"));
    }

    @Test
    void keepsTheDepthOfAllLayersEqual() {
        var result = MeshShader.rewrite("in vec3 Position;\n" + MAIN);
        assertTrue(result.indexOf("invariant gl_Position;") < result.indexOf("gl_Position = "));
        assertEquals(result.indexOf("invariant"), result.lastIndexOf("invariant"));
        assertFalse(MeshShader.rewrite("invariant gl_Position;\nin vec3 Position;\n" + MAIN).contains("invariant gl_Position;\n\nvoid"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "in vec3 Position;\nin vec4 Tangent;\n" + MAIN,
        "layout(location = 0) in vec3 Position;\n" + MAIN,
        "in vec3 Position;\nint corner = gl_VertexID;\n" + MAIN,
        "in vec3 Position;\nint copy = gl_InstanceID;\n" + MAIN,
        "in vec3 Position;\n",
        MAIN})
    void refusesShadersItDoesNotUnderstand(String source) {
        assertNull(MeshShader.rewrite(source));
    }

    @Test
    void refusesAMissingShader() {
        assertNull(MeshShader.rewrite(null));
    }
}
