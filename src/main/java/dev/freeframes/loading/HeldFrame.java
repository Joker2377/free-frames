package dev.freeframes.loading;

import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.freeframes.Log;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class HeldFrame implements AutoCloseable {
    private static boolean unsupported;

    private final RenderTarget image;

    private HeldFrame(RenderTarget image) {
        this.image = image;
    }

    static HeldFrame capture(Minecraft client) {
        RenderTarget shown = client.gameRenderer.mainRenderTarget();
        if (unsupported || !client.isGameLoadFinished() || shown.getColorTexture() == null) return null;
        try {
            return new HeldFrame(ColorTarget.copy(shown));
        } catch (RuntimeException failure) {
            Log.LOG.warn("Cannot copy the window. Loading pages change without a transition.", failure);
            unsupported = true;
            return null;
        }
    }

    void draw(Minecraft client, GuiGraphicsExtractor graphics, float alpha) {
        ScreenDraw.image(client, image, graphics, alpha);
    }

    @Override
    public void close() {
        image.destroyBuffers();
    }
}
