package dev.freeframes.optimize;

import dev.freeframes.loading.LoadingPages;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.ServerReconfigScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerReconfigScreen.class)
abstract class ReconfigPageMixin extends Screen {
    @Shadow private Button disconnectButton;

    private ReconfigPageMixin(Component title) {
        super(title);
    }

    @Inject(method = "repositionElements", at = @At("TAIL"))
    private void freeframes$placeLikeConnection(CallbackInfo ci) {
        if (!LoadingPages.unified()) return;
        for (var child : children()) {
            if (child instanceof StringWidget text) text.setY(LoadingPages.textY(height));
        }
        LoadingPages.placeButton(disconnectButton, width, height);
    }
}
