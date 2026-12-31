package dev.freeframes.optimize;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import dev.freeframes.entity.MeshShader;
import dev.freeframes.entity.MeshSources;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ShaderManager.Configs.class)
abstract class MeshSourceMixin {
    @WrapMethod(method = "getShader")
    private String freeframes$rewrite(Identifier id, ShaderType type, Operation<String> original) {
        return MeshSources.isOwn(id, type) ? MeshShader.rewrite(original.call(MeshSources.original(id), type), true) : original.call(id, type);
    }
}
