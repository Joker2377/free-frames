package dev.freeframes.paths;

import sun.misc.Unsafe;

@SuppressWarnings({"unchecked", "removal"})
final class Blank {
    private static final Unsafe UNSAFE = find();

    private Blank() {}

    static <T> T create(Class<T> type) throws InstantiationException {
        return (T) UNSAFE.allocateInstance(type);
    }

    static void set(Class<?> owner, Object target, String name, Object value) throws NoSuchFieldException {
        var field = owner.getDeclaredField(name);
        if (target == null) UNSAFE.putObject(UNSAFE.staticFieldBase(field), UNSAFE.staticFieldOffset(field), value);
        else UNSAFE.putObject(target, UNSAFE.objectFieldOffset(field), value);
    }

    private static Unsafe find() {
        try {
            var field = Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            return (Unsafe) field.get(null);
        } catch (ReflectiveOperationException failure) {
            throw new ExceptionInInitializerError(failure);
        }
    }
}
