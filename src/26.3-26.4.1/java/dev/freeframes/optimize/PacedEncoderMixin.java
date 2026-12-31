package dev.freeframes.optimize;

import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import dev.freeframes.FramePacing;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VulkanCommandEncoder.class)
abstract class PacedEncoderMixin implements FramePacing.Encoder {
    @Shadow @Final private VulkanDevice device;
    @Shadow @Final private long submitSemaphore;
    @Shadow private long currentSubmitIndex;
    @Shadow private long completedSubmitIndex;
    @Unique private boolean freeframes$pace;

    @Override
    public void freeframes$paceNextSubmit() {
        this.freeframes$pace = true;
    }

    @Inject(method = "submit", at = @At("HEAD"))
    private void freeframes$finishPreviousFrame(CallbackInfo ci) {
        if (!this.freeframes$pace) return;
        this.freeframes$pace = false;
        long previous = this.currentSubmitIndex - 1;
        if (this.completedSubmitIndex >= previous) return;
        if (FramePacing.await(this.device.vkDevice(), this.submitSemaphore, previous)) this.completedSubmitIndex = previous;
    }
}
