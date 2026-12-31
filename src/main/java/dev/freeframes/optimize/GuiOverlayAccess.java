package dev.freeframes.optimize;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Overlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Gui.class)
public interface GuiOverlayAccess {
    @Accessor("overlay") Overlay freeframes$actualOverlay();
}
