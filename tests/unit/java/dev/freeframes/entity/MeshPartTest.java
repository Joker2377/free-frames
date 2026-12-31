package dev.freeframes.entity;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class MeshPartTest {
    @Test
    void everyPartWaitsOnlyForItsOwnHooks() {
        for (var hook : List.of(MeshHook.UPLOAD, MeshHook.DRAW_REST, MeshHook.FINISH, MeshHook.END_FRAME)) hook.ran();
        MeshPart.update();
        assertFalse(MeshPart.ITEMS.ready());
        MeshHook.SHADERS.ran();
        assertFalse(MeshPart.ITEMS.ready());
        MeshPart.update();
        assertTrue(MeshPart.ITEMS.ready());
        assertFalse(MeshPart.MODELS.ready());
        MeshHook.SUBMIT.ran();
        MeshHook.DRAW_BETWEEN.ran();
        MeshPart.update();
        assertTrue(MeshPart.MODELS.ready());
        assertFalse(MeshPart.TRANSLUCENT.ready());
        MeshHook.ORDER.ran();
        MeshPart.update();
        assertTrue(MeshPart.TRANSLUCENT.ready());
    }
}
