package dev.freeframes.optimize;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.freeframes.loading.LoadingPages;
import net.minecraft.client.gui.components.FocusableTextWidget;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GenericMessageScreen.class)
abstract class MessagePageMixin extends Screen {
    @Shadow private FocusableTextWidget textWidget;

    private MessagePageMixin(Component title) {
        super(title);
    }

    @ModifyExpressionValue(method = "init", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/components/FocusableTextWidget$Builder;textWidth(I)Lnet/minecraft/client/gui/components/FocusableTextWidget$Builder;"))
    private FocusableTextWidget.Builder freeframes$withoutBox(FocusableTextWidget.Builder text) {
        return LoadingPages.unified() ? text.alwaysShowBorder(false).backgroundFill(FocusableTextWidget.BackgroundFill.ON_FOCUS) : text;
    }

    @Inject(method = "repositionElements", at = @At("TAIL"))
    private void freeframes$placeText(CallbackInfo ci) {
        if (textWidget != null && LoadingPages.unified()) textWidget.setY(LoadingPages.textY(height) - textWidget.getPadding());
    }
}
