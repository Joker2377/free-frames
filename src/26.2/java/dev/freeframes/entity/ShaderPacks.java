package dev.freeframes.entity;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.function.BooleanSupplier;
import net.fabricmc.loader.api.FabricLoader;

final class ShaderPacks {
    private static final BooleanSupplier inUse = find();

    private ShaderPacks() {}

    static boolean inUse() {
        return inUse.getAsBoolean();
    }

    private static BooleanSupplier find() {
        if (!FabricLoader.getInstance().isModLoaded("iris")) return () -> false;
        try {
            var api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            var lookup = MethodHandles.publicLookup();
            Object iris = lookup.findStatic(api, "getInstance", MethodType.methodType(api)).invoke();
            var question = lookup.findVirtual(api, "isShaderPackInUse", MethodType.methodType(boolean.class)).bindTo(iris);
            return () -> {
                try {
                    return (boolean) question.invoke();
                } catch (Throwable failure) {
                    return true;
                }
            };
        } catch (Throwable missing) {
            return () -> true;
        }
    }
}
