package dev.freeframes;

import com.mojang.blaze3d.systems.GpuSurface;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;

public final class FramePacing {
    private static final int FALLBACK_REFRESH_RATE = 60;

    private static final boolean SPINS = DevicePolicy.spins(Settings.SYSTEM.processors());

    private static Object surface;
    private static int refreshRate;
    private static int cooldown;
    private static int penalty;

    private FramePacing() {}

    public static boolean supports(GpuSurface.Configuration config) {
        var mode = config.presentMode();
        return (mode == GpuSurface.PresentMode.IMMEDIATE || mode == GpuSurface.PresentMode.MAILBOX)
            && config.width() > 0 && config.height() > 0;
    }

    public static boolean spins() {
        return SPINS;
    }

    public static void attach(Object owner) {
        surface = owner;
        int reported = Minecraft.getInstance().getWindow().getRefreshRate();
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

    public static long limitNanos() {
        return TimeUnit.SECONDS.toNanos(1) / refreshRate;
    }

    public static void finished() {
        penalty = 0;
    }

    public static void backOff() {
        penalty = Math.clamp(penalty * 2L, 1, refreshRate);
        cooldown = penalty;
    }

    public interface Encoder {
        void freeframes$paceNextSubmit();
    }
}
