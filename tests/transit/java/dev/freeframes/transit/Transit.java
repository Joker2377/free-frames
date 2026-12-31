package dev.freeframes.transit;

import com.sun.net.httpserver.HttpServer;
import dev.freeframes.Feature;
import dev.freeframes.OptionsScreen;
import dev.freeframes.loading.LoadingPages;
import dev.freeframes.loading.TerrainPreview;
import dev.freeframes.optimize.GuiOverlayAccess;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.LevelLoadTracker;
import net.minecraft.client.gui.screens.multiplayer.ServerReconfigScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.locale.Language;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import net.minecraft.network.protocol.common.ClientboundResourcePackPushPacket;
import net.minecraft.network.protocol.common.ClientboundTransferPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.EventLoopGroupHolder;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;
import net.minecraft.world.level.Level;

public final class Transit {
    private enum Stage {
        START, CREATE, WORLD, NETHER, BACK, RELOAD, LISTEN, WAIT_LOGIN, WAIT_PACK, WAIT_NETHER,
        WAIT_RETURN, WAIT_RESPAWN, WAIT_HELL, WAIT_REVIVED, CONFIGURE, WAIT_REJOIN, WAIT_TRANSFER, WAIT_CLOSE, REFUSED, SILENT, DROPPED, CONNECT, PING, PLAY, PACK, SWITCH, RETURN, DIE, RESPAWN, HELL,
        REJOIN, TRANSFER, SOAK, HOP, MENU, CHECK_LOADING, EXIT_WORLD, REOPENED, LEAVE, FINISH, HOST_BOARD, UPDATE_BOARD, BOARD, NEW_SCORE, DONE
    }
    private static final String mode = System.getProperty("freeframes.test.mode");
    private static final boolean single = !"transit".equals(mode);
    private static final boolean guest = Boolean.getBoolean("freeframes.test.guest");
    private static final Path link = Path.of(System.getProperty("freeframes.test.link", "link"));
    private static Stage stage = Stage.START;
    private static long since = System.nanoTime();
    private static boolean nested;
    private static CompletableFuture<Void> action = CompletableFuture.completedFuture(null);
    private static UUID owner;
    private static ClientLevel previous;
    private static HttpServer http;
    private static final UUID PACK_ID = UUID.randomUUID();
    private static MinecraftServer.ServerResourcePackInfo playPack;
    public static volatile MinecraftServer.ServerResourcePackInfo loginPack;
    private static boolean asked;
    private static volatile int port;
    private static boolean configuring;
    private static int stable;
    private static ServerStatusPinger pinger;
    private static ServerData data;
    private static volatile boolean pong;
    private static final long PREVIEW_MILLIS = 250;

    public static long closingDelay() {
        return "world".equals(mode) ? PREVIEW_MILLIS : 0;
    }

    public static int terrainFrames;
    public static int terrainDrawn;
    public static boolean terrainLate;
    public static int pageChanges;
    private static int respawnFrames;
    private static boolean diedInNether;
    public static int widths;
    private static boolean copiedOnce;
    private static int captured;
    private static final int SETTLED_FRAMES = 20;
    private static final Set<String> pages = new HashSet<>();
    private static String lastPage;
    private static int pageFrames;
    private static int beforeCheck, beforeDrawn;
    private static String worldId;
    private static int firstPrefix, secondPrefix, updatedScore;
    private record Glyph(int offset, Style style, int codepoint) {}

    private static List<Glyph> glyphs(FormattedCharSequence text) {
        var glyphs = new ArrayList<Glyph>();
        text.accept((at, style, point) -> glyphs.add(new Glyph(at, style, point)));
        return glyphs;
    }

    public static void line(Component input, FormattedCharSequence actual) {
        if (!guest || (stage != Stage.BOARD && stage != Stage.NEW_SCORE)) return;
        check(glyphs(actual).equals(glyphs(Language.getInstance().getVisualOrder(input))), "stale sidebar text");
        String text = input.getString();
        if (text.contains("First-")) firstPrefix++;
        if (text.contains("Next-")) secondPrefix++;
        if (text.equals("1234")) updatedScore++;
    }

