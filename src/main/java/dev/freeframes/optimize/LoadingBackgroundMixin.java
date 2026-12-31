package dev.freeframes.optimize;

import com.llamalad7.mixinextras.sugar.Local;
import dev.freeframes.loading.LoadingPages;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Screen.class, GenericMessageScreen.class, LevelLoadingScreen.class})
abstract class LoadingBackgroundMixin {
    @Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
    private void freeframes$sharedBackground(CallbackInfo ci, @Local(argsOnly = true) GuiGraphicsExtractor graphics) {
        if (LoadingPages.drawBackground(Minecraft.getInstance(), (Screen) (Object) this, graphics)) ci.cancel();
    }
}
