package behaviour;

import com.mojang.blaze3d.font.GlyphProvider;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.font.FontManager;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.language.LanguageManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.PreparableReloadListener;

public final class Styling {
    private static final List<String> FOLDERS = List.of("font", "lang", "atlases", "textures/block", "textures/item", "textures/gui", "textures/font", "styled", "texts");
    private static final List<String> TEXTS = List.of("Line 0123★✪\ue300\uf801\uf802\uf821", "Abcé石b", "\ue200\ue20f\ue210\ue2ff", "שלום abc", "§lbold §rplain");
    private static volatile List<String> reloaded = List.of();

    private Styling() {}

    public static void reloading(List<PreparableReloadListener> listeners) {
        if (listeners.stream().noneMatch(LanguageManager.class::isInstance)) return;
        reloaded = listeners.stream().map(listener -> listener.getClass().getName().replaceAll("[/$]?\\$Lambda.*", ""))
            .filter(name -> !name.startsWith("net.minecraft.") && !name.startsWith("net.fabricmc.")).sorted().toList();
    }

    static void forget() {
        reloaded = List.of();
    }

    static void listeners() {
        Facts.print("listeners", reloaded);
    }

    static void resources(Minecraft mc, String when) {
        var rows = new ArrayList<String>();
        rows.add(mc.getResourcePackRepository().getSelectedIds().stream().filter(Styling::foreign).toList().toString());
        rows.add(new TreeSet<>(mc.getResourcePackRepository().getAvailableIds()).stream().filter(Styling::foreign).toList().toString());
        for (var folder : FOLDERS) {
            for (var entry : new TreeMap<>(mc.getResourceManager().listResourceStacks(folder, id -> foreign(id.getNamespace()))).entrySet()) {
                var row = new StringBuilder(folder + " " + entry.getKey());
                for (var resource : entry.getValue()) {
                    try (var in = resource.open()) {
                        row.append(' ').append(resource.sourcePackId()).append(' ').append(Arrays.hashCode(in.readAllBytes()));
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                }
                rows.add(row.toString());
            }
        }
        Facts.print("resources-" + when, rows);
    }

    static void atlases(Minecraft mc, String when) {
        var rows = new ArrayList<String>();
        for (var texture : new TreeMap<>(Switches.<Map<Identifier, ?>>read(mc.getTextureManager(), TextureManager.class, "byPath")).entrySet()) {
            if (!(texture.getValue() instanceof TextureAtlas atlas)) continue;
            for (var sprite : new TreeMap<>(Switches.<Map<Identifier, net.minecraft.client.renderer.texture.TextureAtlasSprite>>read(atlas, TextureAtlas.class, "texturesByName")).entrySet()) {
                if (!foreign(sprite.getKey().getNamespace())) continue;
                var look = sprite.getValue();
                rows.add(texture.getKey() + " " + sprite.getKey() + " " + look.getX() + " " + look.getY() + " " + look.contents().width() + " " + look.contents().height());
            }
        }
        Facts.print("atlases-" + when, rows);
    }

    static void fonts(Minecraft mc) {
        var rows = new ArrayList<String>();
        var manager = Switches.<FontManager>read(mc, Minecraft.class, "fontManager");
        for (var font : new TreeMap<>(Switches.<Map<Identifier, FontSet>>read(manager, FontManager.class, "fontSets")).entrySet()) {
            var providers = Switches.<List<GlyphProvider>>read(font.getValue(), FontSet.class, "activeProviders");
            rows.add(font.getKey() + " " + providers.stream().map(provider -> provider.getClass().getName()).toList());
            for (var width : new TreeMap<>(Switches.<Map<Integer, ?>>read(font.getValue(), FontSet.class, "glyphsByWidth")).entrySet()) {
                rows.add(font.getKey() + " " + width.getKey() + " " + width.getValue().hashCode());
            }
            for (var text : TEXTS) {
                var styled = Component.literal(text).withStyle(style -> style.withFont(new FontDescription.Resource(font.getKey())));
                rows.add(font.getKey() + " " + text + " " + mc.font.width(styled) + " " + mc.font.width(styled.getVisualOrderText()));
            }
        }
        Facts.print("fonts", rows);
    }

    static void texts(Minecraft mc, String when) {
        var rows = new ArrayList<String>();
        for (var item : BuiltInRegistries.ITEM) {
            var name = Component.translatable(item.getDescriptionId());
            rows.add(item.getDescriptionId() + " " + name.getString() + " " + mc.font.width(name) + " " + mc.font.width(name.getVisualOrderText()));
        }
        rows.add(Component.translatable("styled.name", "x").getString() + " " + Language.getInstance().getOrDefault("menu.options"));
        Facts.print("texts-" + when, rows);
    }

    static void menus(Minecraft mc, String when) {
        var screens = new LinkedHashMap<String, Screen>();
        screens.put("pause", new PauseScreen(true));
        screens.put("options", new OptionsScreen(null, mc.options, true));
        screens.put("language", new LanguageSelectScreen(null, mc.options, mc.getLanguageManager()));
        screens.put("packs", new PackSelectionScreen(mc.getResourcePackRepository(), repository -> {}, mc.getResourcePackDirectory(), Component.translatable("resourcePack.title")));
        screens.put("title", new TitleScreen());
        var rows = new ArrayList<String>();
        screens.forEach((name, screen) -> {
            mc.gui.setScreen(screen);
            var shown = mc.gui.screen();
            rows.add(name + " " + (shown == null ? "none" : shown.getClass().getName() + " " + shown.getTitle().getString()));
            if (shown == null) return;
            for (var child : shown.children()) {
                rows.add(name + " " + child.getClass().getName().replaceAll("[/$]?\\$Lambda.*", "") + (child instanceof AbstractWidget widget
                    ? " " + widget.getMessage().getString() + " " + widget.getX() + " " + widget.getY() + " " + widget.getWidth() + " " + widget.getHeight() : ""));
            }
        });
        mc.gui.setScreen(null);
        Facts.print("menus-" + when, rows);
    }

    private static boolean foreign(String name) {
        return !name.startsWith("freeframes");
    }
}
