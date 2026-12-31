package fpsprobe;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

final class Picture {
    static boolean active;
    private static final String[] NAMES = {"off", "on", "control"};
    private static final float[][] VIEWS = {{0, 12}, {120, 5}, {240, 35}};
    private static int step = -1;
    private static long start;

    static void frame(Minecraft mc) {
        long now = System.nanoTime();
        var view = VIEWS[Math.clamp(step / NAMES.length, 0, VIEWS.length - 1)];
        mc.player.setYRot(view[0]); mc.player.setXRot(view[1]); mc.player.yRotO = view[0]; mc.player.xRotO = view[1];
        mc.gui.setScreen(null);
        if (step < 0) {
            if (start == 0) {
                start = now;
                mc.options.glintSpeed().set(0.0);
                var server = mc.getSingleplayerServer();
                server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "tick freeze"));
                server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "execute as @e[tag=hurt] run damage @s 1"));
            }
            mc.particleEngine.clearParticles();
            if (now - start < 3e9) return;
            new java.io.File(mc.gameDirectory, "screenshots").mkdirs();
            if (Sweep.frame(mc, Picture::meshes)) return;
            step = 0; start = now;
            return;
        }
        boolean on = step % NAMES.length == 1;
        meshes(on);
        if (now - start < 1.5e9) return;
        Screenshot.grab(mc.gameDirectory, NAMES[step % NAMES.length] + step / NAMES.length + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
        start = now;
        if (++step == NAMES.length * VIEWS.length) { items(); Yields.print(); System.out.println("PROBE done"); Probe.phase = 9; active = false; mc.stop(); }
    }

    private static void meshes(boolean on) {
        try {
            var field = Class.forName("dev.freeframes.entity.EntityMeshes").getDeclaredField("failed");
            field.setAccessible(true);
            if (on && step >= 0 && step % NAMES.length == 1 && System.nanoTime() - start > 1.4e9 && field.getBoolean(null)) System.out.println("PROBE meshes failed");
            field.setBoolean(null, !on);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        try { Class.forName("org.polyfrost.polydium.client.PolydiumToggles").getField("modelInstancing").setBoolean(null, on); }
        catch (ReflectiveOperationException e) { return; }
    }

    private static Object read(Object owner, Class<?> type, String name) throws ReflectiveOperationException {
        var field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(owner);
    }

    private static void items() {
        try {
            var type = Class.forName("dev.freeframes.entity.ItemMeshes");
            System.out.println("PROBE items count=" + read(null, type, "count"));
            int shown = 0;
            for (var variants : ((java.util.Map<?, ?>) read(null, type, "items")).values()) {
                for (var item : (java.util.List<?>) variants) {
                    if (shown++ > 40) return;
                    var quads = (net.minecraft.client.resources.model.geometry.BakedQuad[]) read(item, item.getClass(), "quads");
                    var first = quads[0].materialInfo();
                    System.out.println("PROBE item " + first.sprite().contents().name() + " quads=" + quads.length + " frames=" + read(item, item.getClass(), "frames")
                        + " type=" + (read(item, item.getClass(), "type") != null) + " mesh=" + (read(item, item.getClass(), "mesh") != null)
                        + " own=" + first.itemRenderType().pipeline().getLocation() + " animated=" + first.sprite().contents().isAnimated() + " glow=" + first.lightEmission());
                }
            }
        } catch (ReflectiveOperationException e) { System.out.println("PROBE items " + e); }
    }
}
