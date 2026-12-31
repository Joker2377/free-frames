package dev.freeframes.entity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.palette.PalettedTextureManager;

public final class SubmitParts {
    private SubmitParts() {}

    public static boolean drawnInStages(RenderType type) {
        return type.hasBlending() && !type.forceSolidModelPhase() && Minecraft.getInstance().gameRenderer.useImprovedTransparency();
    }

    public static boolean isLinear(UvMapping texture) {
        return texture == null || texture instanceof TextureAtlasSprite || texture instanceof PalettedTextureManager.Handle;
    }

    static UvMapping texture(ModelFeatureRenderer.Submit<?> submit) {
        return submit.uvMapping();
    }

    static boolean isSolid(RenderType type) {
        return !type.hasBlending();
    }

    static RenderType shining(BakedQuad.MaterialInfo material) {
        return material.itemGlintRenderType();
    }

    static RenderType glintLayer() {
        return null;
    }
}
