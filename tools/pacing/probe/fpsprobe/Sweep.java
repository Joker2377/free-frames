package fpsprobe;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.File;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

final class Sweep {
    static final int AGES = Integer.getInteger("probe.ages", 0);
    private static final float[][] VIEWS = {{0, 12}, {120, 5}, {240, 35}};
    private static int age, frames, view, saved;
    private static NativeImage off, with;
    private static long settled;
    private static volatile NativeImage taken;
    private static boolean on, waiting;
    private static int shot;

    static boolean frame(Minecraft mc, java.util.function.Consumer<Boolean> meshes) {
        if (AGES == 0 || view == 3) return false;
        mc.player.setYRot(VIEWS[view][0]); mc.player.setXRot(VIEWS[view][1]); mc.player.yRotO = VIEWS[view][0]; mc.player.xRotO = VIEWS[view][1];
        for (var entity : mc.level.entitiesForRendering()) if (entity != mc.player) entity.tickCount = 600 + age;
        mc.particleEngine.clearParticles();
        meshes.accept(on);
        if (settled == 0) settled = System.nanoTime();
        if (System.nanoTime() - settled < 2e9) return true;
        if (waiting) {
            var image = taken;
            if (image == null) return true;
            taken = null; waiting = false; frames = 0;
            if (shot == 0) { off = image; shot = 1; on = true; return true; }
            if (shot == 1) { with = image; shot = 2; on = false; return true; }
            compare(mc, off, with, image);
            off.close(); with.close(); image.close(); shot = 0;
            if (++age == AGES) { age = 0; view++; settled = 0; }
            if (view == 3) return false;
            return true;
        }
        if (++frames < 6) return true;
        waiting = true;
        Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), image -> taken = image);
        return true;
    }

    private static void compare(Minecraft mc, NativeImage before, NativeImage with, NativeImage after) {
        int width = before.getWidth(), height = before.getHeight(), pixels = 0, solid = 0, left = width, top = height, right = 0, bottom = 0;
        var changed = new boolean[width * height];
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            int color = before.getPixel(x, y);
            if (after.getPixel(x, y) != color || distance(color, with.getPixel(x, y)) <= 2) continue;
            pixels++;
            int at = y * width + x;
            changed[at] = true;
            if (x == 0 || y == 0 || !changed[at - 1] || !changed[at - width] || !changed[at - width - 1]) continue;
            solid++; left = Math.min(left, x); right = Math.max(right, x); top = Math.min(top, y); bottom = Math.max(bottom, y);
        }
        System.out.println("PROBE sweep age=" + (600 + age) + " view=" + view + " solid=" + solid + " pixels=" + pixels + " box=" + left + "," + top + "," + right + "," + bottom);
        if (solid > 8 && saved++ < 12) try {
            before.writeToFile(new File(mc.gameDirectory, "screenshots/s" + age + "v" + view + "off.png"));
            with.writeToFile(new File(mc.gameDirectory, "screenshots/s" + age + "v" + view + "on.png"));
        } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
    }

    private static int distance(int a, int b) {
        int most = 0;
        for (int shift = 0; shift < 24; shift += 8) most = Math.max(most, Math.abs((a >> shift & 255) - (b >> shift & 255)));
        return most;
    }
}
