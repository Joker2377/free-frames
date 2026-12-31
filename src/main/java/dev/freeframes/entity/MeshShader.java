package dev.freeframes.entity;

import java.util.List;
import java.util.regex.Pattern;

public final class MeshShader {
    static final String BONES = "Bones";
    private static final String OPTIONAL = "UV3";
    private static final Pattern MAIN = Pattern.compile("\\bvoid\\s+main\\s*\\(\\s*(?:void)?\\s*\\)");
    private static final Pattern INPUT = Pattern.compile("(?m)^\\s*(?:layout\\s*\\([^)]*\\)\\s*)?in\\s+\\w+\\s+(\\w+)\\s*;");
    private static final Pattern INDEX = Pattern.compile("\\bgl_(?:Vertex|Instance|Base)");
    private static final List<Input> INPUTS = List.of(
        new Input("vec3", "Position", "vec3(dot(boneX, corner), dot(boneY, corner), dot(boneZ, corner))"),
        new Input("vec4", "Color", "InstanceColor"),
        new Input("vec2", "UV0", "mix(InstanceSprite.xy, InstanceSprite.zw, MeshUV)"),
        new Input("ivec2", "UV1", "InstanceOverlay"),
        new Input("ivec2", "UV2", "InstanceLight"),
        new Input("vec3", "Normal", "facing()"));
    private static final String MAIN_START = """

        uniform samplerBuffer Bones;

        vec4 boneX;
        vec4 boneY;
        vec4 boneZ;

        vec3 facing() {
            vec3 turned = vec3(dot(boneX.xyz, MeshNormal), dot(boneY.xyz, MeshNormal), dot(boneZ.xyz, MeshNormal));
            return trunc(normalize(turned) * 127.0) / 127.0;
        }

        void main() {
            int bone = InstanceBones + MeshBone * 3;
            boneX = texelFetch(Bones, bone);
            boneY = texelFetch(Bones, bone + 1);
            boneZ = texelFetch(Bones, bone + 2);
            vec4 corner = vec4(MeshPosition, 1.0);
        """;

    private MeshShader() {}

    private record Input(String type, String name, String value) {
        Pattern declaration(boolean located) {
            return Pattern.compile("(?m)^(\\s*)" + (located ? "(?:layout\\s*\\([^)]*\\)\\s*)?" : "") + "in\\s+" + type + "\\s+" + name + "\\s*;");
        }
    }

    static boolean fills(String input) {
        return INPUTS.stream().anyMatch(known -> known.name.equals(input));
    }

    public static String rewrite(String source, boolean located) {
        if (source == null || INDEX.matcher(source).find() || !MAIN.matcher(source).find()) return null;
        var assignments = new StringBuilder();
        for (var input : INPUTS) {
            var declaration = input.declaration(located).matcher(source);
            if (!declaration.find()) continue;
            source = declaration.replaceFirst("$1" + input.type + " " + input.name + ";");
            assignments.append("    ").append(input.name).append(" = ").append(input.value).append(";\n");
        }
        if (assignments.isEmpty() || INPUT.matcher(source).results().anyMatch(left -> !located || !left.group(1).equals(OPTIONAL))) return null;
        String original = source.contains("invariant gl_Position") ? "void freeframes_original()" : "invariant gl_Position;\n\nvoid freeframes_original()";
        return MAIN.matcher(source).replaceFirst(original) + "\n" + MeshInput.declarations(located) + MAIN_START + assignments + "    freeframes_original();\n}\n";
    }
}
