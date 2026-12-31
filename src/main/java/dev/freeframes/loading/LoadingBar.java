package dev.freeframes.loading;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;

final class LoadingBar {
    private static final int HEIGHT = 2;
    private static final float TRACK_ALPHA = 0.5F;

    private final LoadingProgress progress = new LoadingProgress();
    private double opacity;

    boolean visible() {
        return opacity > 0;
    }

    void update(LoadingStage stage, float known, boolean waiting, boolean sameLoad, double seconds) {
        double step = seconds / Transition.SECONDS;
        if (stage != null) {
            if (!progress.running() || !visible() && !sameLoad) progress.begin();
            progress.advance(stage, known, seconds);
            opacity = Math.min(1, opacity + step);
        } else if (!waiting && visible()) {
            if (progress.onLastStage() || !progress.running()) progress.complete(seconds);
            if (progress.running() || progress.settled()) opacity -= step;
        }
    }

    void draw(GuiGraphicsExtractor graphics, int scale) {
        if (!visible()) return;
        int width = graphics.guiWidth() * scale;
        int height = HEIGHT * scale;
        int filled = (int) Math.round(width * progress.shown());
        graphics.nextStratum();
        graphics.pose().pushMatrix();
        graphics.pose().scale(1F / scale);
        graphics.fill(0, 0, width, height, ARGB.black((float) opacity * TRACK_ALPHA));
        if (filled > 0) graphics.fill(0, 0, filled, height, ARGB.white((float) opacity));
        graphics.pose().popMatrix();
    }
}
