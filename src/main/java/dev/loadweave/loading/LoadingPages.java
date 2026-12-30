package dev.loadweave.loading;

import dev.loadweave.Feature;
import dev.loadweave.Settings;
import dev.loadweave.optimize.ConnectAccess;
import dev.loadweave.optimize.GuiOverlayAccess;
import dev.loadweave.optimize.LevelLoadingAccess;
import dev.loadweave.optimize.ReloadAccess;
import dev.loadweave.optimize.ReloadPhaseAccess;
import java.lang.ref.WeakReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.ServerReconfigScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.server.packs.resources.ReloadInstance;
import net.minecraft.util.ARGB;

public final class LoadingPages {
    private static final double LONGEST_STEP = Transition.SECONDS / 5;
    private static final int TEXT_ABOVE_MIDDLE = 50;
    private static final float BACKDROP_SHADE = 0.4F;
    private static final int BUTTON_WIDTH = 200;
    private static final int BUTTON_HEIGHT = 20;

    private enum View { NORMAL, PAGE, SPLASH }

    private static final LoadingBar bar = new LoadingBar();
    private static final Transition transition = new Transition();
    private static View view = View.NORMAL;
    private static boolean inWorld;
    private static boolean died;
    private static WeakReference<ClientLevel> lastLevel = new WeakReference<>(null);
    private static boolean respawning;
    private static boolean previewing;
    private static HeldFrame backdrop;
    private static boolean preparing;
    private static boolean pictureKept;
    private static WeakReference<Screen> lastPage = new WeakReference<>(null);
    private static long previousFrame;

    private LoadingPages() {}

    public static boolean idle() {
        return backdrop == null && transition.uses(null) && !bar.visible();
    }

    public static boolean unified() {
        return previousFrame != 0 && Feature.LOADING_PAGES.active() && !respawning;
    }

    public static boolean previewing() {
        return previewing;
    }

    public static void keepPicture(boolean keep) {
        pictureKept = keep;
    }

    public static void beforeFrame(Minecraft client) {
        long now = System.nanoTime();
        double seconds = Math.clamp((now - previousFrame) * 1.0E-9, 0, LONGEST_STEP);
        previousFrame = now;
        if (pictureKept && Feature.SMOOTH.active()) {
            fadeFrom(HeldFrame.capture(client));
            return;
        }

        var overlay = ((GuiOverlayAccess) client.gui).loadweave$actualOverlay() instanceof ReloadAccess reload ? reload : null;
        Screen screen = client.gui.screen();
        boolean wasInWorld = inWorld;
        inWorld = client.level != null;
        if (!(screen instanceof LevelLoadingScreen)) rememberWorld(client);
        if (overlay == null && screen == null && view == View.NORMAL && !preparing && idle()) {
            previewing = false;
            return;
        }
        respawning = inWorld && screen instanceof LevelLoadingScreen && (died || lastLevel.refersTo(client.level));
        previewing = Feature.TRANSITIONS.active() && !respawning && screen instanceof LevelLoadingScreen page
            && ((LevelLoadingAccess) page).loadweave$tracker() instanceof TerrainPreview terrain && terrain.loadweave$canShow(client);

        View next = overlay != null && !(overlay.loadweave$fadeIn() && reloadsInGame()) ? View.SPLASH
            : isPage(screen) && !previewing && !respawning ? View.PAGE : View.NORMAL;
        boolean needed = screen != null && !isPage(screen);
        if (transition.held() && overlay == null && (needed || client.level == null || VisibleTerrain.drawn(client))) transition.release();
        release(transition.advance(seconds));
        boolean wasPreparing = preparing;
        preparing = overlay != null && next != View.SPLASH && !replacingResources(overlay.loadweave$reload());
        if (next != view) change(client, next, wasInWorld);
        else if (wasPreparing && !preparing && Feature.SMOOTH.active()) {
            fadeFrom(HeldFrame.capture(client));
            transition.hold();
        }

        if (unified()) {
            LoadingStage stage = stage(client, screen);
            float known = LoadingProgress.UNKNOWN;
            if (overlay != null) {
                if (stage == null) stage = LoadingStage.RESOURCES;
                known = overlay.loadweave$reload().getActualProgress();
            } else if (stage == LoadingStage.STARTING) {
                var tracker = ((LevelLoadingAccess) screen).loadweave$tracker();
                if (tracker.hasProgress()) known = tracker.serverProgress();
            }
            boolean samePage = screen != null && lastPage.refersTo(screen);
            if (isPage(screen) && !samePage) lastPage = new WeakReference<>(screen);
            bar.update(stage, known, next == View.PAGE, samePage, seconds);
        }
    }

