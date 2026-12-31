package dev.freeframes.paths;

import com.mojang.renderpearl.api.device.DeviceFeatures;
import com.mojang.renderpearl.api.device.DeviceInfo;
import com.mojang.renderpearl.api.device.DeviceLimits;
import com.mojang.renderpearl.api.device.DeviceType;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.device.HintsAndWorkarounds;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline;
import com.mojang.renderpearl.backend.api.GpuDeviceBackend;
import com.mojang.renderpearl.frontend.FrontendGpuDevice;
import com.mojang.renderpearl.util.ShaderCompileException;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.stream.Collectors;

final class Driver {
    private static final DeviceInfo INFO = new DeviceInfo("fake", "fake", "fake", true, "Fake", 1, new DeviceLimits(1, 256, 16384, 1L << 30, 1024, 8, 1024),
        new DeviceFeatures(true, true, true, true, true, true, true, true), Set.of(), new HintsAndWorkarounds(false, false, false, false), DeviceType.CPU);

    private Driver() {}

    static GpuDevice device(BiFunction<Method, Object[], Object> parts, Consumer<Program> compiled) {
        var backend = Recording.proxy(GpuDeviceBackend.class, (self, method, args) -> switch (method.getName()) {
            case "getDeviceInfo" -> INFO;
            case "compilePipeline" -> {
                var program = program((BackendRenderPipeline.CreateInfo) args[0]);
                compiled.accept(program);
                yield (BackendRenderPipeline.Pending) () -> program;
            }
            default -> parts.apply(method, args);
        });
        return new FrontendGpuDevice(backend);
    }

    private static Program program(BackendRenderPipeline.CreateInfo info) throws ShaderCompileException {
        var names = new HashMap<Integer, String>();
        var vertex = info.shaders().stream().map(BackendRenderPipeline.CreateInfo.Shader::module).filter(module -> module.type() == ShaderType.VERTEX).findFirst().orElseThrow();
        for (var input : vertex.reflect().inputs()) names.put(input.location(), input.name());
        var layouts = info.vertexBuffers().stream().map(buffer -> new Layout(buffer.stride(), info.attribBindings().stream()
            .filter(attribute -> attribute.bufferSlot() == buffer.bufferSlot()).collect(Collectors.toMap(attribute -> names.get(attribute.location()), attribute -> attribute.offset()))));
        var uniforms = new HashMap<Integer, String>();
        for (var uniform : info.uniforms()) uniforms.put(uniforms.size(), uniform.name());
        return new Program(info.name(), layouts.toArray(Layout[]::new), Map.copyOf(uniforms));
    }
}
