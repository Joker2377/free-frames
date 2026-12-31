package dev.freeframes.optimize;

import com.mojang.blaze3d.vulkan.VulkanCommandEncoder;
import com.mojang.blaze3d.vulkan.VulkanDevice;
import dev.freeframes.FramePacing;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK12;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VulkanCommandEncoder.class)
abstract class PacedEncoderMixin implements FramePacing.Encoder {
    @Unique private static final int freeframes$PAUSES = 16;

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
        long limit = FramePacing.limitNanos();
        long start = System.nanoTime();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var completed = stack.callocLong(1);
            do {
                if (VK12.vkGetSemaphoreCounterValue(this.device.vkDevice(), this.submitSemaphore, completed) != VK12.VK_SUCCESS) break;
                if (completed.get(0) >= previous) {
                    this.completedSubmitIndex = previous;
                    FramePacing.finished();
                    return;
                }
                if (FramePacing.spins()) for (int i = 0; i < freeframes$PAUSES; i++) Thread.onSpinWait();
                else Thread.yield();
            } while (System.nanoTime() - start < limit);
            FramePacing.backOff();
        }
    }
}
