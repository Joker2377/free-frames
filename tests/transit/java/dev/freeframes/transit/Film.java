package dev.freeframes.transit;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.ServerReconfigScreen;

final class Film {
    private static final int WIDTH = 214;
    private static final long TAIL = 2_000_000_000L;
    private static DataOutputStream out;
    private static long until;
    private static int waiting;

    private Film() {}

    static void frame(Minecraft client, boolean overlay) throws IOException {
        String folder = System.getProperty("freeframes.test.film");
        if (folder == null) return;
        if (out == null) {
            Files.createDirectories(Path.of(folder));
            out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(Path.of(folder, "film.bin"))));
        }
        Screen screen = client.gui.screen();
        long now = System.nanoTime();
        if (overlay || screen instanceof LevelLoadingScreen || screen instanceof ConnectScreen || screen instanceof ServerReconfigScreen
                || screen instanceof GenericMessageScreen || screen instanceof ProgressScreen || screen instanceof DeathScreen) until = now + TAIL;
        if (now > until) return;
        String name = (overlay ? "+" : "") + (screen == null ? client.level == null ? "none" : "world" : screen.getClass().getSimpleName());
        waiting++;
        Screenshot.takeScreenshot(client.gameRenderer.mainRenderTarget(), image -> {
            try (image) {
                int height = image.getHeight() * WIDTH / image.getWidth();
                out.writeUTF(name);
                out.writeLong(now);
                out.writeShort(WIDTH);
                out.writeShort(height);
                for (int y = 0; y < height; y++) {
                    for (int x = 0; x < WIDTH; x++) {
                        int color = image.getPixel(x * image.getWidth() / WIDTH, y * image.getHeight() / height);
                        out.writeByte(color >> 16);
                        out.writeByte(color >> 8);
                        out.writeByte(color);
                    }
                }
                if (--waiting == 0) out.flush();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }
}
