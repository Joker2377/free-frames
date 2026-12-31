package dev.freeframes;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.IdentityHashMap;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class SupportReuse {
    private static final int EXPECTED_SHAPES = 4096;
    private static volatile SupportReuse active;

    private final Thread owner = Thread.currentThread();
    private final IdentityHashMap<VoxelShape, IdentityHashMap<VoxelShape, Boolean>> masks = new IdentityHashMap<>();

    public static void start() {
        active = new SupportReuse();
    }

    public static void stop() {
        active = null;
    }

    public static boolean evaluate(VoxelShape face, VoxelShape mask, BooleanOp operation, Operation<Boolean> original) {
        var cache = active;
        if (cache == null || cache.owner != Thread.currentThread() || operation != BooleanOp.ONLY_SECOND) {
            return original.call(face, mask, operation);
        }
        var results = cache.masks.computeIfAbsent(mask, ignored -> new IdentityHashMap<>(EXPECTED_SHAPES));
        Boolean value = results.get(face);
        if (value != null) return value;
        boolean result = original.call(face, mask, operation);
        results.put(face, result);
        return result;
    }
}
