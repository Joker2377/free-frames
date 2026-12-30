package dev.loadweave.gametest;

import static dev.loadweave.gametest.Checks.check;
import static dev.loadweave.gametest.Checks.hasButton;
import static dev.loadweave.gametest.Checks.press;

import dev.loadweave.Feature;
import dev.loadweave.OptionsScreen;
import dev.loadweave.Preset;
import dev.loadweave.Settings;
import java.util.EnumSet;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.TitleScreen;

public final class SettingsTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        context.setScreen(() -> new OptionsScreen(new TitleScreen()));
        context.waitTick();
        var missing = EnumSet.allOf(Feature.class);
        for (var page : List.of("loading", "resources", "play")) {
            press(context, "loadweave." + page);
            context.takeScreenshot("settings-" + page);
            missing.removeIf(feature -> hasButton(context, "loadweave." + feature.key));
        }
        check(missing.isEmpty(), "no switch for " + missing);

        for (var preset : Preset.values()) {
            check(hasButton(context, "loadweave." + preset.key), "preset " + preset + " not shown");
            press(context, "loadweave." + preset.key);
        }
        press(context, "loadweave." + Feature.SIDEBAR.key);
        check(hasButton(context, "loadweave.preset.custom"), "own choice not shown");
        press(context, "gui.cancel");
        check(Settings.copy().equals(Preset.MAXIMUM.features()), "cancel saved a change");

        context.setScreen(() -> new OptionsScreen(new TitleScreen()));
        context.waitTick();
        for (var preset : List.of(Preset.MAXIMUM, Preset.LOW_CPU, Preset.ORIGINAL_SCREENS)) press(context, "loadweave." + preset.key);
        press(context, "gui.done");
        check(Settings.copy().isEmpty(), "still on: " + Settings.copy());
        for (var feature : Feature.values()) check(feature.restart || !feature.active(), feature + " still active");
        Checks.use(context, Preset.MAXIMUM);
        context.setScreen(TitleScreen::new);
    }
}
