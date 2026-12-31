package dev.freeframes.paths;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.client.resources.model.sprite.AtlasManager;
import net.minecraft.client.resources.palette.PalettedTextureManager;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.VanillaPackResources;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Unit;

final class Host {
    private static final long UNIFORM_BYTES = 1024;

    private Host() {}

    static PackResources pack(VanillaPackResources vanilla) {
        return vanilla.fullResources();
    }

    static HolderLookup.Provider registries() {
        return VanillaRegistries.createReloadableLookup(VanillaRegistries.createWorldLookup());
    }

    static void prepare(ResourceManager resources) {
        GameRenderer.preloadUiShader(resources);
        var uniforms = RenderSystem.getDevice().createBuffer(() -> "uniforms", GpuBuffer.USAGE_UNIFORM, UNIFORM_BYTES);
        RenderSystem.setProjectionMatrix(uniforms.slice(), ProjectionType.PERSPECTIVE);
        RenderSystem.setShaderFog(uniforms.slice());
        RenderSystem.setShaderLights(uniforms.slice());
        RenderSystem.setGlobalSettingsUniform(uniforms);
    }

    static boolean drawsTransparencyInStages() {
        return true;
    }

    static List<UvMapping> textures(TextureAtlasSprite sprite) {
        return Arrays.asList(null, sprite, new Palette());
    }

    private static final class Palette implements PalettedTextureManager.Handle {
        @Override
        public Identifier textureLocation() {
            return TextureAtlas.LOCATION_BLOCKS;
        }

        @Override
        public float getU(float offset) {
            return (16 + offset * 64) / 512;
        }

        @Override
        public float getV(float offset) {
            return (48 + offset * 32) / 256;
        }
    }

    static SubmitNodeStorage scene() {
        var scene = new SubmitNodeStorage();
        scene.setUseImprovedTransparency(Minecraft.getInstance().gameRenderer.useImprovedTransparency());
        return scene;
    }

    static RenderTarget target() {
        return new TextureTarget("main", 64, 64, GpuFormat.RGBA8_UNORM, GpuFormat.D32_FLOAT);
    }

    static void draw(FeatureRenderDispatcher dispatcher, SubmitNodeStorage scene) {
        try (var frame = dispatcher.prepareFrame(scene)) {
            RenderSystem.resizeAllAutoStorageIndexBuffers();
            try (var pass = Passes.open(Minecraft.getInstance().gameRenderer.mainRenderTarget())) {
                FeatureRenderDispatcher.renderAllFeatures(pass, frame);
            }
        }
    }

    static EntityRendererProvider.Context context(ResourceManager resources, AtlasManager atlases) {
        var textures = Minecraft.getInstance().getTextureManager();
        return new EntityRendererProvider.Context(null, null, null, null, resources, EntityModelSet.vanilla(), null, atlases, null, null, new PalettedTextureManager(resources, textures));
    }

    static void submit(SubmitNodeStorage out, Model<Unit> model, PoseStack pose, RenderType type, int light, int overlay, int color, UvMapping texture) {
        out.submitModel(model, Unit.INSTANCE, pose, type, light, overlay, color, texture, 0);
    }
}
