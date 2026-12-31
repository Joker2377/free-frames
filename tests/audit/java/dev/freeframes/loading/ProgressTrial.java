package dev.freeframes.loading;

import java.util.Random;

public final class ProgressTrial {
    private ProgressTrial() {}

    public static void run() {
        var random = new Random(7);
        var stages = LoadingStage.values();
        var progress = new LoadingProgress();
        for (int journey = 0; journey < 2_000; journey++) {
            progress.begin();
            double last = 0;
            for (int step = random.nextInt(12); step >= 0; step--) {
                var stage = stages[random.nextInt(stages.length)];
                float known = random.nextBoolean() ? LoadingProgress.UNKNOWN : random.nextFloat() * 1.2F;
                for (int frame = random.nextInt(40); frame >= 0; frame--) {
                    progress.advance(stage, known, random.nextDouble() / 20);
                    last = check(progress, last);
                }
            }
            for (int frame = 0; frame < 60; frame++) {
                progress.complete(1.0 / 60);
                last = check(progress, last);
            }
            if (!progress.settled()) throw new AssertionError("bar did not finish: " + last);
        }
    }

    private static double check(LoadingProgress progress, double last) {
        double now = progress.shown();
        if (!(now >= last && now <= 1)) throw new AssertionError("bar moved from " + last + " to " + now);
        return now;
    }
}
