package behaviour;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.SupportType;

final class Facts {
    private static final String LANGUAGE = "de_de";
    private static final String OWN = "freeframes";

    private Facts() {}

    static void support() {
        var shapes = new StringBuilder();
        for (var block : BuiltInRegistries.BLOCK) {
            for (var state : block.getStateDefinition().getPossibleStates()) {
                for (var side : Direction.values()) {
                    for (var type : SupportType.values()) shapes.append(state.isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, side, type) ? '1' : '0');
                }
            }
        }
        print("support", shapes);
    }

    static void chooseLanguage(Minecraft mc) {
        Styling.forget();
        try {
            var screen = new LanguageSelectScreen(null, mc.options, mc.getLanguageManager());
            mc.gui.setScreen(screen);
            var list = (ObjectSelectionList<?>) Switches.read(screen, LanguageSelectScreen.class, "languageSelectionList");
            choose(list);
            var done = LanguageSelectScreen.class.getDeclaredMethod("onDone");
            done.setAccessible(true);
            done.invoke(screen);
            if (mc.getLanguageManager().getSelected().equals(LANGUAGE)) return;
            mc.options.languageCode = LANGUAGE;
            mc.getLanguageManager().setSelected(LANGUAGE);
            mc.reloadResourcePacks();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void choose(ObjectSelectionList list) {
        for (var entry : list.children()) {
            if (LANGUAGE.equals(Switches.read(entry, entry.getClass(), "code"))) list.setSelected((ObjectSelectionList.Entry) entry);
        }
    }

    static void language(Minecraft mc) {
        var language = Language.getInstance();
        var words = new TreeMap<String, String>(Switches.<Map<String, String>>read(language, language.getClass(), "storage"));
        words.keySet().removeIf(key -> key.contains(OWN));
        print("language-" + mc.getLanguageManager().getSelected(), words);
    }

    static void print(String name, Object value) {
        String text = value.toString();
        try {
            Files.writeString(Path.of(name + ".txt"), text.replace(", ", "\n"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        System.out.println("PROBE fact " + name + " " + Integer.toHexString(text.hashCode()) + "-" + text.length());
    }
}
