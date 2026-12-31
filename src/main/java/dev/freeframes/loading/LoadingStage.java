package dev.freeframes.loading;

enum LoadingStage {
    OPENING(3),
    STARTING(2),
    CONNECTING(4),
    LOGIN(3),
    CONFIGURING(2),
    TERRAIN(1),
    SAVING(1),
    RESOURCES(1);

    final int remaining;

    LoadingStage(int remaining) {
        this.remaining = remaining;
    }
}
