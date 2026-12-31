package dev.freeframes.check;

import dev.freeframes.Feature;
import dev.freeframes.FreeFrames;
import dev.freeframes.OptionsScreen;
import dev.freeframes.ReloadListeners;
import dev.freeframes.Settings;
import dev.freeframes.optimize.GuiOverlayAccess;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.gui.screens.Overlay;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ReloadableResourceManager;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

public final class PackCheck {
    private enum Stage { START, SETTINGS, ACTIVATE, SWITCH, SWITCHED, AGAIN, REMOVE, REPLACE, FAIL, RECOVER, LAST, QUEUE, FOREGROUND,
                         CHANGE, EMPTY_LANGUAGE, EMPTY_SYNC, SYNC_LANGUAGE, NATIVE_FADE, LISTENER, HEARD, DONE }
    private static Stage stage = Stage.START;
    private static long start;
    private static int frames;
    private static int count;
    private static int timer;
    private static CompletableFuture<Void> pending;
    private static CompletableFuture<Void> queued;
    private static Object original;
    private static boolean nested;
    private static boolean capture;
    public static boolean failOnce;
    public static int completed;
    public static int fullscreen;
    public static int titleFrames;
    public static final AtomicInteger mainReads = new AtomicInteger();
    public static final AtomicInteger workerReads = new AtomicInteger();
    private static String emptyTranslation;
    private static boolean showedError;
    private static String heard;

    private static void check(boolean ok, String msg) {
        if (!ok) throw new AssertionError(stage + " " + msg);
    }

    private static Overlay actual(Minecraft client) {
        return ((GuiOverlayAccess)client.gui).freeframes$actualOverlay();
    }

    public static void afterFrame(Minecraft client) throws Exception {
        if (nested || stage == Stage.DONE || !client.isGameLoadFinished()) return;
        nested = true;
        try {
            if (stage == Stage.START) {
                if (!(client.gui.screen() instanceof TitleScreen) || actual(client) != null) return;
                var path = Path.of(PackCheck.class.getProtectionDomain().getCodeSource().getLocation().toURI());
                var mod = Path.of(FreeFrames.class.getProtectionDomain().getCodeSource().getLocation().toURI());
                String sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(mod)));
                check(!path.equals(mod) && sha.equals(System.getProperty("freeframes.test.hash")), "wrong release artifact");
                boolean expected = !Feature.ZIP.yields() && !System.getProperty("freeframes.test.disabled").contains("zipDirectory");
                check(Feature.ZIP.active() == expected, "ZIP configuration");
                var settings = new OptionsScreen(client.gui.screen());
                client.gui.setScreen(settings);
                check(settings.getTitle().getString().equals("Free Frames 設定"), "missing zh_tw title");
                stage = Stage.SETTINGS;
                return;
            }
            if (stage == Stage.SETTINGS) {
                if (++timer == 6) screenshot(client, "settings");
                if (timer == 10) press(client, text("loading"));
                if (timer == 14) screenshot(client, "transitions");
                if (timer == 20) press(client, text("resources"));
                if (timer == 25) screenshot(client, "resources");
                if (timer < 31) return;
                press(client, text(Feature.TRANSLATIONS.key));
                check(Feature.TRANSLATIONS.active(), "unsaved edit leaked");
                press(client, net.minecraft.network.chat.CommonComponents.GUI_CANCEL.getString());
                check(Feature.TRANSLATIONS.active(), "cancel committed edit");
                client.gui.setScreen(new OptionsScreen(client.gui.screen()));
                press(client, text("resources"));
                press(client, text(Feature.TRANSLATIONS.key));
                press(client, net.minecraft.network.chat.CommonComponents.GUI_DONE.getString());
                check(!Feature.TRANSLATIONS.active(), "translation toggle did not change");
                check(client.gui.screen() instanceof TitleScreen, "lost parent screen");
                check(Files.readString(Path.of("config/freeframes.json")).contains("\"prepareLanguage\": false"), "setting not saved");
                switchEverything(client);
                var repo = client.getResourcePackRepository();
                repo.reload();
                for (int i = 0; i < 3; i++) check(repo.addPack("file/fixture" + i + ".zip"), "pack " + i + " missing");
                begin(client, Stage.ACTIVATE);
                return;
            }

