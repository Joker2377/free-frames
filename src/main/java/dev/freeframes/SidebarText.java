package dev.freeframes;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.Arrays;
import net.minecraft.client.gui.Font;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.util.FormattedCharSequence;

public final class SidebarText {
    private static final int CAPACITY = 31;
    private static final int MAX_CHARS = 512;
    private static final int MAX_DEPTH = 5;
    private static final int PART_COST = 12;
    private static int fontRevision;

    private record Line(MutableComponent snapshot, FormattedCharSequence visual) {}
    private record Width(MutableComponent snapshot, Font font, int pixels) {}

    private final Line[] lines = new Line[CAPACITY];
    private final Width[] widths = new Width[CAPACITY];
    private Language language;
    private int revision;
    private int index;
    private int widthIndex;
    private int remaining;

    public static void invalidateFonts() {
        fontRevision++;
    }

    public void begin() {
        index = 0;
        widthIndex = 0;
        var current = Language.getInstance();
        if (language != current || revision != fontRevision) {
            language = current;
            revision = fontRevision;
            Arrays.fill(lines, null);
            Arrays.fill(widths, null);
        }
    }

    public int width(Font font, FormattedText text, Operation<Integer> original) {
        if (widthIndex >= widths.length || !(text instanceof Component component)) return original.call(font, text);
        int slot = widthIndex++;
        Width cached = widths[slot];
        if (cached != null && cached.font == font && cached.snapshot.equals(component)) return cached.pixels;
        int pixels = original.call(font, text);
        var key = snapshot(component);
        widths[slot] = key == null ? null : new Width(key, font, pixels);
        return pixels;
    }

    public FormattedCharSequence resolve(Component component, Operation<FormattedCharSequence> original) {
        if (index >= lines.length) return original.call(component);
        int slot = index++;
        Line line = lines[slot];
        if (line != null && line.snapshot.equals(component)) return line.visual;
        var result = original.call(component);
        var key = snapshot(component);
        lines[slot] = key == null ? null : new Line(key, result);
        return result;
    }

    private MutableComponent snapshot(Component component) {
        remaining = MAX_CHARS;
        return snapshot(component, 0);
    }

    private MutableComponent snapshot(Component value, int depth) {
        if (depth > MAX_DEPTH || !(value instanceof MutableComponent) ||
                !(value.getContents() instanceof PlainTextContents plain)) return null;
        var style = value.getStyle();
        remaining -= plain.text().length() + PART_COST;
        if (remaining < 0 || style.isObfuscated() || style.getInsertion() != null ||
                style.getClickEvent() != null || style.getHoverEvent() != null) return null;
        var copy = MutableComponent.create(plain).setStyle(style);
        for (Component child : value.getSiblings()) {
            var nested = snapshot(child, depth + 1);
            if (nested == null) return null;
            copy.append(nested);
        }
        return copy;
    }

    public interface Target {
        SidebarText freeframes$sidebar(SidebarText cache);
    }
}
