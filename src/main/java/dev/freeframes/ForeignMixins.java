package dev.freeframes;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.transformer.meta.MixinMerged;

record ForeignMixins(String mod, List<MixinHook> hooks) {
    private static final String OWN = ForeignMixins.class.getPackageName() + ".";
    private static final ClassLoader LOADER = ForeignMixins.class.getClassLoader();
    private static final Map<String, List<ForeignMixins>> known = new ConcurrentHashMap<>();

    static List<ForeignMixins> on(String type) {
        return known.computeIfAbsent(type, ForeignMixins::find);
    }

    private static List<ForeignMixins> find(String type) {
        try {
            return Arrays.stream(Class.forName(type, false, LOADER).getDeclaredMethods()).map(method -> method.getAnnotation(MixinMerged.class))
                .filter(merged -> merged != null && !merged.mixin().startsWith(OWN)).map(MixinMerged::mixin).distinct().map(ForeignMixins::read).toList();
        } catch (ClassNotFoundException missing) {
            return List.of();
        } catch (LinkageError incomplete) {
            Log.LOG.warn("Cannot tell which mods change {}", type, incomplete);
            return List.of(new ForeignMixins(type, List.of(MixinHook.UNKNOWN)));
        }
    }

    private static ForeignMixins read(String mixin) {
        String path = mixin.replace('.', '/') + ".class";
        String mod = FabricLoader.getInstance().getAllMods().stream().filter(container -> container.findPath(path).isPresent())
            .map(container -> container.getMetadata().getId()).findFirst().orElse(mixin);
        try (var bytes = LOADER.getResourceAsStream(path)) {
            if (bytes == null) return new ForeignMixins(mod, List.of(MixinHook.UNKNOWN));
            var node = new ClassNode();
            new ClassReader(bytes).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG);
            return new ForeignMixins(mod, MixinHook.of(node));
        } catch (IOException | RuntimeException unreadable) {
            return new ForeignMixins(mod, List.of(MixinHook.UNKNOWN));
        }
    }
}
