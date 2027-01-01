package dev.freeframes.optimize;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.freeframes.Feature;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(InterpolationHandler.class)
abstract class MotionMixin {
    @WrapOperation(method = "interpolate", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/Level;noCollision(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Z"))
    private boolean freeframes$skipStill(Level level, Entity entity, AABB box, Operation<Boolean> original, @Local(ordinal = 0) Vec3 moved) {
        if (level.isClientSide() && moved.x == 0 && moved.y == 0 && moved.z == 0 && Feature.MOTION.active()) return false;
        return original.call(level, entity, box);
    }
}
