package fpsprobe;

final class Yields {
    static void print() {
        try {
            for (Object area : Class.forName("dev.loadweave.Area").getEnumConstants()) {
                var others = area.getClass().getDeclaredMethod("others");
                others.setAccessible(true);
                System.out.println("PROBE yields " + area + " " + others.invoke(area));
            }
        } catch (ClassNotFoundException missing) {
            System.out.println("PROBE yields unknown");
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException(failure);
        }
    }
}
