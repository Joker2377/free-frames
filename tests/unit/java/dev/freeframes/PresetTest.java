package dev.freeframes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import org.junit.jupiter.api.Test;

class PresetTest {
    @Test
    void everyPresetIsRecognized() {
        for (var preset : Preset.values()) assertEquals(preset, Preset.of(preset.features()));
        assertNull(Preset.of(EnumSet.of(Feature.SIDEBAR)));
    }

    @Test
    void oneButtonReachesEveryPreset() {
        var seen = EnumSet.noneOf(Preset.class);
        Preset preset = null;
        for (int i = 0; i < Preset.values().length; i++) seen.add(preset = Preset.after(preset));
        assertEquals(EnumSet.allOf(Preset.class), seen);
        assertEquals(Preset.MAXIMUM, Preset.after(preset));
    }

    @Test
    void presetsDoWhatTheirNamesSay() {
        assertEquals(EnumSet.allOf(Feature.class), Preset.MAXIMUM.features());
        assertTrue(Preset.OFF.features().isEmpty());
        assertFalse(Preset.LOW_CPU.features().contains(Feature.PACING));
        assertFalse(Preset.ORIGINAL_SCREENS.features().contains(Feature.LOADING_PAGES));
    }
}
