package dev.freeframes.optimize;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.freeframes.AmbientArea;
import dev.freeframes.AmbientPicks;
import dev.freeframes.Area;
import dev.freeframes.Feature;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
abstract class AmbientEffectsMixin {
    @Unique private final AmbientArea freeframes$area = new AmbientArea();
    @Unique private boolean freeframes$scanning;
    @Unique private boolean freeframes$picked;

    @ModifyExpressionValue(method = "animateTick", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/multiplayer/ClientLevel;getMarkerParticleTarget()Lnet/minecraft/world/level/block/Block;"))
    private Block freeframes$scan(Block marker, int x, int y, int z) {
        freeframes$picked = false;
        freeframes$scanning = marker == null && Feature.AMBIENT.active();
        if (freeframes$scanning) freeframes$area.scan((ClientLevel) (Object) this, x, y, z);
        return marker;
    }

    @WrapWithCondition(method = "animateTick", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/multiplayer/ClientLevel;doAnimateTick(IIIILnet/minecraft/util/RandomSource;Lnet/minecraft/world/level/block/Block;Lnet/minecraft/core/BlockPos$MutableBlockPos;)V"))
    private boolean freeframes$pick(ClientLevel level, int x, int y, int z, int reach, RandomSource random, Block marker, BlockPos.MutableBlockPos pos) {
        if (freeframes$picked) return false;
        if (!freeframes$scanning || Area.AMBIENT_PICKS.shared() || level.getRandom().getClass() != LegacyRandomSource.class) return true;
        freeframes$picked = true;
        AmbientPicks.run(((RandomSeedAccess) level.getRandom()).freeframes$seed(), x, y, z, freeframes$area::hasEffect,
            found -> level.doAnimateTick(x, y, z, found, random, null, pos));
        return false;
    }

    @Inject(method = "animateTick", at = @At("RETURN"))
    private void freeframes$finish(CallbackInfo ci) {
        freeframes$scanning = false;
        freeframes$picked = false;
    }

    @Inject(method = "doAnimateTick", cancellable = true, at = @At(value = "INVOKE", ordinal = 0,
        target = "Lnet/minecraft/client/multiplayer/ClientLevel;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private void freeframes$skip(int x, int y, int z, int reach, RandomSource random, Block marker, BlockPos.MutableBlockPos pos, CallbackInfo ci) {
        if (freeframes$scanning && marker == null && !freeframes$area.hasEffect(pos.getX(), pos.getY(), pos.getZ())) {
            ci.cancel();
        }
    }
}
