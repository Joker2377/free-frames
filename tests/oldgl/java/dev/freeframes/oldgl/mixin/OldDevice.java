package dev.freeframes.oldgl.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = {"com.mojang.blaze3d.opengl.GlDevice", "com.mojang.renderpearl.backend.opengl.GlDevice"})
abstract class OldDevice {
    @Shadow protected static boolean USE_GL_ARB_vertex_attrib_binding;
    @Shadow protected static boolean USE_GL_ARB_direct_state_access;
    @Shadow protected static boolean USE_GL_ARB_buffer_storage;
    @Shadow protected static boolean USE_GL_ARB_base_instance;
    @Shadow protected static boolean USE_GL_ARB_draw_indirect;
    @Shadow protected static boolean USE_GL_ARB_multi_draw_indirect;
    @Shadow protected static boolean USE_GL_ARB_shader_draw_parameters;

    @Inject(method = "<clinit>", at = @At("RETURN"))
    private static void oldgl$withoutExtensions(CallbackInfo ci) {
        USE_GL_ARB_vertex_attrib_binding = false;
        USE_GL_ARB_direct_state_access = false;
        USE_GL_ARB_buffer_storage = false;
        USE_GL_ARB_base_instance = false;
        USE_GL_ARB_draw_indirect = false;
        USE_GL_ARB_multi_draw_indirect = false;
        USE_GL_ARB_shader_draw_parameters = false;
        System.out.println("FREEFRAMES_OLD_OPENGL");
    }
}
