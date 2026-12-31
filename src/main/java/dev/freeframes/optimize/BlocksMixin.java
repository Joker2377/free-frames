package dev.freeframes.optimize;

import dev.freeframes.SupportReuse;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Blocks.class)
abstract class BlocksMixin {
    @Inject(method = "<clinit>", at = @At("HEAD"))
    private static void freeframes$begin(CallbackInfo ci) {
        SupportReuse.start();
    }

    @Inject(method = "<clinit>", at = @At("RETURN"))
    private static void freeframes$end(CallbackInfo ci) {
        SupportReuse.stop();
    }
}
