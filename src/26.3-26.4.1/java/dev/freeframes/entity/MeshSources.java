package dev.freeframes.entity;

import com.mojang.renderpearl.api.pipeline.ShaderType;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;

public final class MeshSources {
    private static ShaderManager.Configs current;

    private MeshSources() {}

    public static void use(ShaderManager.Configs sources) {
        current = sources;
    }

    static boolean usable(Identifier vertex, Identifier fragment) {
        if (current == null || current.getShader(vertex, ShaderType.VERTEX) == null) return false;
        String source = current.getShader(fragment, ShaderType.FRAGMENT);
        return source != null && !source.contains("gl_PrimitiveID");
    }

    public static boolean isOwn(Identifier shader, ShaderType type) {
        return type == ShaderType.VERTEX && shader.getNamespace().equals("freeframes");
    }

    public static Identifier original(Identifier shader) {
        return Identifier.withDefaultNamespace(shader.getPath());
    }
}
