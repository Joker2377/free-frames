package dev.freeframes.vulkan;

import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;

public final class Reloads {
    private static CompletableFuture<Void> pending;
    private static int frames;
    private static int reloads;
    public static int unsubmitted;
    public static boolean done;

    public static void frame(Minecraft mc) {
        if (!mc.isGameLoadFinished() || pending != null && !pending.isDone()) return;
        if (pending != null) pending.join();
        if (++frames < 90) return;
        frames = 0;
        if (reloads++ < 3) {
            pending = mc.reloadResourcePacks();
        } else {
            done = true;
            System.out.println("FREEFRAMES_VULKAN_OK");
            mc.stop();
        }
    }
}
