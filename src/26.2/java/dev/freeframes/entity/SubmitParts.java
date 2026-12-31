package dev.freeframes.entity;

import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.OutputTarget;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;

public final class SubmitParts {
    private SubmitParts() {}

    public static boolean drawnInStages(RenderType type) {
        return false;
    }

    static TextureAtlasSprite texture(ModelFeatureRenderer.Submit<?> submit) {
        return submit.sprite();
    }

    static boolean isSolid(RenderType type) {
        return !type.hasBlending() && type.outputTarget() != OutputTarget.ITEM_ENTITY_TARGET;
    }

    static RenderType shining(BakedQuad.MaterialInfo material) {
        return material.itemRenderType();
    }

    static RenderType glintLayer() {
        return RenderTypes.glint();
    }
}
