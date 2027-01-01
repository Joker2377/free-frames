package dev.freeframes;

import java.util.List;

enum SettingsPage {
    PLAY("play", Feature.MESHES, Feature.PACING, Feature.SIDEBAR, Feature.AMBIENT, Feature.MOTION, Feature.RELOAD_FIX, Feature.SKY_FIX),
    LOADING("loading", Feature.LOADING_PAGES, Feature.SMOOTH, Feature.TRANSITIONS, Feature.BACKGROUND, Feature.FAST_LANGUAGE),
    RESOURCES("resources", Feature.ZIP, Feature.FONTS, Feature.TRANSLATIONS, Feature.ATLAS, Feature.SHAPES, Feature.REPORT);

    final String key;
    final List<Feature> features;

    SettingsPage(String key, Feature... features) {
        this.key = key;
        this.features = List.of(features);
    }
}
