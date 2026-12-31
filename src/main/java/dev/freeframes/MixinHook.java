package dev.freeframes;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

record MixinHook(String method, List<String> calls, Effect effect) {
    enum Effect { ADDS, CHANGES, REPLACES }

    private static final String MIXIN = "Lorg/spongepowered/asm/mixin/";
    private static final String ANY = "*";
    static final MixinHook UNKNOWN = new MixinHook(ANY, List.of(""), Effect.REPLACES);

    static List<MixinHook> of(ClassNode mixin) {
        var hooks = new ArrayList<MixinHook>();
        for (var method : mixin.methods) {
            var annotations = annotations(method);
            for (var annotation : annotations) {
                if (annotation.desc.equals(MIXIN + "Overwrite;")) hooks.add(new MixinHook(method.name, List.of(), Effect.REPLACES));
                var calls = list(value(annotation, "at")).stream().map(at -> value((AnnotationNode) at, "target"))
                    .filter(String.class::isInstance).map(String.class::cast).toList();
                var effect = effect(annotation);
                for (var selector : list(value(annotation, "method"))) hooks.add(new MixinHook(name(selector), calls, effect));
                for (var selector : list(value(annotation, "target"))) hooks.add(new MixinHook(name(selector), calls, effect));
            }
            if (annotations.isEmpty() && (method.access & (Opcodes.ACC_PRIVATE | Opcodes.ACC_SYNTHETIC | Opcodes.ACC_ABSTRACT)) == 0) {
                hooks.add(new MixinHook(method.name, List.of(), Effect.REPLACES));
            }
        }
        return hooks;
    }

    private static Effect effect(AnnotationNode annotation) {
        if (annotation.desc.endsWith("/WrapMethod;") || Boolean.TRUE.equals(value(annotation, "cancellable"))) return Effect.REPLACES;
        return annotation.desc.equals(MIXIN + "injection/Inject;") ? Effect.ADDS : Effect.CHANGES;
    }

    boolean reaches(String target) {
        return method.equals(ANY) || method.equals(target);
    }

    boolean wraps(String call) {
        return calls.isEmpty() && effect != Effect.ADDS || calls.stream().anyMatch(target -> target.contains(call + "(") || target.endsWith(call));
    }

    private static List<AnnotationNode> annotations(MethodNode method) {
        return Stream.of(method.visibleAnnotations, method.invisibleAnnotations).filter(found -> found != null).flatMap(List::stream).toList();
    }

    private static Object value(AnnotationNode annotation, String name) {
        if (annotation.values == null) return null;
        for (int i = 0; i < annotation.values.size(); i += 2) if (annotation.values.get(i).equals(name)) return annotation.values.get(i + 1);
        return null;
    }

    private static List<?> list(Object value) {
        return value == null ? List.of() : value instanceof List<?> several ? several : List.of(value);
    }

    private static String name(Object selector) {
        if (selector instanceof AnnotationNode description) return value(description, "value") instanceof String name ? name : ANY;
        String text = selector.toString().replaceAll("\\s", "");
        if (text.startsWith("/") || text.startsWith("@") || text.contains("name=")) return ANY;
        text = text.split("[(:{]", 2)[0];
        text = text.substring(Math.max(text.lastIndexOf(';'), text.lastIndexOf('.')) + 1);
        return text.isEmpty() || text.endsWith("*") ? ANY : text.endsWith("+") ? text.substring(0, text.length() - 1) : text;
    }
}
