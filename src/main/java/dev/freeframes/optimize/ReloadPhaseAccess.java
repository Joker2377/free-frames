package dev.freeframes.optimize;

import java.util.concurrent.CompletableFuture;
import net.minecraft.server.packs.resources.SimpleReloadInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SimpleReloadInstance.class)
public interface ReloadPhaseAccess {
    @Accessor("allPreparations") CompletableFuture<?> freeframes$prepared();
}
