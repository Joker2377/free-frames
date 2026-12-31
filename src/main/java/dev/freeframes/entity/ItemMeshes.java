package dev.freeframes.entity;

import dev.freeframes.Area;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState.FoilType;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.joml.Vector3f;
import org.joml.Vector3fc;

final class ItemMeshes {
    private static final int SETTLED_FRAMES = 3;
    private static final int MAX_VARIANTS = 16;
    private static final int MAX_ITEMS = 1024;
    private static final int MAX_QUADS = 2048;
    private static final long UNUSED_NANOS = TimeUnit.MINUTES.toNanos(1);
    private static final long SWEEP_NANOS = TimeUnit.SECONDS.toNanos(10);
    private static final boolean REAL_NORMALS = FabricLoader.getInstance().isModLoaded("sodium");
    private static final Reference2ObjectOpenHashMap<BakedQuad, List<Item>> items = new Reference2ObjectOpenHashMap<>();
    private static int count;
    private static int now;
    private static long nowNanos = System.nanoTime();
    private static long swept = nowNanos;

    private ItemMeshes() {}

    private static final class Item {
        final BakedQuad[] quads;
        final RenderType plain;
        final RenderType shining;
        final int tint;
        final TextureAtlasSprite[] animated;
        Mesh mesh;
        int frames;
        int lastFrame = -1;
        long lastSeen = nowNanos;

        Item(List<BakedQuad> quads) {
            this.quads = quads.toArray(BakedQuad[]::new);
            this.plain = commonType(this.quads, BakedQuad.MaterialInfo::itemRenderType);
            this.shining = plain == null ? null : commonType(this.quads, SubmitParts::shining);
            this.tint = this.quads[0].materialInfo().tintIndex();
            this.animated = Arrays.stream(this.quads).map(quad -> quad.materialInfo().sprite()).filter(sprite -> sprite.contents().isAnimated())
                .distinct().toArray(TextureAtlasSprite[]::new);
        }

        boolean is(List<BakedQuad> other) {
            if (other.size() != quads.length) return false;
            for (int i = 0; i < quads.length; i++) if (other.get(i) != quads[i]) return false;
            return true;
        }

        Mesh settled() {
            if (plain == null) return null;
            if (lastFrame != now) {
                lastFrame = now;
                lastSeen = nowNanos;
                frames++;
            }
            if (mesh == null && frames > SETTLED_FRAMES) mesh = build(quads);
            return mesh;
        }

        int color(int[] layers) {
            return tint >= 0 && tint < layers.length ? layers[tint] : -1;
        }
    }

    static List<ItemFeatureRenderer.Submit> take(List<ItemFeatureRenderer.Submit> submits, MeshGroup group) {
        List<ItemFeatureRenderer.Submit> rest = new ArrayList<>();
        List<Item> shining = new ArrayList<>();
        List<ItemFeatureRenderer.Submit> shiningSubmits = new ArrayList<>();
        var bones = new IntArrayList();
        var glint = SubmitParts.glintLayer();
        var glintPipeline = glint == null ? null : MeshPipelines.of(glint);
        for (var submit : submits) {
            boolean shines = submit.foilType() != FoilType.NONE;
            var item = submit.outlineColor() != 0 || submit.quads().isEmpty() || submit.quads().size() > MAX_QUADS
                || shines && (submit.foilType() != FoilType.STANDARD || glint != null && glintPipeline == null) ? null : find(submit.quads());
            if (item != null && item.tint >= submit.tintLayers().length && Area.ITEM_COLORS.shared()) item = null;
            var mesh = item == null ? null : item.settled();
            var type = mesh == null ? null : shines ? item.shining : item.plain;
            var pipeline = type == null ? null : MeshPipelines.of(type);
            int bone = pipeline == null ? PoseCache.REFUSED : EntityMeshes.placeItem(submit.pose().pose());
            if (bone == PoseCache.REFUSED) {
                rest.add(submit);
                continue;
            }
            for (var sprite : item.animated) AnimatedSprites.drawn(sprite);
            group.add(type, pipeline, mesh, 0, bone, item.color(submit.tintLayers()), submit.overlayCoords(), submit.lightCoords(), 0, 0, 1, 1);
            if (!shines || glint == null) continue;
            shining.add(item);
            shiningSubmits.add(submit);
            bones.add(bone);
        }
        for (int i = 0; i < shining.size(); i++) {
            var submit = shiningSubmits.get(i);
            group.add(glint, glintPipeline, shining.get(i).mesh, 0, bones.getInt(i), -1, submit.overlayCoords(), submit.lightCoords(), 0, 0, 1, 1);
        }
        return rest;
    }

    private static Item find(List<BakedQuad> quads) {
        var variants = items.get(quads.getFirst());
        if (variants != null) {
            for (var item : variants) if (item.is(quads)) return item;
            if (variants.size() >= MAX_VARIANTS) return null;
        }
        if (count >= MAX_ITEMS) return null;
        if (variants == null) items.put(quads.getFirst(), variants = new ArrayList<>(1));
        var item = new Item(quads);
        variants.add(item);
        count++;
        return item;
    }

    private static RenderType commonType(BakedQuad[] quads, Function<BakedQuad.MaterialInfo, RenderType> typeOf) {
        var first = quads[0].materialInfo();
        var type = typeOf.apply(first);
        if (!SubmitParts.isSolid(type)) return null;
        for (var quad : quads) {
            var material = quad.materialInfo();
            if (typeOf.apply(material) != type || material.lightEmission() != 0 || material.tintIndex() != first.tintIndex()
                || AnimatedSprites.cannotKeepRunning(material.sprite())) return null;
        }
        return type;
    }

    private static Mesh build(BakedQuad[] quads) {
        return new Mesh(quads.length, out -> {
            for (var quad : quads) {
                var normal = normal(quad);
                for (int i = 0; i < Mesh.QUAD_VERTICES; i++) {
                    var corner = quad.position(i);
                    long uv = quad.packedUV(i);
                    Mesh.vertex(out, corner.x(), corner.y(), corner.z(), UVPair.unpackU(uv), UVPair.unpackV(uv), normal, 0);
                }
            }
        });
    }

    private static Vector3fc normal(BakedQuad quad) {
        if (REAL_NORMALS) {
            var normal = new Vector3f(quad.position2()).sub(quad.position0()).cross(new Vector3f(quad.position3()).sub(quad.position1()));
            if (normal.lengthSquared() > 1.0E-12F) return normal.normalize();
        }
        return quad.direction().getUnitVec3f();
    }

    static void endFrame() {
        now++;
        nowNanos = System.nanoTime();
        if (nowNanos - swept < SWEEP_NANOS) return;
        swept = nowNanos;
        sweep(UNUSED_NANOS);
    }

    static void clear() {
        sweep(-1);
    }

    private static void sweep(long longestUnused) {
        items.values().removeIf(variants -> {
            variants.removeIf(item -> {
                if (nowNanos - item.lastSeen <= longestUnused) return false;
                if (item.mesh != null) item.mesh.close();
                count--;
                return true;
            });
            return variants.isEmpty();
        });
    }
}
