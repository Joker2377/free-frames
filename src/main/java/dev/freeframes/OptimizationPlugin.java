package dev.freeframes;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class OptimizationPlugin implements IMixinConfigPlugin {
    @Override public void onLoad(String pkg) {}

    @Override
    public boolean shouldApplyMixin(String targetClassName, String name) {
        return switch (name.substring(name.lastIndexOf('.') + 1)) {
            case "GuiOverlayAccess", "LoadingFrameMixin", "ReloadAccess", "ReloadPhaseAccess", "ReloadOverlayMixin", "ConnectAccess", "LevelLoadingAccess", "LevelLoadingMixin",
                 "LoadingBackgroundMixin", "TransferMixin" -> true;
            case "MessagePageMixin", "ReconfigPageMixin" -> available(Feature.LOADING_PAGES);
            case "TerrainTrackerMixin" -> available(Feature.TRANSITIONS);
            case "LanguageSwitchMixin", "ReloadListenersMixin" -> available(Feature.FAST_LANGUAGE);
            case "TranslationMixin" -> available(Feature.TRANSLATIONS);
            case "FontBatchAccess", "FontPreparationMixin", "FontResultMixin", "FontSelectionAccess" -> available(Feature.FONTS);
            case "PackDirectoryMixin" -> Settings.chosen(Feature.ZIP);
            case "AtlasRegionMixin" -> Settings.chosen(Feature.ATLAS);
            case "StartupMixin", "ReserveMixin" -> Settings.chosen(Feature.REPORT);
            case "BlocksMixin", "SupportMixin" -> Settings.chosen(Feature.SHAPES);
            case "SidebarHudMixin", "SidebarGraphicsMixin", "FontInvalidationMixin" -> Settings.chosen(Feature.SIDEBAR);
            case "AmbientSectionMixin", "AmbientEffectsMixin", "AttributeSystemAccess", "AttributeLayersAccess", "RandomSeedAccess" -> Settings.chosen(Feature.AMBIENT);
            case "MotionMixin" -> available(Feature.MOTION);
            case "PartAccessMixin", "DrawOrderMixin", "FeatureMeshMixin", "FeatureDrawMixin", "MeshUploadMixin", "MeshSubmitMixin", "MeshFrameMixin",
                 "MeshLevelMixin", "MeshReloadMixin", "MeshShadersMixin", "MeshSourceMixin", "PipelineOwnerMixin", "DownloadedSkinMixin", "PackSkinMixin", "TextureSkinMixin", "PlayerSkinMixin", "ItemBlendingMixin" -> Settings.chosen(Feature.MESHES);
            case "PipelineLifetimeMixin" -> Settings.chosen(Feature.RELOAD_FIX);
            case "SkyStateMixin", "SkyExtractionMixin", "SkyPassMixin" -> Settings.chosen(Feature.SKY_FIX);
            case "PacedSurfaceMixin", "PacedWindowsSurfaceMixin", "PacedEncoderMixin" -> Settings.chosen(Feature.PACING);
            default -> throw new IllegalStateException("Unknown Free Frames mixin " + name);
        };
    }

    private static boolean available(Feature feature) {
        return Settings.SYSTEM.unavailable(feature) == null;
    }

    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String name, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String name, ClassNode node, String mixin, IMixinInfo info) {}
}
