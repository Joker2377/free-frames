package dev.freeframes.gametest;

import static dev.freeframes.gametest.Checks.check;
import static dev.freeframes.gametest.Checks.hasButton;
import static dev.freeframes.gametest.Checks.press;

import com.mojang.blaze3d.platform.InputConstants;
import dev.freeframes.Feature;
import dev.freeframes.Preset;
import dev.freeframes.Settings;
import java.util.EnumSet;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.TitleScreen;

public final class VideoSettingsTest implements FabricClientGameTest {
    private static final int[] PLAY = {55, 282};
    private static final int[] PRESETS = {55, 390};
    private static final int[] FIRST_OPTION = {330, 158};
    private static final int[] APPLY = {778, 400};

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Boolean.getBoolean("freeframes.test.sodium")) return;
        context.setScreen(TitleScreen::new);
        context.waitTick();
        press(context, "menu.options");
        press(context, "options.video");
        click(context, PLAY);
        context.takeScreenshot("video-play");
        click(context, FIRST_OPTION);
        check(Settings.copy().equals(Preset.MAXIMUM.features()), "saved before it was applied");
        click(context, APPLY);
        context.takeScreenshot("video-applied");
        boolean usable = Settings.SYSTEM.unavailable(Feature.MESHES) == null;
        var expected = usable ? EnumSet.complementOf(EnumSet.of(Feature.MESHES)) : EnumSet.allOf(Feature.class);
        check(Settings.copy().equals(expected), "applied " + Settings.copy());
        click(context, PRESETS);
        context.takeScreenshot("video-presets");
        check(hasButton(context, usable ? "freeframes.preset.custom" : "freeframes.preset.maximum"), "presets not shown");
        Checks.use(context, Preset.MAXIMUM);
        context.setScreen(TitleScreen::new);
    }

    private static void click(ClientGameTestContext context, int[] place) {
        context.getInput().setCursorPos(place[0], place[1]);
        context.waitTicks(5);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(5);
    }
}
