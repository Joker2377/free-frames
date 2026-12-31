package dev.freeframes.optimize;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.freeframes.loading.LoadingPages;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.DisconnectionDetails;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ClientCommonPacketListenerImpl.class)
abstract class TransferMixin {
    @Shadow protected boolean isTransferring;

    @WrapMethod(method = "onDisconnect")
    private void freeframes$keepPicture(DisconnectionDetails details, Operation<Void> original) {
        LoadingPages.keepPicture(isTransferring);
        try {
            original.call(details);
        } finally {
            LoadingPages.keepPicture(false);
        }
    }
}
