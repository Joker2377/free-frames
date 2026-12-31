package dev.freeframes;

import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VK12;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkPhysicalDeviceMemoryProperties;

public final class FramePacing {
    private static final int FALLBACK_REFRESH_RATE = 60;
    private static final int PAUSES = 16;
    private static final boolean SPINS = DevicePolicy.spins(Settings.SYSTEM.processors());

    private static Object surface;
    private static int refreshRate;
    private static int cooldown;
    private static int penalty;

    private FramePacing() {}

    public static void attach(Object owner) {
        surface = owner;
        var monitor = Minecraft.getInstance().getWindow().findBestMonitor();
        int reported = monitor == null ? 0 : Math.round(monitor.currentMode().getRefreshRate());
        refreshRate = reported > 0 ? reported : FALLBACK_REFRESH_RATE;
        cooldown = 0;
        penalty = 0;
    }

    public static void detach(Object owner) {
        if (surface == owner) surface = null;
    }

    public static boolean active() {
        if (surface == null || cooldown > 0) return false;
        var client = Minecraft.getInstance();
        return client != null && client.level != null && client.isWindowActive()
            && !client.options.enableVsync().get() && !client.isPaused()
            && client.getFramerateLimitTracker().getFramerateLimit() >= Options.UNLIMITED_FRAMERATE_CUTOFF;
    }

    public static void present(Object owner, Object encoder) {
        if (surface != owner) return;
        if (cooldown > 0) {
            cooldown--;
        } else if (active() && encoder instanceof Encoder frame) {
            frame.freeframes$paceNextSubmit();
        }
    }

    public static boolean await(VkDevice device, long semaphore, long submit) {
        long limit = TimeUnit.SECONDS.toNanos(1) / refreshRate;
        long start = System.nanoTime();
        try (var stack = MemoryStack.stackPush()) {
            var completed = stack.callocLong(1);
            do {
                if (VK12.vkGetSemaphoreCounterValue(device, semaphore, completed) != VK12.VK_SUCCESS) break;
                if (completed.get(0) >= submit) {
                    penalty = 0;
                    return true;
                }
                if (SPINS) for (int i = 0; i < PAUSES; i++) Thread.onSpinWait();
                else Thread.yield();
            } while (System.nanoTime() - start < limit);
        }
        penalty = Math.clamp(penalty * 2L, 1, refreshRate);
        cooldown = penalty;
        return false;
    }

    public static int imageCount(int requested, int maximum, int width, int height, VkDevice device) {
        try (var stack = MemoryStack.stackPush()) {
            var memory = VkPhysicalDeviceMemoryProperties.malloc(stack);
            VK10.vkGetPhysicalDeviceMemoryProperties(device.getPhysicalDevice(), memory);
            long largest = 0;
            for (int i = 0; i < memory.memoryHeapCount(); i++) {
                var heap = memory.memoryHeaps(i);
                if ((heap.flags() & VK10.VK_MEMORY_HEAP_DEVICE_LOCAL_BIT) != 0) largest = Math.max(largest, heap.size());
            }
            return DevicePolicy.imageCount(requested, maximum, width, height, largest);
        }
    }

    public interface Encoder {
        void freeframes$paceNextSubmit();
    }
}
