package fpsprobe;

final class Yields {
    private Yields() {}

    static void print() {
        try {
            var others = Class.forName("dev.loadweave.Area").getDeclaredMethod("others");
            others.setAccessible(true);
            for (Object area : Class.forName("dev.loadweave.Area").getEnumConstants()) System.out.println("PROBE yields " + area + " " + others.invoke(area));
            var feature = Class.forName("dev.loadweave.Feature");
            var notice = Class.forName("dev.loadweave.FeatureText").getDeclaredMethod("notice", feature);
            notice.setAccessible(true);
            for (Object one : feature.getEnumConstants()) {
                if (notice.invoke(null, one) instanceof net.minecraft.network.chat.Component text) System.out.println("PROBE notice " + one + " " + text.getString());
            }
        } catch (ReflectiveOperationException absent) {
            System.out.println("PROBE yields unknown");
        }
    }
}