            long elapsed = (System.nanoTime() - start) / 1_000_000;
            check(elapsed < 60000, "reload timeout " + actual(client));
            frames++;
            if (stage == Stage.FAIL && actual(client) != original) {
                check(actual(client) instanceof LoadingOverlay, "failure handler lost the recovery overlay");
                check(!failOnce, "test failure not injected");
                stage = Stage.RECOVER;
                System.out.println("FREEFRAMES_RECOVERY_STARTED");
            }
            if (actual(client) != null) {
                if (!capture && stage == Stage.ACTIVATE && frames >= 3) {
                    screenshot(client, "background");
                    capture = true;
                }
                return;
            }
            if (stage == Stage.QUEUE && !queued.isDone()) return;
            if (stage != Stage.SWITCH && stage != Stage.SWITCHED) {
                boolean recovery = stage == Stage.RECOVER;
                check(completed - count == (recovery || stage == Stage.QUEUE ? 2 : 1), "unexpected completion count " + (completed - count));
                check(recovery || pending.isDone() && !pending.isCompletedExceptionally(), "completion future missing");
                System.out.println("FREEFRAMES_RELOAD " + stage + " ms=" + elapsed + " frames=" + frames + " fullscreen=" + fullscreen);
                if (Feature.BACKGROUND.active() && (stage == Stage.ACTIVATE || stage == Stage.AGAIN)) {
                    check(fullscreen == 0, "hidden overlay still drew its fullscreen pass");
                    check(titleFrames > 0, "menu never rendered during reload");
                }
            }
            switch (stage) {
                case ACTIVATE -> {
                    validate(client);
                    check(workerReads.get() == 1 && mainReads.get() == 0, "language parsing duplicated or not moved");
                    check(client.getLanguageManager().getLanguages().containsKey("lw_zz"), "missing language not registered");
                    check(FabricLoader.getInstance().getAllMods().stream().anyMatch(PackCheck::added) || !ReloadListeners.foreign(), "no quick language change");
                    language(client, "en_us");
                    stage = Stage.SWITCH;
                }
                case SWITCH -> {
                    translated(client, "en_us", "from ZIP");
                    language(client, "zh_tw");
                    stage = Stage.SWITCHED;
                }
                case SWITCHED -> {
                    translated(client, "zh_tw", "繁中資源包");
                    begin(client, Stage.AGAIN);
                }
                case AGAIN -> {
                    validate(client);
                    check(client.getResourcePackRepository().removePack("file/fixture2.zip"), "cannot remove top pack");
                    begin(client, Stage.REMOVE);
                }
                case REMOVE -> {
                    check(read(client.getResourceManager(), "lwcheck", "probe/order.txt").equals("layer-1"), "stale override");
                    replace(Path.of("resourcepacks/fixture2.zip"));
                    check(client.getResourcePackRepository().addPack("file/fixture2.zip"), "replaced pack missing");
                    begin(client, Stage.REPLACE);
                }
                case REPLACE -> {
                    check(read(client.getResourceManager(), "lwcheck", "probe/order.txt").equals("replaced"), "content of the old archive");
                    check(client.getResourceManager().listResources("added", key -> true).size() == 1, "listing of the old archive");
                    check(client.getResourcePackRepository().removePack("file/fixture2.zip"), "cannot remove the replaced pack");
                    failOnce = true;
                    begin(client, Stage.FAIL);
                }
                case RECOVER -> {
                    check(!client.getResourceManager().getNamespaces().contains("lwcheck"), "recovery did not unload the broken pack");
                    check(client.getResourcePackRepository().addPack("file/fixture0.zip"), "cannot enable a pack after recovery");
                    begin(client, Stage.LAST);
                }
                case LAST -> {
                    check(read(client.getResourceManager(), "lwcheck", "probe/order.txt").equals("layer-0"), "failed after recovery");
                    begin(client, Stage.QUEUE);
                    queued = client.reloadResourcePacks();
                    check(queued != pending && queued == client.reloadResourcePacks() && actual(client) == original,
                        "overlapping requests did not share a queued reload");
                }
                case QUEUE -> {
                    check(!queued.isCompletedExceptionally() && (!Feature.BACKGROUND.active() || fullscreen == 0), "queued reload failed");
                    set(Feature.BACKGROUND, false);
                    begin(client, Stage.FOREGROUND);
                }
                case FOREGROUND -> {
                    if (!FabricLoader.getInstance().isModLoaded("rrls")) check(fullscreen > 0, "fullscreen fallback inactive");
                    set(Feature.BACKGROUND, true);
                    begin(client, Stage.CHANGE);
                    client.getLanguageManager().setSelected("en_us");
                }
                case CHANGE -> {
                    check(Component.translatable("lwcheck.test").getString().equals("from ZIP"), "stale language after in-flight change");
                    check(workerReads.get() == 1 && mainReads.get() == 1, "stale preparation not discarded");
                    check(client.getLanguageManager().getLanguages().containsKey("lw_zz"), "missing language removed during recovery");
                    client.getLanguageManager().setSelected("lw_zz");
                    begin(client, Stage.EMPTY_LANGUAGE);
                }
                case EMPTY_LANGUAGE -> {
                    emptyTranslation = Component.translatable("lwcheck.test").getString();
                    showedError = client.gui.screen() instanceof net.minecraft.client.gui.screens.ErrorScreen;
                    check(showedError || "from ZIP".equals(emptyTranslation), "missing default language fallback");
                    if (showedError) client.gui.setScreen(new TitleScreen());
                    set(Feature.TRANSLATIONS, false);
                    begin(client, Stage.EMPTY_SYNC);
                }
                case EMPTY_SYNC -> {
                    check(workerReads.get() == 0 && mainReads.get() == 1, "missing translation control was not synchronous");
                    check(emptyTranslation.equals(Component.translatable("lwcheck.test").getString()) &&
                        showedError == (client.gui.screen() instanceof net.minecraft.client.gui.screens.ErrorScreen),
                        "mismatched missing-language result");
                    if (showedError) client.gui.setScreen(new TitleScreen());
                    client.getLanguageManager().setSelected("zh_tw");
                    begin(client, Stage.SYNC_LANGUAGE);
                }
                case SYNC_LANGUAGE -> {
                    check(workerReads.get() == 0 && mainReads.get() == 1, "synchronous fallback failed");
                    check(Component.translatable("lwcheck.test").getString().equals("繁中資源包"), "language not restored");
                    System.out.println("FREEFRAMES_TRANSLATION_RECOVERY_OK");
                    set(Feature.BACKGROUND, false);
                    set(Feature.SMOOTH, false);
                    begin(client, Stage.NATIVE_FADE);
                }
                case NATIVE_FADE -> {
                    if (!FabricLoader.getInstance().isModLoaded("rrls")) check(fullscreen > 0 && elapsed >= 2000, "vanilla fade ignored");
                    set(Feature.SMOOTH, true);
                    ((ReloadableResourceManager)client.getResourceManager()).registerReloadListener(
                        (ResourceManagerReloadListener)resources -> heard = client.getLanguageManager().getSelected());
                    begin(client, Stage.LISTENER);
                }
                case LISTENER -> {
                    expect(Stage.HEARD);
                    choose(client, "en_us");
                    check(actual(client) != null, "other reload listeners were left out of the language change");
                }
                case HEARD -> {
                    check("en_us".equals(heard) && Component.translatable("lwcheck.test").getString().equals("from ZIP"), "listener saw " + heard);
                    stage = Stage.DONE;
                    System.out.println("FREEFRAMES_PACKS_OK");
                    client.stop();
                }
                default -> throw new AssertionError(stage);
            }
        } finally {
            nested = false;
        }
    }

    private static boolean added(ModContainer mod) {
        String id = mod.getMetadata().getId();
        return mod.getContainingMod().isEmpty() && !Set.of("minecraft", "java", "fabricloader", "mixinextras", "fabric-api", "freeframes", "freeframes_packcheck").contains(id);
    }

    private static void replace(Path pack) throws IOException {
        byte[] meta;
        try (var old = new ZipFile(pack.toFile())) {
            meta = old.getInputStream(old.getEntry("pack.mcmeta")).readAllBytes();
        }
        try (var out = new ZipOutputStream(Files.newOutputStream(pack))) {
            for (var file : Map.of("pack.mcmeta", meta, "assets/lwcheck/probe/order.txt", "replaced".getBytes(), "assets/lwcheck/added/new.txt", new byte[1]).entrySet()) {
                out.putNextEntry(new ZipEntry(file.getKey()));
                out.write(file.getValue());
            }
        }
    }

    private static void set(Feature option, boolean on) throws IOException {
        var choices = Settings.copy();
        if (on) choices.add(option);
        else choices.remove(option);
        Settings.save(choices);
    }

    private static void expect(Stage next) {
        stage = next;
        frames = fullscreen = titleFrames = 0;
        count = completed;
        workerReads.set(0);
        mainReads.set(0);
        start = System.nanoTime();
    }

    private static void begin(Minecraft client, Stage next) {
        expect(next);
        pending = client.reloadResourcePacks();
        original = actual(client);
        check(original instanceof LoadingOverlay, "missing overlay");
    }

    private static void switchEverything(Minecraft client) throws Exception {
        String done = net.minecraft.network.chat.CommonComponents.GUI_DONE.getString();
        client.gui.setScreen(new OptionsScreen(client.gui.screen()));
        var missing = java.util.EnumSet.allOf(Feature.class);
        for (var page : new String[] {"畫面切換", "資源載入", "遊戲效能"}) {
            press(client, page);
            for (var child : client.gui.screen().children()) {
                if (child instanceof AbstractButton button) missing.removeIf(feature -> button.getMessage().getString()
                    .startsWith(net.minecraft.network.chat.Component.translatable("freeframes." + feature.key).getString()));
            }
        }
        check(missing.isEmpty(), "no switch for " + missing);
        for (var name : new String[] {"自訂", "最高效能", "低 CPU 用量", "保留原版畫面"}) press(client, name);
        press(client, done);
        for (var feature : Feature.values()) {
            check(feature.restart || !feature.active(), feature + " still on");
            check(Files.readString(Path.of("config/freeframes.json")).contains("\"" + feature.key + "\": false"), feature + " not saved");
        }
        client.gui.setScreen(new OptionsScreen(client.gui.screen()));
        press(client, "全部關閉");
        press(client, done);
        check(Feature.TRANSLATIONS.active(), "not switched on again");
    }

    private static String text(String key) {
        return net.minecraft.network.chat.Component.translatable("freeframes." + key).getString();
    }

    private static void press(Minecraft client, String prefix) {
        for (var child : client.gui.screen().children()) {
            if (child instanceof AbstractButton button && button.active && button.getMessage().getString().startsWith(prefix)) {
                button.onPress(new InputWithModifiers() {
                    public int input() { return 257; }
                    public int modifiers() { return 0; }
                });
                return;
            }
        }
        throw new AssertionError("No button: " + prefix);
    }

    private static void validate(Minecraft client) {
        ResourceManager resources = client.getResourceManager();
        check(resources.getNamespaces().contains("lwoverlay"), "missing overlay namespace");
        check(read(resources, "lwcheck", "probe/overlay.txt").equals("winner"), "overlay priority lost");
        check(read(resources, "lwoverlay", "probe/exclusive.txt").equals("overlay-only"), "wrong overlay node");
        check(read(resources, "lwcheck", "probe/order.txt").equals("layer-2"), "pack priority lost");
        var pack = resources.listPacks().filter(p -> p.packId().equals("file/fixture0.zip")).findFirst().orElseThrow();
        check(pack.getNamespaces(PackType.SERVER_DATA).contains("lwdata"), "missing server data namespace");
        AtomicInteger found = new AtomicInteger();
        pack.listResources(PackType.CLIENT_RESOURCES, "lwcheck", "probe/bucket17", (key, stream) -> found.incrementAndGet());
        check(found.get() == 240, "incorrect prefix boundaries " + found.get());
        IntStream.range(0, 12000).parallel().forEach(i -> {
            if (!read(resources, "lwcheck", "probe/bucket" + (i % 50) + "/file" + i + ".txt").equals("payload-" + i))
                throw new AssertionError("wrong resource " + i);
        });
        System.out.println("FREEFRAMES_READ_OK 12000 entries, layered ZIP and namespace isolation");
    }

    private static String read(ResourceManager manager, String ns, String path) {
        try (var in = manager.getResourceOrThrow(Identifier.fromNamespaceAndPath(ns, path)).open()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void choose(Minecraft client, String code) throws Exception {
        var select = new LanguageSelectScreen(client.gui.screen(), client.options, client.getLanguageManager());
        client.gui.setScreen(select);
        var field = LanguageSelectScreen.class.getDeclaredField("languageSelectionList");
        field.setAccessible(true);
        var list = (AbstractSelectionList)field.get(select);
        for (var e : list.children()) {
            var key = e.getClass().getDeclaredField("code");
            key.setAccessible(true);
            if (code.equals(key.get(e))) {
                var method = java.util.Arrays.stream(AbstractSelectionList.class.getMethods())
                    .filter(m -> m.getName().equals("setSelected") && m.getParameterCount() == 1 && m.getParameterTypes()[0].isInstance(e))
                    .findFirst().orElseThrow();
                method.invoke(list, e);
                break;
            }
        }
        var done = LanguageSelectScreen.class.getDeclaredMethod("onDone");
        done.setAccessible(true);
        done.invoke(select);
    }

    private static void language(Minecraft client, String code) throws Exception {
        choose(client, code);
        check(actual(client) == null == (Feature.FAST_LANGUAGE.active() && !ReloadListeners.foreign()), "wrong kind of language change");
    }

    private static void translated(Minecraft client, String code, String expected) {
        check(code.equals(client.getLanguageManager().getSelected()) &&
                Component.translatable("lwcheck.test").getString().equals(expected), "translation missing " + code);
        System.out.println("FREEFRAMES_LANGUAGE_OK " + code);
    }

    private static void screenshot(Minecraft client, String name) {
        Screenshot.takeScreenshot(client.gameRenderer.mainRenderTarget(), image -> {
            try (image) {
                image.writeToFile(Path.of(name + ".png"));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }
}
