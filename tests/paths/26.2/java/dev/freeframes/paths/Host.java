package dev.freeframes.paths;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.AtlasManager;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.VanillaPackResources;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Unit;

final class Host {
    private Host() {}

    static PackResources pack(VanillaPackResources vanilla) {
        return vanilla;
    }

    static HolderLookup.Provider registries() {
        return VanillaRegistries.createLookup();
    }

    static void prepare(ResourceManager resources) {}

    static boolean drawsTransparencyInStages() {
        return false;
    }

    static List<TextureAtlasSprite> textures(TextureAtlasSprite sprite) {
        return Arrays.asList(null, sprite);
    }

    static SubmitNodeStorage scene() {
        return new SubmitNodeStorage();
    }

    static RenderTarget target() {
        return new TextureTarget("main", 64, 64, true, GpuFormat.RGBA8_UNORM);
    }

    static void draw(FeatureRenderDispatcher dispatcher, SubmitNodeStorage scene) {
        dispatcher.renderAllFeatures(scene);
    }

    static EntityRendererProvider.Context context(ResourceManager resources, AtlasManager atlases) {
        return new EntityRendererProvider.Context(null, null, null, null, resources, EntityModelSet.vanilla(), null, atlases, null, null);
    }

    static void submit(SubmitNodeStorage out, Model<Unit> model, PoseStack pose, RenderType type, int light, int overlay, int color, TextureAtlasSprite texture) {
        out.submitModel(model, Unit.INSTANCE, pose, type, light, overlay, color, texture, 0, null);
    }
}
