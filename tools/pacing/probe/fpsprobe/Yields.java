package fpsprobe;

final class Yields {
    private Yields() {}

    static void print() {
        try {
            var others = Class.forName("dev.freeframes.Area").getDeclaredMethod("others");
            others.setAccessible(true);
            for (Object area : Class.forName("dev.freeframes.Area").getEnumConstants()) System.out.println("PROBE yields " + area + " " + others.invoke(area));
            var feature = Class.forName("dev.freeframes.Feature");
            var notice = Class.forName("dev.freeframes.FeatureText").getDeclaredMethod("notice", feature);
            notice.setAccessible(true);
            for (Object one : feature.getEnumConstants()) {
                if (notice.invoke(null, one) instanceof net.minecraft.network.chat.Component text) System.out.println("PROBE notice " + one + " " + text.getString());
            }
        } catch (ReflectiveOperationException absent) {
            System.out.println("PROBE yields unknown");
        }
    }
}
