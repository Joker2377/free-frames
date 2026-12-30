package dev.loadweave.optimize;

import com.mojang.blaze3d.font.GlyphProvider;
import com.mojang.blaze3d.font.GlyphProvider.Conditional;
import dev.loadweave.PreparedFonts;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.font.FontOption;
import net.minecraft.client.gui.font.FontSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FontSet.class)
abstract class FontResultMixin {
    @Inject(method = "selectProviders", at = @At("HEAD"), cancellable = true)
    private void loadweave$reuse(List<Conditional> providers, Set<FontOption> options,
                                  CallbackInfoReturnable<List<GlyphProvider>> cir) {
        var prepared = PreparedFonts.take(providers, options);
        if (prepared == null) return;
        ((FontSelectionAccess) this).loadweave$widths().putAll(prepared.widths());
        cir.setReturnValue(prepared.active());
    }
}
