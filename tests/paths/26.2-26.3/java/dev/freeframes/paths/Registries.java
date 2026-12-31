package dev.freeframes.paths;

import net.minecraft.core.registries.BuiltInRegistries;

final class Registries {
    private Registries() {}

    static void freeze() throws ReflectiveOperationException {
        var freeze = BuiltInRegistries.class.getDeclaredMethod("freeze");
        freeze.setAccessible(true);
        freeze.invoke(null);
    }
}
