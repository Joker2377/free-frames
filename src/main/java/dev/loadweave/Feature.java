package dev.loadweave;

public enum Feature {
    MESHES("entityMeshes", true),
    SIDEBAR("sidebarText", true),
    AMBIENT("ambientEffects", true),
    PACING("steadyFrames", true),
    RELOAD_FIX("vulkanReload", true),
    SKY_FIX("firstSky", true),
    TRANSITIONS("worldTransitions", false),
    BACKGROUND("backgroundReload", false),
    LOADING_PAGES("loadingPages", false),
    SMOOTH("smoothTransitions", false),
    FAST_LANGUAGE("fastLanguage", false),
    ZIP("zipDirectory", true),
    FONTS("prepareFonts", false),
    TRANSLATIONS("prepareLanguage", false),
    REPORT("parallelReport", true),
    SHAPES("cacheSupport", true),
    ATLAS("pruneAtlas", true);

    public final String key;
    public final boolean restart;

    Feature(String key, boolean restart) {
        this.key = key;
        this.restart = restart;
    }

    public boolean active() {
        return Settings.active(this);
    }
}
