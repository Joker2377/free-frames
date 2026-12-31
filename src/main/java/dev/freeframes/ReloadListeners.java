package dev.freeframes;

import java.util.List;
import net.minecraft.client.resources.language.LanguageManager;
import net.minecraft.server.packs.resources.PreparableReloadListener;

public final class ReloadListeners {
    private static final List<String> KNOWN = List.of("net.minecraft.", "net.fabricmc.");
    private static volatile boolean foreign = true;

    private ReloadListeners() {}

    public static void started(List<PreparableReloadListener> listeners) {
        if (listeners.stream().anyMatch(LanguageManager.class::isInstance)) foreign = !listeners.stream().allMatch(ReloadListeners::known);
    }

    private static boolean known(PreparableReloadListener listener) {
        return KNOWN.stream().anyMatch(listener.getClass().getName()::startsWith);
    }

    public static boolean foreign() {
        return foreign;
    }
}
