package dev.loadweave.optimize;

import dev.loadweave.entity.PartAccess;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ModelPart.class)
abstract class PartAccessMixin implements PartAccess {
    @Shadow @Final private List<ModelPart.Cube> cubes;
    @Shadow @Final private Map<String, ModelPart> children;

    @Override
    public List<ModelPart.Cube> loadweave$cubes() {
        return cubes;
    }

    @Override
    public Map<String, ModelPart> loadweave$children() {
        return children;
    }
}
