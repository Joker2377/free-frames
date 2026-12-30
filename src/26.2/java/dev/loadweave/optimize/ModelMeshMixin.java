package dev.loadweave.optimize;

import dev.loadweave.entity.MeshModel;
import dev.loadweave.entity.PartMesh;
import net.minecraft.client.model.Model;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(Model.class)
abstract class ModelMeshMixin implements MeshModel {
    @Unique private PartMesh loadweave$mesh;
    @Unique private int loadweave$generation = -1;

    @Override
    public PartMesh loadweave$mesh(int generation) {
        return loadweave$generation == generation ? loadweave$mesh : null;
    }

    @Override
    public void loadweave$mesh(int generation, PartMesh mesh) {
        loadweave$generation = generation;
        loadweave$mesh = mesh;
    }

    @Override
    public boolean loadweave$known(int generation) {
        return loadweave$generation == generation;
    }
}
