package dev.freeframes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ExplanationTest {
    private static final Path LANGUAGES = Path.of(System.getProperty("freeframes.root"), "src/main/resources/assets/freeframes/lang");

    @ParameterizedTest
    @ValueSource(strings = {"en_us", "zh_tw", "zh_cn"})
    void everySwitchIsExplained(String language) throws IOException {
        var texts = JsonParser.parseString(Files.readString(LANGUAGES.resolve(language + ".json"))).getAsJsonObject();
        for (var feature : Feature.values()) explained(texts.has("freeframes." + feature.key + ".hint"), feature.key);
        for (var preset : Preset.values()) explained(texts.has("freeframes." + preset.key + ".hint"), preset.key);
        var english = JsonParser.parseString(Files.readString(LANGUAGES.resolve("en_us.json"))).getAsJsonObject();
        assertEquals(english.keySet(), texts.keySet());
    }

    private static void explained(boolean found, String key) {
        assertTrue(found, key);
    }
}
