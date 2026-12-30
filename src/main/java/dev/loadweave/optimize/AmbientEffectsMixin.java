package dev.loadweave.optimize;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.loadweave.AmbientArea;
import dev.loadweave.Feature;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
abstract class AmbientEffectsMixin {
    @Unique private final AmbientArea loadweave$area = new AmbientArea();
    @Unique private boolean loadweave$scanning;
    @Unique private boolean loadweave$empty;

    @ModifyExpressionValue(method = "animateTick", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/multiplayer/ClientLevel;getMarkerParticleTarget()Lnet/minecraft/world/level/block/Block;"))
    private Block loadweave$scan(Block marker, int x, int y, int z) {
        loadweave$scanning = marker == null && Feature.AMBIENT.active();
        if (loadweave$scanning) loadweave$empty = !loadweave$area.scan((ClientLevel) (Object) this, x, y, z);
        return marker;
    }

    @Inject(method = "animateTick", at = @At("RETURN"))
    private void loadweave$finish(CallbackInfo ci) {
        loadweave$scanning = false;
    }

    @Inject(method = "doAnimateTick", cancellable = true, at = @At(value = "INVOKE", ordinal = 0,
        target = "Lnet/minecraft/client/multiplayer/ClientLevel;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private void loadweave$skip(int x, int y, int z, int reach, RandomSource random, Block marker, BlockPos.MutableBlockPos pos, CallbackInfo ci) {
        if (loadweave$scanning && marker == null && (loadweave$empty || !loadweave$area.hasEffect(pos.getX(), pos.getY(), pos.getZ()))) {
            ci.cancel();
        }
    }
}
