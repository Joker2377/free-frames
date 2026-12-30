package dev.loadweave;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CompatibilityTest {
    private static Compatibility with(String... mods) {
        return new Compatibility(Set.of(mods), true, 16);
    }

    @Test
    void everythingRunsOnItsOwn() {
        assertEquals(EnumSet.allOf(Feature.class), with("minecraft", "fabric-api", "sodium", "skyboxify", "xaerominimap").available());
    }

    @ParameterizedTest
    @CsvSource({"modernfix, ATLAS", "modernfix, FONTS", "polydium, ZIP", "polydium, BACKGROUND", "rrls, LOADING_PAGES",
        "fancymenu, LOADING_PAGES", "languagereload, FAST_LANGUAGE", "noloadingscreen, TRANSITIONS",
        "spa_packs, MESHES", "resolutionscaler, MESHES", "skinlayers3d, MESHES", "feather_legacy, LOADING_PAGES", "stfu, REPORT", "asyncparticles, AMBIENT",
        "geckolib, MESHES", "physicsmod, MESHES", "entity_texture_features, MESHES", "visuality, AMBIENT", "polytone, AMBIENT",
        "drippyloadingscreen, LOADING_PAGES", "puzzle, LOADING_PAGES"})
    void stepsAsideForTheSameJob(String mod, Feature feature) {
        assertEquals("other", with(mod).unavailable(feature));
    }

    @Test
    void neverStepsAsideForUnrelatedFeatures() {
        assertNull(with("modernfix", "polydium", "rrls").unavailable(Feature.SIDEBAR));
        assertNull(with("modernfix", "polydium", "rrls").unavailable(Feature.AMBIENT));
    }

    @Test
    void followsTheComputerAndTheGame() {
        assertEquals("version", new Compatibility(Set.of(), false, 16).unavailable(Feature.PACING));
        assertEquals("version", new Compatibility(Set.of(), false, 16).unavailable(Feature.RELOAD_FIX));
        assertNull(new Compatibility(Set.of(), true, 16).unavailable(Feature.PACING));
        assertNull(new Compatibility(Set.of(), true, 2).unavailable(Feature.PACING));
        assertEquals("cpu", new Compatibility(Set.of(), true, 2).unavailable(Feature.REPORT));
    }
}
