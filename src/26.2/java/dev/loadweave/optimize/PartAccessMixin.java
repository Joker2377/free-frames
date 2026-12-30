package dev.loadweave.optimize;

import dev.loadweave.entity.PartAccess;
import dev.loadweave.entity.PartMesh;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ModelPart.class)
abstract class PartAccessMixin implements PartAccess {
    @Shadow @Final private List<ModelPart.Cube> cubes;
    @Shadow @Final private Map<String, ModelPart> children;
    @Unique private PartMesh loadweave$mesh;
    @Unique private int loadweave$generation = -1;

    @Override
    public List<ModelPart.Cube> loadweave$cubes() {
        return cubes;
    }

    @Override
    public Map<String, ModelPart> loadweave$children() {
        return children;
    }

    @Override
    public boolean loadweave$known(int generation) {
        return loadweave$generation == generation;
    }

    @Override
    public PartMesh loadweave$mesh() {
        return loadweave$mesh;
    }

    @Override
    public void loadweave$mesh(int generation, PartMesh mesh) {
        loadweave$generation = generation;
        loadweave$mesh = mesh;
    }
}
