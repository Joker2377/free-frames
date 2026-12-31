package dev.freeframes.optimize;

import java.util.Map;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EnvironmentAttributeSystem.class)
public interface AttributeSystemAccess {
    @Accessor("attributeSamplers")
    Map<EnvironmentAttribute<?>, ?> freeframes$samplers();
}
