package dev.freeframes.optimize;

import dev.freeframes.entity.PartAccess;
import dev.freeframes.entity.PartMesh;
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
    @Unique private PartMesh freeframes$mesh;
    @Unique private int freeframes$generation = -1;

    @Override
    public List<ModelPart.Cube> freeframes$cubes() {
        return cubes;
    }

    @Override
    public Map<String, ModelPart> freeframes$children() {
        return children;
    }

    @Override
    public boolean freeframes$known(int generation) {
        return freeframes$generation == generation;
    }

    @Override
    public PartMesh freeframes$mesh() {
        return freeframes$mesh;
    }

    @Override
    public void freeframes$mesh(int generation, PartMesh mesh) {
        freeframes$generation = generation;
        freeframes$mesh = mesh;
    }
}
