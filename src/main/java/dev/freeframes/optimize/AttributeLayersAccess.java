package dev.freeframes.optimize;

import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.world.attribute.EnvironmentAttributeSystem$ValueSampler")
public interface AttributeLayersAccess {
    @Accessor("layers")
    List<?> freeframes$layers();
}
