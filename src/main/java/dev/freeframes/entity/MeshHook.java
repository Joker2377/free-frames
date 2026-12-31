package dev.freeframes.entity;

public enum MeshHook {
    UPLOAD, DRAW_REST, FINISH, END_FRAME, SHADERS, SUBMIT, ORDER, DRAW_BETWEEN;

    private boolean ran;

    public void ran() {
        ran = true;
    }

    boolean hasRun() {
        return ran;
    }
}
