package dev.loadweave.entity;

import java.util.EnumSet;
import java.util.Set;

enum MeshPart {
    ITEMS(MeshHook.UPLOAD, MeshHook.DRAW_REST, MeshHook.FINISH, MeshHook.END_FRAME, MeshHook.SHADERS),
    MODELS(ITEMS, MeshHook.SUBMIT),
    TRANSLUCENT(MODELS, MeshHook.ORDER, MeshHook.DRAW_BETWEEN);

    private final Set<MeshHook> needed;
    private boolean ready;

    MeshPart(MeshHook... needed) {
        this.needed = EnumSet.of(needed[0], needed);
    }

    MeshPart(MeshPart basis, MeshHook... more) {
        this(more);
        needed.addAll(basis.needed);
    }

    boolean ready() {
        return ready;
    }

    static void update() {
        for (var part : values()) part.ready = part.needed.stream().allMatch(MeshHook::hasRun);
    }
}
