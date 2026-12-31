package dev.freeframes.loading;

import java.util.Arrays;

final class LoadingProgress {
    static final float UNKNOWN = -1;
    private static final double FIRST_ESTIMATE_SECONDS = 1;
    private static final double SETTLING_SECONDS = 0.08;
    private static final double NEARLY_DONE = 0.995;

    private final double[] estimates = new double[LoadingStage.values().length];
    private LoadingStage stage;
    private boolean measured;
    private double stageStart;
    private double stageShare;
    private double stageSeconds;
    private double target;
    private double shown;

    LoadingProgress() {
        Arrays.fill(estimates, FIRST_ESTIMATE_SECONDS);
    }

    boolean running() {
        return stage != null;
    }

    double shown() {
        return shown;
    }

    boolean onLastStage() {
        return stage != null && stage.remaining == 1;
    }

    boolean settled() {
        return shown >= NEARLY_DONE;
    }

    void begin() {
        stage = null;
        target = 0;
        shown = 0;
    }

    void advance(LoadingStage next, float known, double seconds) {
        if (next != stage) {
            learn();
            stage = next;
            measured = false;
            stageSeconds = 0;
            stageStart = target;
            stageShare = (1 - target) / next.remaining;
        }
        stageSeconds += seconds;
        measured |= known >= 0;
        double inside = known >= 0 ? Math.min(known, 1) : 1 - Math.exp(-stageSeconds / estimates[next.ordinal()]);
        target = Math.max(target, stageStart + stageShare * inside);
        settle(seconds);
    }

    void complete(double seconds) {
        learn();
        stage = null;
        target = 1;
        settle(seconds);
    }

    private void learn() {
        if (stage == null || measured) return;
        int index = stage.ordinal();
        estimates[index] = (estimates[index] + stageSeconds) / 2;
    }

    private void settle(double seconds) {
        shown += (target - shown) * (1 - Math.exp(-seconds / SETTLING_SECONDS));
    }
}
