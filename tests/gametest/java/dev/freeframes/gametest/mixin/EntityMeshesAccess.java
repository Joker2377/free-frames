package dev.freeframes.gametest.mixin;

import dev.freeframes.entity.EntityMeshes;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = EntityMeshes.class, remap = false)
public interface EntityMeshesAccess {
    @Accessor("failed")
    static void freeframes$failed(boolean failed) {
        throw new AssertionError();
    }

    @Accessor("meshes")
    static List<?> freeframes$meshes() {
        throw new AssertionError();
    }
}
