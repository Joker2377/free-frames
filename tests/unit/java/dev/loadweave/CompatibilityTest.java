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
        return new Compatibility(Set.of(mods), true, 16, "Windows 11");
    }

    @Test
    void everythingRunsOnItsOwn() {
        assertEquals(EnumSet.allOf(Feature.class), with("minecraft", "fabric-api", "sodium", "skyboxify").available());
    }

    @ParameterizedTest
    @CsvSource({"modernfix, ATLAS", "modernfix, FONTS", "polydium, ZIP", "polydium, BACKGROUND", "rrls, LOADING_PAGES",
        "fancymenu, LOADING_PAGES", "languagereload, FAST_LANGUAGE", "noloadingscreen, TRANSITIONS"})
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
        assertEquals("version", new Compatibility(Set.of(), false, 16, "Windows 11").unavailable(Feature.PACING));
        assertEquals("version", new Compatibility(Set.of(), false, 16, "Windows 11").unavailable(Feature.RELOAD_FIX));
        assertEquals("device", new Compatibility(Set.of(), true, 16, "Linux").unavailable(Feature.PACING));
        assertEquals("cpu", new Compatibility(Set.of(), true, 4, "Windows 11").unavailable(Feature.PACING));
        assertEquals("cpu", new Compatibility(Set.of(), true, 2, "Linux").unavailable(Feature.REPORT));
    }
}
