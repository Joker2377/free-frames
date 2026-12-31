package dev.freeframes.loading;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class Transition {
    static final double SECONDS = 0.25;
    private static final double LONGEST_HOLD = 0.5;

    private HeldFrame before;
    private double elapsed;

    HeldFrame replace(HeldFrame shown) {
        HeldFrame old = before;
        before = shown;
        elapsed = 0;
        return old;
    }

    void hold() {
        elapsed = -LONGEST_HOLD;
    }

    boolean held() {
        return before != null && elapsed < 0;
    }

    void release() {
        elapsed = 0;
    }

    boolean uses(HeldFrame frame) {
        return before == frame;
    }

    HeldFrame advance(double seconds) {
        if (before == null) return null;
        elapsed += seconds;
        if (elapsed < SECONDS) return null;
        HeldFrame done = before;
        before = null;
        return done;
    }

    void draw(Minecraft client, GuiGraphicsExtractor graphics) {
        if (before == null) return;
        double t = Math.max(0, elapsed / SECONDS);
        graphics.nextStratum();
        before.draw(client, graphics, (float) (1 - t * t * (3 - 2 * t)));
    }
}