    private static void scoreboard(MinecraftServer server) {
        var board = server.getScoreboard();
        var objective = board.addObjective("lw", ObjectiveCriteria.DUMMY, Component.literal("測試 ▪ שחקן"),
            ObjectiveCriteria.RenderType.INTEGER, false, null);
        var team = board.addPlayerTeam("lw");
        team.setPlayerPrefix(Component.literal("First-").withStyle(net.minecraft.ChatFormatting.GREEN));
        team.setPlayerSuffix(Component.literal(" تصنيف"));
        for (int i = 0; i < 15; i++) {
            String name = "Guest" + i;
            board.addPlayerToTeam(name, team);
            board.getOrCreatePlayerScore(ScoreHolder.forNameOnly(name), objective).set(30 - i);
        }
        board.setDisplayObjective(DisplaySlot.SIDEBAR, objective);
    }

    static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(stage + " " + message);
    }

    private static void next(Stage value) {
        System.out.println("FREEFRAMES_STAGE " + stage + " -> " + value + " ms=" + ((System.nanoTime() - since) / 1_000_000));
        since = System.nanoTime();
        stable = 0;
        stage = value;
    }

    static boolean clear(Minecraft mc) {
        return ((GuiOverlayAccess)mc.gui).freeframes$actualOverlay() == null;
    }

    private static boolean resized;
    private static ServerSocket mute;
    private static long pinged;
    private static volatile int hops = -1;

    private static ServerData muteServer() {
        return new ServerData("Free Frames silent server", "127.0.0.1:" + mute.getLocalPort(), ServerData.Type.OTHER);
    }

    static boolean ready(Minecraft mc, ResourceKey<Level> dimension) {
        boolean ready = mc.level != null && mc.level.dimension() == dimension && mc.player != null
            && mc.player.connection.hasClientLoaded() && mc.player.tickCount > 5 && mc.gui.screen() == null && clear(mc);
        stable = ready ? stable + 1 : 0;
        return stable >= 6;
    }

    private static void signal(String name) throws IOException {
        Files.createFile(link.resolve(name));
    }

    private static boolean seen(String name) {
        return Files.isRegularFile(link.resolve(name));
    }

    private static void run(Minecraft mc, Stage target, Task task) {
        var server = mc.getSingleplayerServer();
        action = new CompletableFuture<>();
        next(target);
        server.execute(() -> whenLoaded(server, () -> {
            try {
                task.execute(server);
                action.complete(null);
            } catch (Throwable t) {
                action.completeExceptionally(t);
            }
        }));
    }

    private static void whenLoaded(MinecraftServer server, Runnable task) {
        if (server.getPlayerList().getPlayers().stream().allMatch(player -> player.connection.hasClientLoaded())) task.run();
        else server.schedule(new TickTask(server.getTickCount() + 1, () -> whenLoaded(server, task)));
    }

    @FunctionalInterface
    private interface Task {
        void execute(MinecraftServer server) throws Exception;
    }

    private static ServerPlayer second(MinecraftServer server) {
        return server.getPlayerList().getPlayers().stream()
            .filter(p -> p.getGameProfile().name().equals("LoadGuest")).findFirst().orElseThrow();
    }

    private static void move(MinecraftServer server, ServerPlayer p, ResourceKey<Level> key) {
        var dest = server.getLevel(key);
        check(p.connection.hasClientLoaded(), "host did not receive player-loaded acknowledgement");
        check(p.teleportTo(dest, 0.5, key == Level.NETHER ? 130.0 : 118.0, 0.5, Set.of(), 0, 0, true), "teleport failed");
    }

    private static void hop(MinecraftServer server, int left) {
        hops = left;
        if (left == 0) return;
        var target = server.getLevel(left % 2 == 0 ? Level.NETHER : Level.OVERWORLD);
        server.getPlayerList().getPlayers().getFirst().teleportTo(target, 0.5, 130.0, 0.5, Set.of(), 0, 0, true);
        server.schedule(new TickTask(server.getTickCount() + 1 + left % 5, () -> hop(server, left - 1)));
    }

    private static void listen(MinecraftServer server) throws Exception {
        InetAddress local = InetAddress.getByName("127.0.0.1");
        int target;
        try (var probe = new ServerSocket(0, 1, local)) {
            target = probe.getLocalPort();
        }
        check(!server.isPublished() && local.isLoopbackAddress(), "listener must remain private");
        server.setUsesAuthentication(false);
        server.getConnection().startTcpServerListener(local, target);
        port = target;
        http = HttpServer.create(new InetSocketAddress(local, 0), 0);
        int httpPort = http.getAddress().getPort();
        long latency = Long.getLong("freeframes.test.latency", 0);
        if (latency > 0) {
            port = SlowLink.open(local, target, latency / 2);
            httpPort = SlowLink.open(local, httpPort, latency / 2);
        }
        loginPack = offer("fixture1.zip", httpPort);
        playPack = offer("fixture0.zip", httpPort);
        http.start();
        Files.writeString(link.resolve("port"), Integer.toString(port));
        signal("ready");
    }

    private static ClientboundTransferPacket transfer() throws ReflectiveOperationException {
        var constructor = ClientboundTransferPacket.class.getConstructors()[0];
        return (ClientboundTransferPacket) (constructor.getParameterCount() == 2 ? constructor.newInstance("127.0.0.1", port)
            : constructor.newInstance("127.0.0.1", port, Map.of()));
    }

    private static void press(Button button) {
        button.onPress(new InputWithModifiers() {
            @Override public int input() { return 0; }
            @Override public int modifiers() { return 0; }
        });
    }

    private static MinecraftServer.ServerResourcePackInfo offer(String name, int port) throws Exception {
        byte[] zip = Files.readAllBytes(Path.of("resourcepacks", name));
        http.createContext("/" + name, request -> {
            try (request) {
                request.sendResponseHeaders(200, zip.length);
                request.getResponseBody().write(zip);
            }
        });
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(zip));
        return new MinecraftServer.ServerResourcePackInfo(PACK_ID, "http://127.0.0.1:" + port + "/" + name, hash, false, null);
    }

    private static void join(Minecraft mc, ServerData server) {
        ConnectScreen.startConnecting(new TitleScreen(), mc, ServerAddress.parseString(server.ip), server, false, null);
    }

    private static void ping() throws IOException {
        pinged = System.nanoTime();
        pinger = new ServerStatusPinger();
        pinger.pingServer(data, () -> {}, () -> pong = true, EventLoopGroupHolder.remote(false));
    }

    public static void copied(int change) {
        copiedOnce = true;
        Soak.copied(change);
    }

    static void progressed() {
        since = System.nanoTime();
    }

    static void hopTwice(Minecraft mc) {
        hops = -1;
        run(mc, Stage.SOAK, server -> hop(server, 2));
    }

    static boolean hopped() {
        return hops == 0;
    }

    static void leave(Minecraft mc) {
        mc.level.disconnect(ClientLevel.DEFAULT_QUIT_MESSAGE);
        mc.disconnect(new GenericMessageScreen(Component.translatable("menu.savingLevel")), false);
        mc.gui.setScreen(new TitleScreen());
    }

    private static void capturePages(Minecraft mc, String directory) throws IOException {
        Screen screen = mc.gui.screen();
        String page = !clear(mc) ? "reload" : screen == null ? null : screen.getClass().getSimpleName();
        pageFrames = page != null && page.equals(lastPage) ? pageFrames + 1 : 0;
        lastPage = page;
        if (page != null && pageFrames == SETTLED_FRAMES && pages.add(page)) capture(mc, directory, "page-" + page);
    }

    private static void capture(Minecraft mc, String directory, String name) throws IOException {
        Path target = Files.createDirectories(Path.of(directory)).resolve(name + ".png");
        Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), image -> {
            try (image) {
                image.writeToFile(target);
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        });
    }

    public static void afterFrame(Minecraft mc) throws Exception {
        if (nested || stage == Stage.DONE || !mc.isGameLoadFinished()) return;
        nested = true;
        try {
            Film.frame(mc, !clear(mc));
            check(!seen("failed"), "other client failed");
            if (guest && !resized && mc.gui.screen() instanceof ServerReconfigScreen && !LoadingPages.idle()) {
                resized = true;
                var window = mc.getWindow();
                window.setWindowed(window.getScreenWidth() * 3 / 4, window.getScreenHeight() * 3 / 4);
            }
            String captures = System.getProperty("freeframes.test.captures");
            if (captures != null) capturePages(mc, captures);
            if (captures != null && captured < 6 && terrainFrames - terrainDrawn > captured) {
                capture(mc, captures, "preview-" + captured++);
            }
            check(System.nanoTime() - since < 85_000_000_000L, "timeout: " + mc.gui.screen() + ", " + (mc.level == null ? null : mc.level.dimension()));
            check(stage == Stage.REFUSED || stage == Stage.DROPPED || !(mc.gui.screen() instanceof DisconnectedScreen), "unexpected disconnect: " + mc.gui.screen());
            if (!action.isDone()) return;
            action.join();
            switch (stage) {
                case START -> {
                    if (!(mc.gui.screen() instanceof TitleScreen) || !clear(mc)) return;
                    check(Feature.TRANSITIONS.active() != System.getProperty("freeframes.test.disabled").contains("worldTransitions"), "wrong transition setting");
                    if (guest) {
                        next(Stage.REFUSED);
                        join(mc, new ServerData("Free Frames closed port", "127.0.0.1:1", ServerData.Type.OTHER));
                    }
                    else {
                        next(Stage.CREATE);
                        CreateWorldScreen.openFresh(mc, () -> { throw new AssertionError("world creation cancelled"); });
                    }
                }
                case CREATE -> {
                    if (!(mc.gui.screen() instanceof CreateWorldScreen screen)) return;
                    screen.getUiState().setName("Free Frames local verification");
                    screen.getUiState().setSeed("314159265");
                    screen.getUiState().setGenerateStructures(false);
                    screen.getUiState().setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
                    next(Stage.WORLD);
                    var method = CreateWorldScreen.class.getDeclaredMethod("onCreate");
                    method.setAccessible(true);
                    method.invoke(screen);
                }
                case WORLD -> {
                    if (!ready(mc, Level.OVERWORLD) || mc.player.tickCount < 25) return;
                    if ("soak".equals(mode)) {
                        next(Stage.SOAK);
                        return;
                    }
                    if (single) {
                        run(mc, Stage.HOP, server -> hop(server, 20));
                        return;
                    }
                    owner = mc.player.getUUID();
                    run(mc, Stage.NETHER, server -> move(server, server.getPlayerList().getPlayer(owner), Level.NETHER));
                }
                case SOAK -> {
                    if (!Soak.tick(mc)) return;
                    System.out.println("FREEFRAMES_SOAK_OK");
                    next(Stage.FINISH);
                }
                case HOP -> {
                    if (hops != 0 || !ready(mc, Level.OVERWORLD) || !LoadingPages.idle()) return;
                    System.out.println("FREEFRAMES_HOP_OK");
                    var commands = ClientCommands.getActiveDispatcher();
                    check(commands != null, "missing client commands");
                    var source = (FabricClientCommandSource) mc.player.connection.getSuggestionsProvider();
                    check(commands.execute("freeframes", source) == 1, "settings command failed");
                    next(Stage.MENU);
                }
                case MENU -> {
                    if (!(mc.gui.screen() instanceof OptionsScreen menu)) return;
                    if (++stable < 6) return;
                    String shots = System.getProperty("freeframes.test.captures");
                    if (shots != null) capture(mc, shots, "settings");
                    menu.onClose();
                    check(mc.gui.screen() == null, "settings did not return to world");
                    System.out.println("FREEFRAMES_COMMAND_OK");
                    var tracker = new LevelLoadTracker(60_000);
                    tracker.startClientLoad(mc.player, mc.level);
                    var preview = (TerrainPreview) (Object) tracker;
                    check(!preview.freeframes$canShow(mc), "preview before spawn data");
                    tracker.loadingPacketsReceived();
                    check(!preview.freeframes$canShow(mc), "preview before the player's section was built");
                    tracker.getPlayerCompiledSectionCallback().run();
                    tracker.tickClientLoad();
                    check(preview.freeframes$canShow(mc), "no preview during the closing delay");
                    boolean closesAtOnce = FabricLoader.getInstance().isModLoaded("polydium");
                    check(closesAtOnce || terrainFrames > terrainDrawn == Feature.TRANSITIONS.active(), "preview setting ignored");
                    beforeCheck = terrainFrames;
                    beforeDrawn = terrainDrawn;
                    mc.gui.setScreen(new LevelLoadingScreen(tracker, LevelLoadingScreen.Reason.OTHER));
                    next(Stage.CHECK_LOADING);
                }
                case CHECK_LOADING -> {
                    boolean closed = mc.gui.screen() == null;
                    if (terrainFrames == beforeCheck && !closed) return;
                    boolean hidden = terrainDrawn == beforeDrawn;
                    check(closed || !hidden, "page of the same world hidden");
                    check(mc.player.connection.hasClientLoaded(), "preview changed readiness");
                    System.out.println("FREEFRAMES_PREVIEW_OK");
                    terrainFrames = beforeCheck;
                    terrainDrawn = beforeDrawn;
                    mc.gui.setScreen(null);
                    try (var saves = Files.list(Path.of("saves"))) {
                        worldId = saves.filter(Files::isDirectory).findFirst().orElseThrow().getFileName().toString();
                    }
                    previous = mc.level;
                    next(Stage.EXIT_WORLD);
                    leave(mc);
                }
                case EXIT_WORLD -> {
                    if (!(mc.gui.screen() instanceof TitleScreen) || !clear(mc) || ++stable < 12) return;
                    check(mc.level == null && mc.player == null, "stale world after disconnect");
                    check(Files.size(Path.of("saves", worldId, "level.dat")) > 0, "world was not saved");
                    next(Stage.REOPENED);
                    mc.createWorldOpenFlows().openWorld(worldId, () -> { throw new AssertionError("reopen cancelled"); });
                }
                case REOPENED -> {
                    if (!ready(mc, Level.OVERWORLD) || mc.player.tickCount < 20) return;
                    check(previous != mc.level && mc.getSingleplayerServer() != null, "old client level reused");
                    previous = null;
                    System.out.println("FREEFRAMES_WORLD_REOPENED");
                    next(Stage.FINISH);
                    leave(mc);
                }
                case NETHER -> {
                    if (!ready(mc, Level.NETHER)) return;
                    run(mc, Stage.BACK, server -> move(server, server.getPlayerList().getPlayer(owner), Level.OVERWORLD));
                }
                case BACK -> {
                    if (!ready(mc, Level.OVERWORLD)) return;
                    System.out.println("FREEFRAMES_DIMENSIONS_OK");
                    next(Stage.RELOAD);
                    action = mc.reloadResourcePacks();
                }
                case RELOAD -> {
                    if (!ready(mc, Level.OVERWORLD)) return;
                    run(mc, Stage.LISTEN, Transit::listen);
                }
                case LISTEN -> next(Stage.WAIT_LOGIN);
                case WAIT_LOGIN -> {
                    if (!seen("joined")) return;
                    run(mc, Stage.HOST_BOARD, Transit::scoreboard);
                }
                case HOST_BOARD -> {
                    if (!seen("board")) return;
                    run(mc, Stage.UPDATE_BOARD, s -> {
                        var board = s.getScoreboard();
                        board.getPlayerTeam("lw").setPlayerPrefix(Component.literal("Next-").withStyle(net.minecraft.ChatFormatting.AQUA));
                        board.getOrCreatePlayerScore(ScoreHolder.forNameOnly("Guest7"), board.getObjective("lw")).set(1234);
                    });
                }
                case UPDATE_BOARD -> {
                    if (!seen("updated")) return;
                    run(mc, Stage.WAIT_PACK, server -> second(server).connection.send(new ClientboundResourcePackPushPacket(
                        playPack.id(), playPack.url(), playPack.hash(), false, Optional.empty())));
                }
                case WAIT_PACK -> {
                    if (seen("applied")) run(mc, Stage.WAIT_NETHER, s -> move(s, second(s), Level.NETHER));
                }
                case WAIT_NETHER -> {
                    if (seen("nether")) run(mc, Stage.WAIT_RETURN, s -> move(s, second(s), Level.OVERWORLD));
                }
                case WAIT_RETURN -> {
                    if (seen("returned")) run(mc, Stage.WAIT_RESPAWN, s -> second(s).kill(second(s).level()));
                }
                case WAIT_RESPAWN -> {
                    if (seen("respawned")) run(mc, Stage.WAIT_HELL, s -> move(s, second(s), Level.NETHER));
                }
                case WAIT_HELL -> {
                    if (seen("hell")) run(mc, Stage.WAIT_REVIVED, s -> second(s).kill(second(s).level()));
                }
                case WAIT_REVIVED -> {
                    if (seen("revived")) run(mc, Stage.CONFIGURE, s -> second(s).connection.switchToConfig());
                }
                case CONFIGURE -> {
                    if (System.nanoTime() - since < 550_000_000L) return;
                    if (configuring) next(Stage.WAIT_REJOIN);
                    else action = mc.getSingleplayerServer().submit(() -> {
                        for (var connection : mc.getSingleplayerServer().getConnection().getConnections()) {
                            if (!connection.isMemoryConnection() && connection.getPacketListener() instanceof ServerConfigurationPacketListenerImpl listener) {
                                listener.startConfiguration();
                                configuring = true;
                                break;
                            }
                        }
                    });
                }
                case WAIT_REJOIN -> {
                    if (!seen("rejoined")) return;
                    run(mc, Stage.WAIT_TRANSFER, server -> second(server).connection.send(transfer()));
                }
                case WAIT_TRANSFER -> {
                    if (!seen("transferred")) return;
                    run(mc, Stage.WAIT_CLOSE, server -> {
                        check(second(server).connection.hasClientLoaded(), "missing rejoin confirmation");
                        signal("confirmed");
                    });
                }
                case WAIT_CLOSE -> {
                    if (!seen("closed")) return;
                    http.stop(0);
                    next(Stage.FINISH);
                    leave(mc);
                }
                case REFUSED -> {
                    if (!(mc.gui.screen() instanceof DisconnectedScreen) || ++stable < SETTLED_FRAMES || !LoadingPages.idle()) return;
                    System.out.println("FREEFRAMES_REFUSED_OK");
                    next(Stage.SILENT);
                    mute = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
                    join(mc, muteServer());
                }
                case SILENT -> {
                    if (mc.gui.screen() instanceof ConnectScreen page) {
                        if (++stable < SETTLED_FRAMES) return;
                        for (var child : List.copyOf(page.children())) {
                            if (!(child instanceof Button button) || !button.getMessage().equals(CommonComponents.GUI_CANCEL)) continue;
                            press(button);
                        }
                        check(!(mc.gui.screen() instanceof ConnectScreen), "cancel did not leave the page");
                        return;
                    }
                    if (!LoadingPages.idle()) return;
                    System.out.println("FREEFRAMES_CANCEL_OK");
                    mute.close();
                    mute = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
                    next(Stage.DROPPED);
                    join(mc, muteServer());
                    CompletableFuture.runAsync(() -> {
                        try {
                            mute.accept().close();
                        } catch (IOException failure) {
                            throw new java.io.UncheckedIOException(failure);
                        }
                    });
                }
                case DROPPED -> {
                    if (!(mc.gui.screen() instanceof DisconnectedScreen) || ++stable < SETTLED_FRAMES || !LoadingPages.idle()) return;
                    mute.close();
                    System.out.println("FREEFRAMES_DROPPED_OK");
                    next(Stage.CONNECT);
                    mc.gui.setScreen(new TitleScreen());
                }
                case CONNECT -> {
                    if (!seen("ready")) return;
                    String address = "127.0.0.1:" + Integer.parseInt(Files.readString(link.resolve("port")));
                    data = new ServerData("Free Frames loopback test", address, ServerData.Type.OTHER);
                    data.setResourcePackStatus(ServerData.ServerPackStatus.PROMPT);
                    next(Stage.PING);
                    ping();
                }
                case PING -> {
                    pinger.tick();
                    if (!pong) {
                        if (System.nanoTime() - pinged < 5_000_000_000L) return;
                        System.out.println("FREEFRAMES_PING_RETRY");
                        pinger.removeAll();
                        ping();
                        return;
                    }
                    check(data.motd != null && data.ping >= 0, "invalid ping status");
                    pinger.removeAll();
                    System.out.println("FREEFRAMES_PING_OK");
                    next(Stage.PLAY);
                    join(mc, data);
                }
                case PLAY -> {
                    if (mc.gui.screen() instanceof ConfirmScreen question) {
                        if (++stable < SETTLED_FRAMES || !LoadingPages.idle()) return;
                        for (var child : question.children()) {
                            if (child instanceof Button button && button.getMessage().equals(CommonComponents.GUI_YES)) {
                                press(button);
                                break;
                            }
                        }
                        check(!asked && !(mc.gui.screen() instanceof ConfirmScreen), "the pack question stays open");
                        asked = true;
                        return;
                    }
                    if (!ready(mc, Level.OVERWORLD) || mc.player.tickCount < 25) return;
                    check(mc.getSingleplayerServer() == null, "not a remote client");
                    check(asked && mc.getResourceManager().getNamespaces().contains("lwcheck"), "missing login pack");
                    System.out.println("FREEFRAMES_LOGIN_PACK_OK");
                    signal("joined");
                    next(Stage.BOARD);
                }
                case BOARD -> {
                    if (Feature.SIDEBAR.active() ? firstPrefix < 120 : ++stable < 120) return;
                    signal("board");
                    next(Stage.NEW_SCORE);
                }
                case NEW_SCORE -> {
                    if (Feature.SIDEBAR.active() ? updatedScore < 8 || secondPrefix < 120 : ++stable < 120) return;
                    check(!Feature.SIDEBAR.active() || widths >= 120, "sidebar width hook missing");
                    System.out.println("FREEFRAMES_WIDTHS_OK " + widths);
                    System.out.println("FREEFRAMES_SIDEBAR_OK");
                    signal("updated");
                    next(Stage.PACK);
                }
                case PACK -> {
                    if (!mc.getResourceManager().getNamespaces().contains("lwoverlay") || !ready(mc, Level.OVERWORLD)) return;
                    check(mc.getResourceManager().getResource(Identifier.fromNamespaceAndPath("lwoverlay", "probe/exclusive.txt")).isPresent(),
                        "missing server pack overlay");
                    signal("applied");
                    System.out.println("FREEFRAMES_SERVER_PACK_OK");
                    terrainLate = true;
                    next(Stage.SWITCH);
                }
                case SWITCH -> {
                    if (!ready(mc, Level.NETHER)) return;
                    if (terrainLate) {
                        if (mc.player.tickCount < 40) return;
                        check(LoadingPages.idle(), "late terrain blocks the view");
                        terrainLate = false;
                    }
                    if (!LoadingPages.idle()) return;
                    signal("nether");
                    next(Stage.RETURN);
                }
                case RETURN -> {
                    if (!ready(mc, Level.OVERWORLD)) return;
                    if (mc.player.tickCount < 60) return;
                    signal("returned");
                    next(Stage.DIE);
                }
                case DIE -> {
                    if (!(mc.gui.screen() instanceof DeathScreen) || ++stable < SETTLED_FRAMES) return;
                    next(Stage.RESPAWN);
                    pageChanges = 0;
                    mc.player.respawn();
                }
                case RESPAWN -> {
                    if (mc.gui.screen() instanceof LevelLoadingScreen) {
                        respawnFrames++;
                        check(LoadingPages.idle() && !LoadingPages.unified() && !LoadingPages.previewing(), "respawn not left to the game");
                    }
                    if (!ready(mc, Level.OVERWORLD) || !mc.player.isAlive() || !LoadingPages.idle()) return;
                    System.out.println("FREEFRAMES_RESPAWN_OK frames=" + respawnFrames);
                    check(pageChanges == 0, "respawn page changed");
                    previous = mc.level;
                    signal(diedInNether ? "revived" : "respawned");
                    next(diedInNether ? Stage.REJOIN : Stage.HELL);
                }
                case HELL -> {
                    if (!ready(mc, Level.NETHER) || !LoadingPages.idle() || !mc.player.connection.hasClientLoaded() || ++stable < SETTLED_FRAMES) return;
                    diedInNether = true;
                    signal("hell");
                    next(Stage.DIE);
                }
                case REJOIN -> {
                    if (mc.level == previous || !ready(mc, Level.OVERWORLD) || mc.player.tickCount < 25) return;
                    previous = mc.level;
                    signal("rejoined");
                    next(Stage.TRANSFER);
                }
                case TRANSFER -> {
                    if (mc.level == null || mc.level == previous || !ready(mc, Level.OVERWORLD) || mc.player.tickCount < 25) return;
                    previous = null;
                    System.out.println("FREEFRAMES_TRANSFER_OK");
                    signal("transferred");
                    next(Stage.LEAVE);
                }
                case LEAVE -> {
                    if (!seen("confirmed")) return;
                    next(Stage.FINISH);
                    leave(mc);
                }
                case FINISH -> {
                    if (!(mc.gui.screen() instanceof TitleScreen) || !clear(mc) || ++stable < 15) return;
                    if (!LoadingPages.idle()) return;
                    check(mc.level == null && mc.player == null, "stale world");
                    check(!mc.getResourceManager().getNamespaces().contains("lwcheck"), "server resource pack leaked after disconnect");
                    check(terrainDrawn <= terrainFrames, "invalid terrain counters");
                    if (Boolean.getBoolean("freeframes.test.refuseCopies")) check(!copiedOnce, "window copied");
                    else if (Feature.SMOOTH.active()) check(copiedOnce, "window never copied");
                    else check(!copiedOnce || Feature.LOADING_PAGES.active(), "window copied without need");
                    if (!Feature.TRANSITIONS.active()) check(terrainFrames == terrainDrawn, "disabled preview masked terrain");
                    System.out.println("FREEFRAMES_TERRAIN kept=" + terrainDrawn + " previewed=" + (terrainFrames - terrainDrawn));
                    if (guest) signal("closed");
                    next(Stage.DONE);
                    System.out.println(single ? "FREEFRAMES_WORLD_OK" : "FREEFRAMES_TRANSIT_OK " + (guest ? "guest" : "host"));
                    mc.stop();
                }
                default -> throw new AssertionError(stage);
            }
        } finally {
            nested = false;
        }
    }
}
