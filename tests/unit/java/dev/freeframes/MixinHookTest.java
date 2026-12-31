package dev.freeframes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

class MixinHookTest {
    abstract static class Adding {
        @Inject(method = "render(Lcom/example/Pose;)V", at = @At("HEAD"))
        private void watch(CallbackInfo ci) {}
    }

    abstract static class Replacing {
        @Inject(method = "Lcom/example/Part;render", at = @At("HEAD"), cancellable = true)
        private void stop(CallbackInfo ci) {}

        @WrapOperation(method = {"draw", "compile*"}, at = @At(value = "INVOKE", target = "Lcom/example/Zip;entries()Ljava/util/List;"))
        private Object swap(Object zip, Operation<Object> original) {
            return original.call(zip);
        }

        @Overwrite
        public void move() {}

        public void merged() {}
    }

    abstract static class Harmless {
        @Shadow public abstract void render();
        @Unique private int added;

        @Unique
        private void helper() {}
    }

    private static List<MixinHook> read(Class<?> mixin) throws IOException {
        var node = new ClassNode();
        try (var bytes = mixin.getResourceAsStream(mixin.getName().substring(mixin.getPackageName().length() + 1) + ".class")) {
            new ClassReader(bytes).accept(node, 0);
        }
        return MixinHook.of(node).stream().filter(hook -> !hook.method().startsWith("<")).toList();
    }

    private static MixinHook named(List<MixinHook> hooks, String method) {
        return hooks.stream().filter(hook -> hook.method().equals(method)).findFirst().orElseThrow();
    }

    @Test
    void seesHooksThatOnlyAdd() throws IOException {
        assertEquals(MixinHook.Effect.ADDS, named(read(Adding.class), "render").effect());
    }

    @Test
    void seesHooksThatReplace() throws IOException {
        var hooks = read(Replacing.class);
        for (var name : List.of("render", "move", "merged")) assertEquals(MixinHook.Effect.REPLACES, named(hooks, name).effect(), name);
        assertEquals(MixinHook.Effect.CHANGES, named(hooks, "draw").effect());
        assertTrue(named(hooks, "draw").wraps("entries"));
        assertTrue(named(hooks, "move").wraps("entries"));
        assertFalse(named(hooks, "draw").wraps("close"));
        assertFalse(named(read(Adding.class), "render").wraps("entries"));
        assertTrue(hooks.stream().anyMatch(hook -> hook.reaches("anything")));
    }

    @Test
    void ignoresAddedMembers() throws IOException {
        assertEquals(List.of(), read(Harmless.class));
    }
}
