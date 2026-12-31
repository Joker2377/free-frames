package dev.loadweave.paths;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.loadweave.entity.EntityMeshes;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.function.Consumer;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.entity.CreeperRenderer;
import net.minecraft.client.renderer.entity.WardenRenderer;
import net.minecraft.client.renderer.entity.state.CreeperRenderState;
import net.minecraft.client.renderer.entity.state.WardenRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class Paths implements PreLaunchEntrypoint {
    private static final int BRIGHT = 0xF000F0;
    private static final int SETTLED = 5;
    private static final int ANIMATION = 60;
    private static final int ITEMS_BETWEEN_RELOADS = 300;

    private Stage stage;

    @Override
    public void onPreLaunch() {
        int code = 1;
        try {
            stage = new Stage();
            vanillaItems();
            creeper();
            warden();
            reload();
            check(stage.gpu.broken.isEmpty(), "shaders do not compile: " + stage.gpu.broken);
            check(stage.gpu.compiled.stream().anyMatch(name -> name.startsWith("loadweave:")), "our shaders were not compiled");
            System.out.println("LOADWEAVE_PATHS_OK");
            code = 0;
        } catch (Throwable failure) {
            failure.printStackTrace();
        }
        System.exit(code);
    }

    private void vanillaItems() throws IOException {
        var slow = new TreeSet<String>();
        int seen = 0;
        for (var item : BuiltInRegistries.ITEM) {
            if (++seen % ITEMS_BETWEEN_RELOADS == 0) EntityMeshes.reloaded();
            if (!settled(scene(item)).stream().allMatch(FakeGpu.Draw::meshed)) slow.add(BuiltInRegistries.ITEM.getKey(item).getPath());
        }
        System.out.println("Items with meshes: " + (seen - slow.size()) + " of " + seen);
        var known = new TreeSet<String>();
        try (var file = Paths.class.getResourceAsStream("/original-items.txt")) {
            new String(file.readAllBytes(), StandardCharsets.UTF_8).lines().forEach(known::add);
        }
        var lost = new TreeSet<>(slow);
        lost.removeAll(known);
        var gained = new TreeSet<>(known);
        gained.removeAll(slow);
        check(lost.isEmpty() && gained.isEmpty(), "no longer meshed: " + lost + "; meshed now: " + gained);
    }

    private void creeper() {
        var renderer = new CreeperRenderer(stage.entityContext());
        var state = new CreeperRenderState();
        state.lightCoords = BRIGHT;
        state.scale = state.ageScale = 1;
        var draws = settled(out -> renderer.submit(state, new PoseStack(), out, new CameraRenderState()));
        check(!draws.isEmpty() && draws.stream().allMatch(FakeGpu.Draw::meshed), "creeper without a mesh: " + draws);
    }

    private void warden() {
        var renderer = new WardenRenderer(stage.entityContext());
        var state = new WardenRenderState();
        state.lightCoords = BRIGHT;
        state.scale = state.ageScale = 1;
        state.heartAnimation = state.tendrilAnimation = 0.5f;
        for (int age = 0; age < ANIMATION; age++) {
            state.ageInTicks = age;
            var draws = stage.frame(out -> renderer.submit(state, new PoseStack(), out, new CameraRenderState()));
            check(draws.size() > 1, "the warden lost its glowing layers");
            check(draws.stream().map(FakeGpu.Draw::meshed).distinct().count() == 1, "the layers of the warden differ: " + draws);
        }
    }

    private void reload() throws ReflectiveOperationException {
        settled(scene(Items.DIAMOND_SWORD));
        var meshes = new ArrayList<>(stage.gpu.buffers.stream().filter(buffer -> buffer.label.equals(FakeGpu.MESH_BUFFER)).toList());
        check(meshes.stream().anyMatch(buffer -> !buffer.isClosed()), "no mesh was kept");
        stage.reloadShaders();
        check(meshes.stream().allMatch(FakeGpu.Buffer::isClosed), "a reload leaks meshes");
        check(settled(scene(Items.DIAMOND_SWORD)).stream().allMatch(FakeGpu.Draw::meshed), "no meshes after a reload");
    }

    private Consumer<SubmitNodeStorage> scene(Item item) {
        var state = new ItemStackRenderState();
        new ItemModelResolver(stage.models).updateForTopItem(state, new ItemStack(item), ItemDisplayContext.GROUND, null, null, 0);
        return out -> state.submit(new PoseStack(), out, BRIGHT, OverlayTexture.NO_OVERLAY, 0);
    }

    private List<FakeGpu.Draw> settled(Consumer<SubmitNodeStorage> scene) {
        for (int i = 1; i < SETTLED; i++) stage.frame(scene);
        return stage.frame(scene);
    }

    private static void check(boolean passed, String message) {
        if (!passed) throw new AssertionError(message);
    }
}
