package dev.freeframes.loading;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.util.ARGB;
import org.joml.Matrix3x2f;

public final class ScreenDraw {
    private ScreenDraw() {}

    public static void screen(Minecraft client, Screen screen, GuiGraphicsExtractor graphics) {
        var window = client.getWindow();
        screen.extractRenderStateWithTooltipAndSubtitles(graphics,
            (int) client.mouseHandler.getScaledXPos(window), (int) client.mouseHandler.getScaledYPos(window),
            client.getDeltaTracker().getGameTimeDeltaTicks());
    }

    static void image(Minecraft client, RenderTarget image, GuiGraphicsExtractor graphics, float alpha) {
        var window = client.getWindow();
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        float right = (float) width * window.getGuiScale() / window.getWidth();
        float bottom = 1 - (float) height * window.getGuiScale() / window.getHeight();
        client.gameRenderer.gameRenderState().guiRenderState.addGuiElement(new BlitRenderState(RenderPipelines.GUI_TEXTURED, ColorTarget.texture(image),
            new Matrix3x2f(), 0, 0, width, height, 0, right, 1, bottom, ARGB.white(alpha), null));
    }
}
