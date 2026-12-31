package dev.freeframes.paths;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.freeframes.entity.EntityMeshes;
import dev.freeframes.entity.PlainSkin;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeSet;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.entity.CreeperRenderer;
import net.minecraft.client.renderer.entity.WardenRenderer;
import net.minecraft.client.renderer.entity.state.CreeperRenderState;
import net.minecraft.client.renderer.entity.state.WardenRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;

public final class Paths implements PreLaunchEntrypoint {
    private static final int BRIGHT = 0xF000F0;
    private static final int SETTLED = 5;
    private static final int POSES = 8;
    private static final int FACE = 4;
    private static final boolean ANY_ORDER = FabricLoader.getInstance().isModLoaded("sodium");
    private static final RenderType SKIN = RenderTypes.entityCutout(Identifier.withDefaultNamespace("textures/entity/creeper/creeper.png"));
    private static final int ANIMATION = 60;
    private static final int ITEMS_BETWEEN_RELOADS = 300;

    private final Random random = new Random(1);
    private Stage stage;

    @Override
    public void onPreLaunch() {
        int code = 1;
        try {
            stage = new Stage();
            vanillaItems();
            everyModel();
            creeper();
            warden();
            layeredTransparency();
            playerSkin();
            reload();
            check(stage.gpu.broken.isEmpty(), "shaders do not compile: " + stage.gpu.broken);
            check(stage.gpu.compiled.stream().anyMatch(name -> name.startsWith("freeframes:")), "our shaders were not compiled");
            System.out.println("FREEFRAMES_PATHS_OK");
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
            String name = BuiltInRegistries.ITEM.getKey(item).getPath();
            if (!settled(scene(item)).stream().allMatch(Recording.Draw::meshed)) slow.add(name);
            var state = state(item);
            for (int i = 0; i < POSES; i++) {
                var pose = pose(true);
                int light = light();
                int overlay = random.nextInt(16) | random.nextInt(16) << 16;
                compare(name, out -> state.submit(copy(pose), out, light, overlay, 0));
            }
        }
        System.out.println("Items with meshes: " + (seen - slow.size()) + " of " + seen);
        var known = new TreeSet<String>();
        for (var list : List.of("/original-items.txt", "/original-items-here.txt")) {
            try (var file = Paths.class.getResourceAsStream(list)) {
                if (file != null) new String(file.readAllBytes(), StandardCharsets.UTF_8).lines().forEach(known::add);
            }
        }
        var lost = new TreeSet<>(slow);
        lost.removeAll(known);
        var gained = new TreeSet<>(known);
        gained.removeAll(slow);
        check(lost.isEmpty() && gained.isEmpty(), "no longer meshed: " + lost + "; meshed now: " + gained);
    }

    private void everyModel() {
        var shapes = EntityModelSet.vanilla();
        var layers = ModelLayers.getKnownLocations().toList();
        var textures = Host.textures(stage.sprite());
        int meshed = 0;
        for (var layer : layers) {
            var root = shapes.bakeLayer(layer);
            var model = new Model.Simple(root, RenderTypes::entityCutout);
            for (int i = 0; i < POSES; i++) {
                var texture = textures.get(i % textures.size());
                root.getAllParts().forEach(this::move);
                var pose = pose(random.nextBoolean());
                int light = light();
                int overlay = random.nextInt(16) | random.nextInt(16) << 16;
                int color = random.nextInt();
                if (compare(layer.toString(), out -> Host.submit(out, model, copy(pose), SKIN, light, overlay, color, texture))) meshed++;
            }
        }
        System.out.println("Models with equal corners: " + layers.size() + ", " + meshed + " of " + layers.size() * POSES + " poses meshed");
        check(meshed > layers.size() * POSES / 2, "most models are drawn like the original");
    }

    private void move(ModelPart part) {
        part.setRotation(angle(), angle(), angle());
        part.x += random.nextFloat() - 0.5f;
        part.y += random.nextFloat() - 0.5f;
        part.xScale = part.yScale = part.zScale = 0.5f + random.nextFloat();
        part.visible = random.nextInt(8) != 0;
    }

    private boolean compare(String name, Consumer<SubmitNodeStorage> scene) {
        var expected = stage.original(scene);
        check(expected.stream().noneMatch(Recording.Draw::meshed), name + " was not drawn like the original");
        var expectedCorners = corners(expected);
        var drawn = stage.frame(scene);
        var corners = corners(drawn);
        check(corners.keySet().equals(expectedCorners.keySet()), name + " is drawn with " + corners.keySet() + " instead of " + expectedCorners.keySet());
        corners.forEach((shader, found) -> {
            var wanted = expectedCorners.get(shader);
            check(found.size() == wanted.size(), name + " has " + found.size() + " corners instead of " + wanted.size());
            int next = 0;
            var left = faces(found);
            for (var face : faces(wanted)) {
                int own = 0;
                while (own < left.size() && !same(left.get(own), face)) own = ANY_ORDER ? own + 1 : left.size();
                check(own < left.size(), name + " differs at face " + next + ": " + (left.isEmpty() ? "" : left.getFirst()) + " instead of " + face);
                left.remove(own);
                next++;
            }
        });
        return drawn.stream().anyMatch(Recording.Draw::meshed);
    }

