package dev.loadweave.gametest;

import static dev.loadweave.gametest.Checks.check;
import static dev.loadweave.gametest.Checks.waitUntilIdle;

import dev.loadweave.Preset;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.locale.Language;

public final class ReloadTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        for (var preset : List.of(Preset.OFF, Preset.MAXIMUM)) {
            Checks.use(context, preset);
            for (int i = 0; i < 2; i++) {
                CompletableFuture<Void> reload = context.computeOnClient(client -> client.reloadResourcePacks());
                context.waitFor(_ -> reload.isDone(), Checks.PATIENCE);
                check(!reload.isCompletedExceptionally(), "reload failed with " + preset);
                waitUntilIdle(context);
            }
            context.runOnClient(client -> check(Language.getInstance().has("menu.singleplayer") && Language.getInstance().has("loadweave.title"), "translations lost with " + preset));
            context.takeScreenshot("title-" + preset.name().toLowerCase(java.util.Locale.ROOT));
        }
        System.out.println("LOADWEAVE_GAMETEST_OK");
    }
}