    public static void afterFrame(Minecraft client, GuiGraphicsExtractor graphics) {
        transition.draw(client, graphics);
        if (unified()) bar.draw(graphics, client.getWindow().getGuiScale());
    }

    public static boolean drawBackground(Minecraft client, Screen screen, GuiGraphicsExtractor graphics) {
        if (!isPage(screen)) return false;
        if (previewing) return true;
        if (!unified()) return false;
        if (backdrop != null) {
            backdrop.draw(client, graphics, 1);
            graphics.fill(0, 0, screen.width, screen.height, ARGB.black(BACKDROP_SHADE));
            graphics.nextStratum();
        } else client.gameRenderer.panorama().extractRenderState(graphics, screen.width, screen.height);
        if (client.options.getMenuBackgroundBlurriness() >= 1) graphics.blurBeforeThisStratum();
        Screen.extractMenuBackgroundTexture(graphics, Screen.MENU_BACKGROUND, 0, 0, 0, 0, screen.width, screen.height);
        return true;
    }

    public static int textY(int screenHeight) {
        return screenHeight / 2 - TEXT_ABOVE_MIDDLE;
    }

    public static void placeButton(AbstractWidget button, int screenWidth, int screenHeight) {
        button.setRectangle(BUTTON_WIDTH, BUTTON_HEIGHT, (screenWidth - BUTTON_WIDTH) / 2, screenHeight / 4 + 132);
    }

    private static void change(Minecraft client, View next, boolean wasInWorld) {
        boolean smooth = Feature.SMOOTH.active();
        boolean keepWorld = next == View.PAGE && wasInWorld && unified();
        HeldFrame shown = smooth || keepWorld ? HeldFrame.capture(client) : null;
        HeldFrame oldBackdrop = backdrop;
        backdrop = keepWorld ? shown : null;
        release(oldBackdrop);
        if (smooth) {
            fadeFrom(shown);
            if (view != View.NORMAL && client.level != null) transition.hold();
        }
        view = next;
    }

    private static void rememberWorld(Minecraft client) {
        died = client.player != null && client.player.isDeadOrDying();
        if (!lastLevel.refersTo(client.level)) lastLevel = new WeakReference<>(client.level);
    }

    private static void fadeFrom(HeldFrame shown) {
        if (shown != null) release(transition.replace(shown));
    }

    private static boolean replacingResources(ReloadInstance reload) {
        return reload.isDone() || reload instanceof ReloadPhaseAccess phases && phases.loadweave$prepared().isDone();
    }

    private static boolean reloadsInGame() {
        return Feature.BACKGROUND.active() || Settings.SYSTEM.unavailable(Feature.BACKGROUND) != null;
    }

    private static void release(HeldFrame frame) {
        if (frame != null && frame != backdrop && !transition.uses(frame)) frame.close();
    }

    private static boolean isPage(Screen screen) {
        return screen instanceof LevelLoadingScreen || screen instanceof ConnectScreen || screen instanceof ServerReconfigScreen
            || screen instanceof GenericMessageScreen || screen instanceof ProgressScreen;
    }

    private static LoadingStage stage(Minecraft client, Screen screen) {
        return switch (screen) {
            case ConnectScreen page -> {
                var connection = ((ConnectAccess) page).loadweave$connection();
                var listener = connection == null ? null : connection.getPacketListener();
                if (listener == null) yield LoadingStage.CONNECTING;
                yield listener.protocol() == ConnectionProtocol.LOGIN ? LoadingStage.LOGIN : LoadingStage.CONFIGURING;
            }
            case ServerReconfigScreen _ -> LoadingStage.CONFIGURING;
            case LevelLoadingScreen _ -> client.level == null ? LoadingStage.STARTING : LoadingStage.TERRAIN;
            case GenericMessageScreen page -> page.getTitle().equals(Gui.SAVING_LEVEL) ? LoadingStage.SAVING : LoadingStage.OPENING;
            case null, default -> null;
        };
    }
}
