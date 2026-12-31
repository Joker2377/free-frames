package dev.freeframes;

import com.mojang.blaze3d.font.GlyphProvider;
import com.mojang.blaze3d.font.GlyphProvider.Conditional;
import dev.freeframes.optimize.FontSelectionAccess;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.font.FontOption;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.client.gui.font.GlyphStitcher;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;

public final class PreparedFonts {
    private static final ThreadLocal<PreparedFonts> APPLYING = new ThreadLocal<>();
    private static final Set<String> SAFE = Set.of(
        "net.minecraft.client.gui.font.providers.BitmapProvider",
        "net.minecraft.client.gui.font.providers.UnihexProvider",
        "net.minecraft.client.gui.font.AllMissingGlyphProvider",
        "com.mojang.blaze3d.font.SpaceProvider"
    );

    public record Selection(List<GlyphProvider> active, Int2ObjectMap<IntList> widths) {}
    private record Ready(List<Conditional> inputs, Selection selection) {
        boolean matches(List<Conditional> providers) {
            if (inputs.size() != providers.size()) return false;
            for (int i = 0; i < inputs.size(); i++) {
                if (inputs.get(i) != providers.get(i)) return false;
            }
            return true;
        }
    }

    private final List<Ready> values = new ArrayList<>();
    private final Set<FontOption> options;
    private final TextureManager textures;

    public PreparedFonts(Set<FontOption> options, TextureManager textures) {
        this.options = Set.copyOf(options);
        this.textures = textures;
    }

    public void prepare(Map<Identifier, List<Conditional>> sets) {
        for (var entry : sets.entrySet()) {
            var providers = entry.getValue();
            if (providers.isEmpty() || providers.stream().anyMatch(p -> !SAFE.contains(p.provider().getClass().getName()))) continue;
            var ordered = List.copyOf(providers.reversed());
            try (var stitcher = new GlyphStitcher(textures, entry.getKey())) {
                var scratch = (FontSelectionAccess) new FontSet(stitcher);
                var active = scratch.freeframes$select(ordered, options);
                values.add(new Ready(ordered, new Selection(active, scratch.freeframes$widths())));
            } catch (RuntimeException error) {
                Log.LOG.warn("Retrying font selection on the client thread", error);
            }
        }
    }

    public void apply(Runnable action) {
        var previous = APPLYING.get();
        APPLYING.set(this);
        try {
            action.run();
        } finally {
            if (previous == null) APPLYING.remove();
            else APPLYING.set(previous);
            values.clear();
        }
    }

    public static Selection take(List<Conditional> providers, Set<FontOption> options) {
        PreparedFonts ready = APPLYING.get();
        if (ready == null || !ready.options.equals(options)) return null;
        for (int i = 0; i < ready.values.size(); i++) {
            if (ready.values.get(i).matches(providers)) return ready.values.remove(i).selection;
        }
        return null;
    }
}
