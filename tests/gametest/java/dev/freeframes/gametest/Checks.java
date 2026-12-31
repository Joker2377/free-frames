package dev.freeframes.gametest;

import dev.freeframes.Preset;
import dev.freeframes.Settings;
import dev.freeframes.loading.LoadingPages;
import java.io.IOException;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

final class Checks {
    static final int PATIENCE = 20 * 60 * 3;

    private static final InputWithModifiers ENTER = new InputWithModifiers() {
        @Override public int input() { return 257; }
        @Override public int modifiers() { return 0; }
    };

    private Checks() {}

    static void check(boolean passed, String message) {
        if (!passed) throw new AssertionError(message);
    }

    static void use(ClientGameTestContext context, Preset preset) {
        context.runOnClient(client -> {
            try {
                Settings.save(preset.features());
            } catch (IOException failure) {
                throw new AssertionError(failure);
            }
        });
    }

    static void waitUntilIdle(ClientGameTestContext context) {
        context.waitFor(client -> client.gui.overlay() == null && LoadingPages.idle(), PATIENCE);
    }

    static boolean hasButton(ClientGameTestContext context, String key) {
        return context.computeOnClient(client -> client.gui.screen().children().stream().anyMatch(child -> labeled(child, key)));
    }

    static void press(ClientGameTestContext context, String key) {
        context.runOnClient(client -> client.gui.screen().children().stream().filter(child -> labeled(child, key)).findFirst()
            .map(AbstractButton.class::cast).orElseThrow(() -> new AssertionError("No button " + key)).onPress(ENTER));
        context.waitTick();
    }

    private static boolean labeled(Object child, String key) {
        return child instanceof AbstractButton button && button.getMessage().getString().startsWith(Component.translatable(key).getString());
    }
}
