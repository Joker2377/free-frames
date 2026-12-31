package dev.freeframes.gametest;

import static dev.freeframes.gametest.Checks.check;
import static dev.freeframes.gametest.Checks.hasButton;
import static dev.freeframes.gametest.Checks.press;

import dev.freeframes.Feature;
import dev.freeframes.OptionsScreen;
import dev.freeframes.Preset;
import dev.freeframes.Settings;
import java.util.EnumSet;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;

public final class SettingsTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        context.setScreen(() -> new OptionsScreen(new TitleScreen()));
        context.waitTick();
        var missing = EnumSet.allOf(Feature.class);
        for (var page : List.of("loading", "resources", "play")) {
            press(context, "freeframes." + page);
            context.takeScreenshot("settings-" + page);
            missing.removeIf(feature -> hasButton(context, "freeframes." + feature.key));
        }
        double[] place = context.computeOnClient(client -> {
            String name = Component.translatable("freeframes." + Feature.PACING.key).getString();
            var toggle = client.gui.screen().children().stream().filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast)
                .filter(widget -> widget.getMessage().getString().startsWith(name)).findFirst().orElseThrow();
            double scale = client.getWindow().getGuiScale();
            return new double[] {(toggle.getX() + toggle.getWidth() / 2.0) * scale, (toggle.getY() + toggle.getHeight() / 2.0) * scale};
        });
        context.getInput().setCursorPos(place[0], place[1]);
        context.waitTicks(20);
        context.takeScreenshot("settings-explanation");
        check(missing.isEmpty(), "no switch for " + missing);

        for (var preset : Preset.values()) {
            check(hasButton(context, "freeframes." + preset.key), "preset " + preset + " not shown");
            press(context, "freeframes." + preset.key);
        }
        press(context, "freeframes." + Feature.SIDEBAR.key);
        check(hasButton(context, "freeframes.preset.custom"), "own choice not shown");
        press(context, "gui.cancel");
        check(Settings.copy().equals(Preset.MAXIMUM.features()), "cancel saved a change");

        context.setScreen(() -> new OptionsScreen(new TitleScreen()));
        context.waitTick();
        for (var preset : List.of(Preset.MAXIMUM, Preset.LOW_CPU, Preset.ORIGINAL_SCREENS)) press(context, "freeframes." + preset.key);
        press(context, "gui.done");
        check(Settings.copy().isEmpty(), "still on: " + Settings.copy());
        for (var feature : Feature.values()) check(feature.restart || !feature.active(), feature + " still active");
        Checks.use(context, Preset.MAXIMUM);
        context.setScreen(TitleScreen::new);
    }
}
