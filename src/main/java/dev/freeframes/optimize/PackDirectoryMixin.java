package dev.freeframes.optimize;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.freeframes.Feature;
import dev.freeframes.PackDirectory;
import java.lang.ref.SoftReference;
import java.util.Enumeration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import net.minecraft.server.packs.FilePackResources;
import net.minecraft.server.packs.PackType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FilePackResources.class)
abstract class PackDirectoryMixin {
    @Shadow @Final private String prefix;
    @Unique private volatile SoftReference<PackDirectory> freeframes$directory = new SoftReference<>(null);

    @WrapOperation(method = "listResources", at = @At(value = "INVOKE",
        target = "Ljava/util/zip/ZipFile;entries()Ljava/util/Enumeration;"))
    private Enumeration<? extends ZipEntry> freeframes$matching(ZipFile zip, Operation<Enumeration<? extends ZipEntry>> original,
            @Local(argsOnly = true) PackType type, @Local(argsOnly = true, ordinal = 0) String namespace,
            @Local(argsOnly = true, ordinal = 1) String path) {
        if (!Feature.ZIP.active()) return original.call(zip);
        var directory = freeframes$directory.get();
        if (directory == null || !directory.owns(zip)) directory = freeframes$index(zip);
        var matches = directory.lookup(type.getDirectory(), namespace, path);
        return matches != null ? matches : original.call(zip);
    }

    @Unique
    private synchronized PackDirectory freeframes$index(ZipFile zip) {
        var directory = freeframes$directory.get();
        if (directory == null || !directory.owns(zip)) {
            directory = new PackDirectory(zip, prefix);
            freeframes$directory = new SoftReference<>(directory);
        }
        return directory;
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void freeframes$release(CallbackInfo ci) {
        freeframes$directory.clear();
    }
}
