package dev.freeframes.paths;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.freeframes.entity.EntityMeshes;
import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.ClientBootstrap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.gui.font.FontManager;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.Lightmap;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.GameRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.resources.model.sprite.AtlasManager;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.VanillaPackResourcesBuilder;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleReloadInstance;
import net.minecraft.util.Unit;
import net.minecraft.util.thread.BlockableEventLoop;

final class Stage {
    final FakeGpu gpu = new FakeGpu();
    final ModelManager models;
    private final GameRenderState state = new GameRenderState();
    private final AtlasManager atlases;
    private final ResourceManager resources;
    private final ShaderManager shaders;
    private final RenderBuffers buffers;
    private final FeatureRenderDispatcher dispatcher;

    Stage() throws ReflectiveOperationException, InterruptedException {
        startRegistries();
        RenderSystem.initRenderThread();
        RenderSystem.initRenderer(gpu.device());
        var vanilla = new VanillaPackResourcesBuilder().exposeNamespace("minecraft").pushJarResources()
            .build(new PackLocationInfo("vanilla", Component.literal("vanilla"), PackSource.BUILT_IN, Optional.empty()));
        resources = new MultiPackResourceManager(PackType.CLIENT_RESOURCES, List.of(Host.pack(vanilla)));
        var textures = new TextureManager(resources);
        shaders = new ShaderManager(textures, failure -> { throw new IllegalStateException(failure); });
        createGame(textures);
        startSodium();
        Host.prepare(resources);
        reloadShaders();
        buffers = new RenderBuffers(1);
        atlases = new AtlasManager(textures, 0);
        models = new ModelManager(BlockColors.createDefault(), atlases, null);
        load(atlases, models);
        state.optionsRenderState.glintSpeed = 0;
        dispatcher = new FeatureRenderDispatcher(buffers, models, atlases, null, state);
    }

    TextureAtlasSprite sprite() {
        return atlases.get(new SpriteId(TextureAtlas.LOCATION_BLOCKS, Identifier.withDefaultNamespace("block/stone")));
    }

    EntityRendererProvider.Context entityContext() {
        return Host.context(resources, atlases);
    }

    List<FakeGpu.Draw> frame(Consumer<SubmitNodeStorage> scene) {
        EntityMeshes.startLevel();
        return original(scene);
    }

    List<FakeGpu.Draw> original(Consumer<SubmitNodeStorage> scene) {
        gpu.draws.clear();
        var storage = Host.scene();
        scene.accept(storage);
        Host.draw(dispatcher, storage);
        buffers.endFrame();
        RenderSystem.getDynamicUniforms().reset();
        return List.copyOf(gpu.draws);
    }

    void reloadShaders() throws InterruptedException {
        load(shaders);
    }

    void improveTransparency(boolean improved) {
        state.optionsRenderState.improvedTransparency = improved;
    }

    private static void startRegistries() throws ReflectiveOperationException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        ClientBootstrap.bootstrap();
        Registries.freeze();
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(Host.registries())
            .forEach(DataComponentInitializers.PendingComponents::apply);
    }

    private void createGame(TextureManager textures) throws ReflectiveOperationException {
        var game = Blank.create(Minecraft.class);
        Blank.set(Minecraft.class, null, "instance", game);
        Blank.set(BlockableEventLoop.class, game, "pendingRunnables", new ConcurrentLinkedQueue<Runnable>());
        Blank.set(Minecraft.class, game, "gameThread", Thread.currentThread());
        Blank.set(Minecraft.class, game, "options", new Options(game, new File(".")));
        Blank.set(Minecraft.class, game, "textureManager", textures);
        Blank.set(Minecraft.class, game, "shaderManager", shaders);
        var fonts = Blank.create(FontManager.class);
        Blank.set(FontManager.class, fonts, "fontSets", new HashMap<>());
        Blank.set(Minecraft.class, game, "fontManager", fonts);
        var renderer = Blank.create(GameRenderer.class);
        Blank.set(GameRenderer.class, renderer, "overlayTexture", new OverlayTexture());
        Blank.set(GameRenderer.class, renderer, "lightmap", new Lightmap());
        Blank.set(GameRenderer.class, renderer, "mainRenderTarget", Host.target());
        Blank.set(GameRenderer.class, renderer, "gameRenderState", state);
        Blank.set(Minecraft.class, game, "gameRenderer", renderer);
        var level = Blank.create(LevelRenderer.class);
        Blank.set(LevelRenderer.class, level, "targets", new LevelTargetBundle());
        Blank.set(Minecraft.class, game, "levelRenderer", level);
    }

    private static void startSodium() {
        for (var entry : FabricLoader.getInstance().getEntrypointContainers("client", ClientModInitializer.class)) {
            if (entry.getProvider().getMetadata().getId().equals("sodium")) entry.getEntrypoint().onInitializeClient();
        }
    }

    private void load(PreparableReloadListener... parts) throws InterruptedException {
        var tasks = new LinkedBlockingQueue<Runnable>();
        var loading = SimpleReloadInstance.create(resources, List.of(parts), ForkJoinPool.commonPool(), tasks::add,
            CompletableFuture.completedFuture(Unit.INSTANCE), false);
        while (!loading.isDone()) {
            var task = tasks.poll(20, TimeUnit.MILLISECONDS);
            if (task != null) task.run();
        }
        loading.checkExceptions();
    }
}
