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
        var result = MeshShader.rewrite("#version 330\nin vec3 Position;\nin vec4 Color;\nin vec2 UV0;\nin ivec2 UV1;\nin ivec2 UV2;\nin vec3 Normal;\n" + MAIN, false);
        assertNotNull(result);
        assertFalse(result.contains("in vec3 Position;"));
        assertTrue(result.contains("\nvec3 Position;"));
        assertTrue(result.contains("void freeframes_original()"));
        assertTrue(result.indexOf("Normal = facing()") < result.lastIndexOf("freeframes_original();"));
    }

    @Test
    void onlyFillsWhatTheShaderReads() {
        assertFalse(MeshShader.rewrite("in vec3 Position;\n" + MAIN, false).contains("Color ="));
    }

    @Test
    void acceptsAVoidParameterList() {
        assertNotNull(MeshShader.rewrite("in vec3 Position;\nvoid main(void) {}\n", false));
    }

    @Test
    void keepsTheDepthOfAllLayersEqual() {
        var result = MeshShader.rewrite("in vec3 Position;\n" + MAIN, false);
        assertTrue(result.indexOf("invariant gl_Position;") < result.indexOf("gl_Position = "));
        assertEquals(result.indexOf("invariant"), result.lastIndexOf("invariant"));
        assertFalse(MeshShader.rewrite("invariant gl_Position;\nin vec3 Position;\n" + MAIN, false).contains("invariant gl_Position;\n\nvoid"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "in vec3 Position;\nin vec4 Tangent;\n" + MAIN,
        "layout(location = 0) in vec3 Position;\n" + MAIN,
        "in vec3 Position;\nin vec2 UV3;\n" + MAIN,
        "in vec3 Position;\nint corner = gl_VertexID;\n" + MAIN,
        "in vec3 Position;\nint copy = gl_InstanceID;\n" + MAIN,
        "in vec3 Position;\n",
        MAIN})
    void refusesShadersItDoesNotUnderstand(String source) {
        assertNull(MeshShader.rewrite(source, false));
    }

    @Test
    void refusesAMissingShader() {
        assertNull(MeshShader.rewrite(null, false));
    }

    @Test
    void replacesInputsWithLocations() {
        var result = MeshShader.rewrite("layout(location = 0) in vec3 Position;\nlayout(location = 6) in vec3 Normal;\nlayout(location = 0) out vec4 color;\n" + MAIN, true);
        assertFalse(result.contains(") in vec3 Position;"));
        assertFalse(result.contains(") in vec3 Normal;"));
        assertTrue(result.contains("layout(location = 0) out vec4 color;"));
        for (var input : MeshInput.values()) {
            assertEquals(1, result.split("location = " + input.ordinal() + "\\) in ", -1).length - 1);
            assertTrue(result.contains(" " + input.attribute + ";"));
        }
    }

    @Test
    void keepsOnlyTheOptionalInput() {
        String shader = "layout(location = 0) in vec3 Position;\nlayout(location = 5) in vec2 %s;\n" + MAIN;
        assertNotNull(MeshShader.rewrite(shader.formatted("UV3"), true));
        assertNull(MeshShader.rewrite(shader.formatted("Tangent"), true));
        assertFalse(MeshShader.fills("UV3"));
    }

    @Test
    void describesTheBuffersItReads() {
        assertEquals(36, MeshInput.VERTEX_BYTES);
        assertEquals(32, MeshInput.INSTANCE_BYTES);
    }
}
