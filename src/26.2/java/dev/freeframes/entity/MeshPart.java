package dev.freeframes.entity;

import dev.freeframes.Area;
import java.util.EnumSet;
import java.util.Set;

enum MeshPart {
    ITEMS(Area.ITEM_MESHES, MeshHook.UPLOAD, MeshHook.DRAW_REST, MeshHook.FINISH, MeshHook.END_FRAME, MeshHook.SHADERS),
    MODELS(Area.MODEL_MESHES, MeshHook.UPLOAD, MeshHook.DRAW_REST, MeshHook.FINISH, MeshHook.END_FRAME, MeshHook.SHADERS, MeshHook.SUBMIT),
    TRANSLUCENT(Area.MODEL_MESHES, MeshHook.UPLOAD, MeshHook.DRAW_REST, MeshHook.FINISH, MeshHook.END_FRAME, MeshHook.SHADERS, MeshHook.SUBMIT, MeshHook.ORDER, MeshHook.DRAW_BETWEEN);

    private final Area area;
    private final Set<MeshHook> needed;
    private boolean ready;

    MeshPart(Area area, MeshHook first, MeshHook... more) {
        this.area = area;
        this.needed = EnumSet.of(first, more);
    }

    boolean ready() {
        return ready;
    }

    static void update() {
        for (var part : values()) part.ready = part.needed.stream().allMatch(MeshHook::hasRun) && !part.area.shared();
    }
}
