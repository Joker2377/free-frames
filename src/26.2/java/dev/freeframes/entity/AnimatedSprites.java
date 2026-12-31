package dev.freeframes.entity;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

final class AnimatedSprites {
    private static final boolean PAUSES_UNUSED = FabricLoader.getInstance().isModLoaded("sodium");
    private static final MethodHandle MARK = PAUSES_UNUSED ? find() : null;

    private AnimatedSprites() {}

    private static MethodHandle find() {
        try {
            var api = Class.forName("net.caffeinemc.mods.sodium.api.texture.SpriteUtil");
            var lookup = MethodHandles.publicLookup();
            Object instance = lookup.findStaticGetter(api, "INSTANCE", api).invoke();
            return lookup.findVirtual(api, "markSpriteActive", MethodType.methodType(void.class, TextureAtlasSprite.class)).bindTo(instance);
        } catch (Throwable missing) {
            return null;
        }
    }

    static boolean cannotKeepRunning(TextureAtlasSprite sprite) {
        return PAUSES_UNUSED && MARK == null && sprite != null && sprite.contents().isAnimated();
    }

    static void drawn(TextureAtlasSprite sprite) {
        if (MARK == null) return;
        try {
            MARK.invokeExact(sprite);
        } catch (Throwable failure) {
            throw new IllegalStateException("Cannot keep an animated texture running", failure);
        }
    }
}
