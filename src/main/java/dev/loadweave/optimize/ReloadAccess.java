package dev.loadweave.optimize;

import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.server.packs.resources.ReloadInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LoadingOverlay.class)
public interface ReloadAccess {
    @Accessor("reload") ReloadInstance loadweave$reload();

    @Accessor("fadeIn") boolean loadweave$fadeIn();
}
