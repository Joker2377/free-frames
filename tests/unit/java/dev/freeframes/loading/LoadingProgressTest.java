package dev.freeframes.loading;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LoadingProgressTest {
    private static final double FRAME = 1 / 60.0;
    private final LoadingProgress progress = new LoadingProgress();

    private void run(LoadingStage stage, float known, int frames) {
        for (int i = 0; i < frames; i++) {
            double before = progress.shown();
            progress.advance(stage, known, FRAME);
            assertTrue(progress.shown() >= before, "went backwards");
            assertTrue(progress.shown() <= 1, "too long");
        }
    }

    @Test
    void neverGoesBackwards() {
        run(LoadingStage.CONNECTING, LoadingProgress.UNKNOWN, 30);
        run(LoadingStage.LOGIN, LoadingProgress.UNKNOWN, 5);
        run(LoadingStage.CONFIGURING, 0.9F, 30);
        run(LoadingStage.CONFIGURING, 0.2F, 30);
        run(LoadingStage.TERRAIN, LoadingProgress.UNKNOWN, 600);
        assertTrue(progress.onLastStage());
    }

    @Test
    void leavesRoomForLaterStages() {
        run(LoadingStage.CONNECTING, LoadingProgress.UNKNOWN, 6000);
        assertEquals(1.0 / LoadingStage.CONNECTING.remaining, progress.shown(), 0.01);
        assertFalse(progress.onLastStage());
    }

    @Test
    void followsRealProgress() {
        run(LoadingStage.TERRAIN, 0.5F, 120);
        assertEquals(0.5, progress.shown(), 0.01);
    }

    @Test
    void endsFullAndStartsEmpty() {
        run(LoadingStage.TERRAIN, 0.1F, 10);
        for (int i = 0; i < 60; i++) progress.complete(FRAME);
        assertTrue(progress.settled());
        assertFalse(progress.running());
        progress.begin();
        assertEquals(0, progress.shown());
    }
}
