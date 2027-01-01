package dev.freeframes;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public enum Area {
    ITEM_MESHES(Set.of("sodium", "immediatelyfast", "polydium", "polydium-iris-vulkan", "iris", "xaerolib", "euphoria_patcher", "skyhanni",
        "entity_texture_features", "physicsmod", "fusion", "render-chest"),
        touched("net.minecraft.client.renderer.feature.ItemFeatureRenderer", "buildGroup", "prepareSubmit", "prepareMainSubmit", "prepareFoilSubmit",
            "getFoilBuffer", "computeFoilDecalPose", "useTransparentGlint", "getLayerColorSafe"),
        touched("com.mojang.blaze3d.vertex.VertexConsumer", "putBakedQuad", "addVertex"),
        touched("net.minecraft.client.renderer.rendertype.PreparedRenderType", "drawFromBuffer", "draw"),
        touched("net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer$Group", "<init>", "getVertexBuilder", "getOrAddDraw"),
        touched("net.minecraft.client.renderer.StagedVertexBuffer", "getVertexBuilder"),
        touched("net.minecraft.client.renderer.StagedVertexBuffer$Draw", "append"),
        touched("net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer", "getVertexBuilder")),
    ITEM_COLORS(Set.of(),
        touched("net.minecraft.client.renderer.feature.ItemFeatureRenderer", "getLayerColorSafe")),
    MODEL_MESHES(Models.TRUSTED_FOR_MOBS, Models.PLACES),
    PLAYER_MESHES(Models.TRUSTED, Models.PLACES),
    SIDEBAR(Set.of("polydium", "fancymenu"),
        changed("net.minecraft.client.gui.Font", "width"),
        changed("net.minecraft.client.StringSplitter", "stringWidth"),
        changed("net.minecraft.network.chat.MutableComponent", "getVisualOrderText"),
        changed("net.minecraft.client.resources.language.ClientLanguage", "getVisualOrder"),
        changed("net.minecraft.util.StringDecomposer", "iterateFormatted")),
    AMBIENT(Set.of("lithium", "polydium", "flashback", "waterdripsound"),
        touched("net.minecraft.client.multiplayer.ClientLevel", "animateTick", "doAnimateTick"),
        touched("net.minecraft.world.level.block.Block", "animateTick")),
    AMBIENT_PICKS(Set.of("lithium", "polydium"),
        touched("net.minecraft.client.multiplayer.ClientLevel", "animateTick", "doAnimateTick"),
        touched("net.minecraft.world.level.levelgen.LegacyRandomSource", "next", "setSeed", "nextInt"),
        touched("net.minecraft.world.level.levelgen.BitRandomSource", "nextInt")),
    MOTION(Set.of(),
        touched("net.minecraft.world.entity.InterpolationHandler", "interpolate")),
    LOADING_PAGES(Set.of("polydium"),
        touched("net.minecraft.client.gui.screens.LoadingOverlay", "extractProgressBar"),
        changed("net.minecraft.client.gui.screens.LoadingOverlay", "extractRenderState"),
        changed("net.minecraft.client.gui.screens.LevelLoadingScreen", "extractRenderState"),
        replaced("net.minecraft.client.gui.screens.LevelLoadingScreen", "extractBackground")),
    TRANSITIONS(Set.of(),
        replaced("net.minecraft.client.gui.screens.LevelLoadingScreen", "extractRenderState", "extractBackground")),
    BACKGROUND(Set.of(),
        changed("net.minecraft.client.gui.screens.LoadingOverlay", "extractRenderState")),
    FONTS(Set.of(),
        changed("net.minecraft.client.gui.font.FontSet", "selectProviders")),
    TRANSLATIONS(Set.of(),
        changed("net.minecraft.client.resources.language.LanguageManager", "onResourceManagerReload")),
    RESOURCES(Set.of("sodium"),
        touched("net.minecraft.client.Minecraft", "reloadResourcePacks", "onResourceLoadFinished"),
        changed("net.minecraft.server.packs.resources.MultiPackResourceManager", "getResource", "getResourceStack", "listResources", "listResourceStacks"),
        changed("net.minecraft.server.packs.resources.FallbackResourceManager", "getResource", "getResourceStack", "listResources", "listResourceStacks")),
    ZIP(Set.of(),
        wrapped("net.minecraft.server.packs.FilePackResources", "listResources", "entries")),
    REPORT(Set.of(),
        wrapped("net.minecraft.client.main.Main", "main", "preload"));

    private static final class Models {
        static final Set<String> TRUSTED = Set.of("sodium", "immediatelyfast", "polydium", "polydium-iris-vulkan", "iris", "xaerominimap", "xaerolib",
            "euphoria_patcher", "fusion", "geckolib", "render-chest");
        static final Set<String> TRUSTED_FOR_MOBS = Stream.concat(TRUSTED.stream(), Stream.of("skinlayers3d", "overflowanimations"))
            .collect(Collectors.toUnmodifiableSet());
        static final Place[] PLACES = {
            touched("net.minecraft.client.renderer.feature.ModelFeatureRenderer", "buildGroup", "prepareModel"),
            touched("com.mojang.blaze3d.vertex.VertexConsumer", "addVertex"),
            touched("net.minecraft.client.renderer.rendertype.PreparedRenderType", "drawFromBuffer", "draw"),
            touched("net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer$Group", "<init>", "getVertexBuilder", "getOrAddDraw"),
            touched("net.minecraft.client.renderer.StagedVertexBuffer", "getVertexBuilder"),
            touched("net.minecraft.client.renderer.StagedVertexBuffer$Draw", "append"),
            touched("net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer", "getVertexBuilder"),
            touched("net.minecraft.client.model.Model", "renderToBuffer"),
            touched("net.minecraft.client.model.geom.ModelPart", "render", "compile", "translateAndRotate"),
            touched("net.minecraft.client.model.geom.ModelPart$Cube", "compile")
        };
    }

    private enum Limit { TOUCHED, CHANGED, REPLACED, WRAPPED }

    private record Place(String type, Set<String> methods, Limit limit, String call) {
        boolean changedBy(MixinHook hook) {
            if (methods.stream().noneMatch(hook::reaches)) return false;
            return switch (limit) {
                case TOUCHED -> true;
                case CHANGED -> hook.effect() != MixinHook.Effect.ADDS;
                case REPLACED -> hook.effect() == MixinHook.Effect.REPLACES;
                case WRAPPED -> hook.wraps(call);
            };
        }
    }

    private final Set<String> trusted;
    private final List<Place> places;
    private volatile Set<String> others;

    Area(Set<String> trusted, Place... places) {
        this.trusted = trusted;
        this.places = List.of(places);
    }

    private static Place touched(String type, String... methods) {
        return new Place(type, Set.of(methods), Limit.TOUCHED, null);
    }

    private static Place changed(String type, String... methods) {
        return new Place(type, Set.of(methods), Limit.CHANGED, null);
    }

    private static Place replaced(String type, String... methods) {
        return new Place(type, Set.of(methods), Limit.REPLACED, null);
    }

    private static Place wrapped(String type, String method, String call) {
        return new Place(type, Set.of(method), Limit.WRAPPED, call);
    }

    public boolean shared() {
        return !others().isEmpty();
    }

    Set<String> others() {
        var known = others;
        if (known == null) others = known = find();
        return known;
    }

    private Set<String> find() {
        var found = new TreeSet<String>();
        for (var place : places) {
            for (var mixin : ForeignMixins.on(place.type)) {
                if (!trusted.contains(mixin.mod()) && mixin.hooks().stream().anyMatch(place::changedBy)) found.add(mixin.mod());
            }
        }
        return Set.copyOf(found);
    }
}
