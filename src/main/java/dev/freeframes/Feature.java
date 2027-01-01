package dev.freeframes;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

public enum Feature {
    MESHES("entityMeshes", true, Area.ITEM_MESHES, Area.MODEL_MESHES, Area.PLAYER_MESHES),
    SIDEBAR("sidebarText", true, Area.SIDEBAR),
    AMBIENT("ambientEffects", true, Area.AMBIENT),
    MOTION("playerMotion", false, Area.MOTION),
    PACING("steadyFrames", true),
    RELOAD_FIX("vulkanReload", true),
    SKY_FIX("firstSky", true),
    TRANSITIONS("worldTransitions", false, Area.TRANSITIONS),
    BACKGROUND("backgroundReload", false, Area.BACKGROUND),
    LOADING_PAGES("loadingPages", false, Area.LOADING_PAGES),
    SMOOTH("smoothTransitions", false),
    FAST_LANGUAGE("fastLanguage", false, Area.RESOURCES),
    ZIP("zipDirectory", true, Area.ZIP),
    FONTS("prepareFonts", false, Area.FONTS),
    TRANSLATIONS("prepareLanguage", false, Area.TRANSLATIONS),
    REPORT("parallelReport", true, Area.REPORT),
    SHAPES("cacheSupport", true),
    ATLAS("pruneAtlas", true);

    public final String key;
    public final boolean restart;
    private final List<Area> areas;

    Feature(String key, boolean restart, Area... areas) {
        this.key = key;
        this.restart = restart;
        this.areas = List.of(areas);
    }

    public boolean active() {
        return Settings.chosen(this) && !yields();
    }

    public boolean yields() {
        return !areas.isEmpty() && areas.stream().allMatch(Area::shared);
    }

    Set<String> others() {
        var mods = new TreeSet<String>();
        areas.forEach(area -> mods.addAll(area.others()));
        return mods;
    }
}
