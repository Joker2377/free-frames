package dev.freeframes.optimize;

import dev.freeframes.SidebarText;
import net.minecraft.client.gui.font.CodepointMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CodepointMap.class)
abstract class FontInvalidationMixin {
    @Inject(method = "clear", at = @At("HEAD"), require = 1)
    private void freeframes$invalidate(CallbackInfo ci) {
        SidebarText.invalidateFonts();
    }
}
