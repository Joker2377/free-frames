package dev.freeframes.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

class PoseCacheTest {
    private final PoseCache cache = new PoseCache();

    @Test
    void sharesEqualPosesOfTheSameModelAndState() {
        var model = new Object();
        var state = new Object();
        cache.put(model, state, new Matrix4f().translate(1, 2, 3), 12);
        assertEquals(12, cache.get(model, state, new Matrix4f().translate(1, 2, 3)));
    }

    @Test
    void keepsModelsStatesAndPosesApart() {
        var model = new Object();
        var state = new Object();
        cache.put(model, state, new Matrix4f(), 12);
        assertEquals(PoseCache.MISSING, cache.get(new Object(), state, new Matrix4f()));
        assertEquals(PoseCache.MISSING, cache.get(model, new Object(), new Matrix4f()));
        assertEquals(PoseCache.MISSING, cache.get(model, state, new Matrix4f().scale(2)));
    }

    @Test
    void remembersRefusals() {
        var model = new Object();
        cache.put(model, model, new Matrix4f(), PoseCache.REFUSED);
        assertEquals(PoseCache.REFUSED, cache.get(model, model, new Matrix4f()));
    }

    @Test
    void keepsEverythingWhileGrowing() {
        var models = new Object[2000];
        for (int i = 0; i < models.length; i++) cache.put(models[i] = new Object(), cache, new Matrix4f().translate(i, 0, 0), i);
        for (int i = 0; i < models.length; i++) assertEquals(i, cache.get(models[i], cache, new Matrix4f().translate(i, 0, 0)));
    }

    @Test
    void layersWithEqualStatesShareBones() {
        var model = new Object();
        cache.put(model, Float.valueOf(0.25F), new Matrix4f(), 7);
        assertEquals(7, cache.get(model, Float.valueOf(0.25F), new Matrix4f()));
        assertEquals(PoseCache.MISSING, cache.get(model, null, new Matrix4f()));
    }
}
