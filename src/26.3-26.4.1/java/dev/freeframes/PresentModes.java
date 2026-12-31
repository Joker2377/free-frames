package dev.freeframes;

import com.mojang.renderpearl.api.device.GpuSurface;

public final class PresentModes {
    private PresentModes() {}

    public static boolean canPace(GpuSurface.Configuration config) {
        var mode = config.presentMode();
        return (mode == GpuSurface.PresentMode.IMMEDIATE || mode == GpuSurface.PresentMode.MAILBOX)
            && config.width() > 0 && config.height() > 0;
    }
}