    private static List<List<Corner>> faces(List<Corner> corners) {
        var faces = new LinkedList<List<Corner>>();
        for (int i = 0; i < corners.size(); i += FACE) faces.add(corners.subList(i, i + FACE));
        return faces;
    }

    private static boolean same(List<Corner> own, List<Corner> original) {
        for (int i = 0; i < FACE; i++) if (!own.get(i).matches(original.get(i))) return false;
        return true;
    }

    private static Map<Object, List<Corner>> corners(List<Recording.Draw> draws) {
        var corners = new HashMap<Object, List<Corner>>();
        for (var draw : draws) if (!draw.corners().isEmpty()) corners.computeIfAbsent(List.of(draw.shader(), draw.inputs()), shader -> new ArrayList<>()).addAll(draw.corners());
        return corners;
    }

    private PoseStack pose(boolean even) {
        var pose = new PoseStack();
        pose.translate(random.nextFloat() * 64 - 32, random.nextFloat() * 64 - 32, random.nextFloat() * 64 - 32);
        pose.last().rotate(new Quaternionf().rotationXYZ(angle(), angle(), angle()));
        float size = 0.25f + random.nextFloat() * 2;
        pose.scale(size, even ? size : size * 1.5f, size);
        return pose;
    }

    private static PoseStack copy(PoseStack from) {
        var pose = new PoseStack();
        pose.last().set(from.last());
        return pose;
    }

    private float angle() {
        return (random.nextFloat() * 2 - 1) * (float) Math.PI;
    }

    private int light() {
        return random.nextInt(16) << 4 | random.nextInt(16) << 20;
    }

    private void creeper() {
        var renderer = new CreeperRenderer(stage.entityContext());
        var state = new CreeperRenderState();
        state.lightCoords = BRIGHT;
        state.scale = state.ageScale = 1;
        var draws = settled(out -> renderer.submit(state, new PoseStack(), out, new CameraRenderState()));
        check(!draws.isEmpty() && draws.stream().allMatch(Recording.Draw::meshed), "creeper without a mesh: " + draws);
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
            check(draws.stream().map(Recording.Draw::meshed).distinct().count() == 1, "the layers of the warden differ: " + draws);
        }
    }

    private void layeredTransparency() {
        if (!Host.drawsTransparencyInStages()) return;
        stage.improveTransparency(true);
        creeper();
        check(settled(scene(Items.GLASS)).stream().noneMatch(Recording.Draw::meshed), "a mesh is drawn in the stages of improved transparency");
        stage.improveTransparency(false);
    }

    private static void playerSkin() {
        var skin = Minecraft.getInstance().getTextureManager().getTexture(Identifier.withDefaultNamespace("textures/entity/player/wide/steve.png"));
        check(skin instanceof PlainSkin plain && plain.freeframes$plain(), "the default skin is not known to be free of blending");
    }

    private void reload() throws InterruptedException {
        settled(scene(Items.DIAMOND_SWORD));
        var meshes = new ArrayList<>(stage.gpu.meshes);
        check(meshes.stream().anyMatch(buffer -> !buffer.getAsBoolean()), "no mesh was kept");
        stage.reloadShaders();
        check(meshes.stream().allMatch(BooleanSupplier::getAsBoolean), "a reload leaks meshes");
        check(settled(scene(Items.DIAMOND_SWORD)).stream().allMatch(Recording.Draw::meshed), "no meshes after a reload");
    }

    private ItemStackRenderState state(Item item) {
        var state = new ItemStackRenderState();
        new ItemModelResolver(stage.models).updateForTopItem(state, new ItemStack(item), ItemDisplayContext.GROUND, null, null, 0);
        return state;
    }

    private Consumer<SubmitNodeStorage> scene(Item item) {
        var state = state(item);
        return out -> state.submit(new PoseStack(), out, BRIGHT, OverlayTexture.NO_OVERLAY, 0);
    }

    private List<Recording.Draw> settled(Consumer<SubmitNodeStorage> scene) {
        for (int i = 1; i < SETTLED; i++) stage.frame(scene);
        return stage.frame(scene);
    }

    private static void check(boolean passed, String message) {
        if (!passed) throw new AssertionError(message);
    }
}
