package dev.freeframes;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

public final class ReportWarmup {
    private static final ThreadLocal<ReportWarmup> CURRENT = new ThreadLocal<>();
    private final CompletableFuture<Void> allocated = new CompletableFuture<>();
    private final CompletableFuture<Void> complete = new CompletableFuture<>();

    public ReportWarmup(Runnable preload) {
        Thread.ofPlatform().daemon().name("Free Frames system report").start(() -> {
            CURRENT.set(this);
            try {
                preload.run();
                complete.complete(null);
            } catch (Throwable error) {
                allocated.completeExceptionally(error);
                complete.completeExceptionally(error);
            } finally {
                CURRENT.remove();
                allocated.complete(null);
            }
        });
        await(allocated);
    }

    public static void reserveAllocated() {
        ReportWarmup task = CURRENT.get();
        if (task != null) task.allocated.complete(null);
    }

    public void finish() {
        await(complete);
    }

    private static void await(CompletableFuture<Void> task) {
        try {
            task.join();
        } catch (CompletionException failure) {
            if (failure.getCause() instanceof RuntimeException cause) throw cause;
            if (failure.getCause() instanceof Error cause) throw cause;
            throw failure;
        }
    }
}
