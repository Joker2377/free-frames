package dev.freeframes.verify;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.freeframes.SidebarText;
import java.util.Arrays;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.font.CodepointMap;
import net.minecraft.client.gui.font.FontManager;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;

public final class ScoreTrial {
    private static final Operation<FormattedCharSequence> VANILLA = args -> ((Component)args[0]).getVisualOrderText();
    private static volatile FormattedCharSequence sink;

    private static long sample(boolean cached, int frames, int changes) {
        SidebarText cache = new SidebarText();
        long start = System.nanoTime();
        for (int f = 0; f < frames; f++) {
            if (cached) cache.begin();
            for (int line = 0; line < 15; line++) {
                var text = Component.empty()
                    .append(Component.literal("隊伍 " + line + " ").withStyle(ChatFormatting.GREEN))
                    .append(Component.literal("Player" + line))
                    .append(Component.literal(" تصنيف").withStyle(ChatFormatting.GOLD));
                var score = Component.literal(Integer.toString(500 + line + (line < changes ? f : 0))).withStyle(ChatFormatting.RED);
                sink = cached ? cache.resolve(text, VANILLA) : text.getVisualOrderText();
                sink = cached ? cache.resolve(score, VANILLA) : score.getVisualOrderText();
            }
        }
        return (System.nanoTime() - start) / frames;
    }

    private static void forgetGlyphs() {
        try {
            var manager = Minecraft.class.getDeclaredField("fontManager");
            var sets = FontManager.class.getDeclaredField("fontSets");
            manager.setAccessible(true);
            sets.setAccessible(true);
            var fonts = (Map<?, ?>)sets.get(manager.get(Minecraft.getInstance()));
            var glyphs = FontSet.class.getDeclaredField("glyphCache");
            glyphs.setAccessible(true);
            ((CodepointMap<?>)glyphs.get(fonts.get(Minecraft.DEFAULT_FONT))).clear();
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void widths() {
        var cache = new SidebarText();
        var font = Minecraft.getInstance().font;
        int[] calls = {0};
        Operation<Integer> measure = args -> {
            calls[0]++;
            return font.width((FormattedText) args[1]);
        };
        var prefix = Component.literal("繁體 Player تصنيف").withStyle(ChatFormatting.BOLD);
        for (int frame = 0; frame < 4; frame++) {
            if (frame == 2) prefix.append(" 100");
            if (frame == 3) forgetGlyphs();
            var name = Component.empty().append(prefix);
            cache.begin();
            if (cache.width(font, name, measure) != font.width(name)) throw new AssertionError("stale width");
        }
        if (calls[0] != 3) throw new AssertionError("width cache missed, stale prefix or stale font");
        for (int i = 0; i < 2; i++) {
            cache.begin();
            cache.width(font, Component.translatable("menu.singleplayer"), measure);
            cache.width(font, Component.literal("x".repeat(550)), measure);
            cache.width(font, Component.literal("dynamic").withStyle(ChatFormatting.OBFUSCATED), measure);
        }
        if (calls[0] != 9) throw new AssertionError("cached unsupported text");
    }

    public static void run() {
        widths();
        var test = new SidebarText();
        var prefix = Component.literal("old");
        test.begin();
        var old = test.resolve(Component.empty().append(prefix), VANILLA);
        test.begin();
        if (old != test.resolve(Component.empty().append(prefix), VANILLA)) throw new AssertionError("not reused");
        prefix.append("new");
        test.begin();
        var changed = test.resolve(Component.empty().append(prefix), VANILLA);
        if (old == changed) throw new AssertionError("mutable prefix not invalidated");
        test.begin();
        var dynamic = test.resolve(Component.translatable("menu.singleplayer"), VANILLA);
        test.begin();
        if (dynamic == test.resolve(Component.translatable("menu.singleplayer"), VANILLA))
            throw new AssertionError("translation cached across frames");
        for (int i = 0; i < 4; i++) {
            sample(true, 500, 2);
            sample(false, 500, 2);
        }
        for (int changing : new int[]{0, 2, 15}) {
            long[] off = new long[7], on = new long[7];
            for (int i = 0; i < 7; i++) {
                if (i % 2 == 0) {
                    off[i] = sample(false, 1000, changing);
                    on[i] = sample(true, 1000, changing);
                } else {
                    on[i] = sample(true, 1000, changing);
                    off[i] = sample(false, 1000, changing);
                }
            }
            Arrays.sort(off);
            Arrays.sort(on);
            System.out.println("FREEFRAMES_TEXT changed=" + changing + " off_ns=" + off[3] + " on_ns=" + on[3]);
        }
        System.out.println("FREEFRAMES_TEXT_OK");
    }
}
