package dev.freeframes.paths;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.GpuFence;
import com.mojang.blaze3d.pipeline.CompiledRenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.preprocessor.GlslPreprocessor;
import com.mojang.blaze3d.shaders.ShaderSource;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.blaze3d.systems.CommandEncoderBackend;
import com.mojang.blaze3d.systems.DeviceFeatures;
import com.mojang.blaze3d.systems.DeviceInfo;
import com.mojang.blaze3d.systems.DeviceLimits;
import com.mojang.blaze3d.systems.DeviceType;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.GpuDeviceBackend;
import com.mojang.blaze3d.systems.HintsAndWorkarounds;
import com.mojang.blaze3d.systems.RenderPassBackend;
import com.mojang.blaze3d.systems.RenderPassDescriptor;
import com.mojang.blaze3d.systems.TransientMemory;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import com.mojang.blaze3d.vulkan.glsl.GlslCompiler;
import com.mojang.blaze3d.vulkan.glsl.ShaderCompileException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;
import java.util.stream.Collectors;

final class FakeGpu extends Recording {
    static class Buffer extends GpuBuffer {
        final String label;
        private final ByteBuffer data;
        private boolean closed;
        Buffer(String label, int usage, long size) {
            super(usage, size);
            this.label = label;
            data = ByteBuffer.allocateDirect((int) size).order(ByteOrder.nativeOrder());
        }
        @Override public boolean isClosed() { return closed; }
        @Override public void close() { closed = true; }
        @Override public GpuBufferSlice.MappedView map(long offset, long length, boolean read, boolean write) {
            open(this);
            return new GpuBufferSlice.MappedView(slice(offset, length), data.slice((int) offset, (int) length).order(ByteOrder.nativeOrder()), () -> {});
        }
    }

    static final class Transient extends Buffer {
        Transient(int usage, long size) { super("transient", usage, size); }
        GpuBufferSlice whole() { return new GpuBufferSlice(this, 0, size()); }
        GpuBufferSlice.MappedView mapped() { return new GpuBufferSlice.MappedView(whole(), read(whole()), () -> {}); }
        @Override public GpuBufferSlice slice() { throw new IllegalStateException("transient buffer sliced"); }
        @Override public GpuBufferSlice slice(long offset, long length) { throw new IllegalStateException("transient buffer sliced"); }
        @Override public GpuBufferSlice.MappedView map(long offset, long length, boolean read, boolean write) { throw new IllegalStateException("transient buffer mapped"); }
    }

    static final class Texture extends GpuTexture {
        boolean closed;
        Texture(int usage, String label, GpuFormat format, int w, int h, int d, int m) { super(usage, label, format, w, h, d, m); }
        @Override public void close() { closed = true; }
        @Override public boolean isClosed() { return closed; }
    }

    static final class View extends GpuTextureView {
        boolean closed;
        View(GpuTexture texture, int base, int levels) { super(texture, base, levels); }
        @Override public void close() { closed = true; }
        @Override public boolean isClosed() { return closed; }
    }

    static final class Sampler extends GpuSampler {
        @Override public AddressMode getAddressModeU() { return AddressMode.REPEAT; }
        @Override public AddressMode getAddressModeV() { return AddressMode.REPEAT; }
        @Override public FilterMode getMinFilter() { return FilterMode.NEAREST; }
        @Override public FilterMode getMagFilter() { return FilterMode.NEAREST; }
        @Override public int getMaxAnisotropy() { return 1; }
        @Override public OptionalDouble getMaxLod() { return OptionalDouble.empty(); }
        @Override public void close() {}
    }

    private final GlslCompiler compiler = new GlslCompiler();

    private static ByteBuffer read(GpuBufferSlice slice) {
        open(slice.buffer());
        return ((Buffer) slice.buffer()).data.slice((int) slice.offset(), (int) slice.length()).order(ByteOrder.nativeOrder());
    }

    private static void open(GpuBuffer buffer) {
        if (buffer.isClosed()) throw new IllegalStateException("closed buffer used: " + ((Buffer) buffer).label);
    }

    private Buffer buffer(Object label, int usage, ByteBuffer from, long size) {
        var made = new Buffer(String.valueOf(label instanceof Supplier<?> s ? s.get() : label), usage, size);
        if (from != null) made.data.put(0, from, from.position(), from.remaining());
        made(made.label, made::isClosed);
        return made;
    }

    private static int total(List<ByteBuffer> parts) { return parts.stream().mapToInt(ByteBuffer::remaining).sum(); }

    private GpuBufferSlice joined(List<ByteBuffer> parts, int usage) {
        var all = new Transient(usage, Math.max(1, total(parts)));
        int at = 0;
        for (var part : parts) { ((Buffer) all).data.put(at, part, part.position(), part.remaining()); at += part.remaining(); }
        return all.whole();
    }

    @SuppressWarnings("unchecked")
    GpuDevice device() {
        var memory = proxy(TransientMemory.class, (self, method, args) -> switch (method.getName()) {
            case "uploadGpu", "uploadStaging" -> method.isDefault() ? null : joined((List<ByteBuffer>) args[0], (int) args[2]);
            case "multiUploadGpu", "multiUploadStaging" -> ((List<ByteBuffer>) args[0]).stream().map(b -> joined(List.of(b), (int) args[2])).toList();
            case "allocateCpu" -> method.isDefault() ? null : ByteBuffer.allocateDirect((int) (long) args[0]).order(ByteOrder.nativeOrder());
            case "allocateGpu" -> method.isDefault() ? null : new Transient((int) args[2], (long) args[0]).whole();
            case "allocateGpuMapped", "allocateStaging" -> method.isDefault() ? null : new Transient((int) args[2], (long) args[0]).mapped();
            default -> null;
        });
        var encoder = proxy(CommandEncoderBackend.class, (self, method, args) -> switch (method.getName()) {
            case "transientMemory" -> memory;
            case "createFence" -> proxy(GpuFence.class, (s, m, a) -> m.getName().equals("awaitCompletion") ? true : null);
            case "createRenderPass" -> pass((RenderPassDescriptor) args[0]);
            case "writeToBuffer" -> {
                var to = (GpuBufferSlice) args[0]; var from = (ByteBuffer) args[1];
                open(to.buffer());
                ((Buffer) to.buffer()).data.put((int) to.offset(), from, from.position(), from.remaining());
                yield null;
            }
            case "copyToBuffer" -> {
                var from = (GpuBufferSlice) args[0]; var to = (GpuBufferSlice) args[1];
                open(from.buffer()); open(to.buffer());
                ((Buffer) to.buffer()).data.put((int) to.offset(), ((Buffer) from.buffer()).data, (int) from.offset(), (int) from.length());
                yield null;
            }
            default -> null;
        });
        var info = new DeviceInfo("fake", "fake", "fake", true, "Fake", 1, new DeviceLimits(1, 16, 16384, 1L << 30, 1024, 8),
            new DeviceFeatures(true, true, true, true, true, true, true), Set.of(), new HintsAndWorkarounds(false, false), DeviceType.CPU);
        var backend = proxy(GpuDeviceBackend.class, (self, method, args) -> switch (method.getName()) {
            case "createCommandEncoder" -> encoder;
            case "createSampler" -> new Sampler();
            case "createTexture" -> new Texture((int) args[1], String.valueOf(args[0] instanceof Supplier<?> s ? s.get() : args[0]), (GpuFormat) args[2], (int) args[3], (int) args[4], (int) args[5], (int) args[6]);
            case "createTextureView" -> args.length == 1 ? new View((GpuTexture) args[0], 0, ((GpuTexture) args[0]).getMipLevels()) : new View((GpuTexture) args[0], (int) args[1], (int) args[2]);
            case "createBuffer" -> args[2] instanceof ByteBuffer data ? buffer(args[0], (int) args[1], data, data.remaining()) : buffer(args[0], (int) args[1], null, (long) args[2]);
            case "precompilePipeline" -> {
                boolean valid = compile((RenderPipeline) args[0], (ShaderSource) args[1]);
                yield (CompiledRenderPipeline) () -> valid;
            }
            case "getDeviceInfo" -> info;
            default -> null;
        });
        return new GpuDevice(backend, () -> {});
    }

    private boolean compile(RenderPipeline pipeline, ShaderSource sources) {
        if (sources == null) return true;
        String name = pipeline.getLocation().toString();
        try {
            for (var type : ShaderType.values()) {
                var id = type == ShaderType.VERTEX ? pipeline.getVertexShader() : pipeline.getFragmentShader();
                String code = GlslPreprocessor.injectDefines(sources.get(id, type), pipeline.getShaderDefines());
                compiler.createIntermediary(id.toString(), code, type).close();
            }
            compiled.add(name);
            return true;
        } catch (ShaderCompileException failure) {
            broken.add(name + " " + failure.getMessage());
            return false;
        }
    }

    private RenderPassBackend pass(RenderPassDescriptor descriptor) {
        String label = descriptor.label().get();
        var pipeline = new RenderPipeline[1];
        var vertices = new GpuBufferSlice[2];
        var inputs = new TreeMap<String, Object>();
        var bones = new ByteBuffer[1];
        return proxy(RenderPassBackend.class, (self, method, args) -> {
            switch (method.getName()) {
                case "setPipeline" -> {
                    pipeline[0] = (RenderPipeline) args[0];
                    inputs.clear();
                }
                case "setVertexBuffer" -> vertices[(int) args[0]] = (GpuBufferSlice) args[1];
                case "setIndexBuffer" -> open((GpuBuffer) args[0]);
                case "bindTexture" -> inputs.put((String) args[0], ((GpuTextureView) args[1]).texture().getLabel());
                case "setUniform" -> {
                    var bytes = read(args[1] instanceof GpuBuffer buffer ? buffer.slice() : (GpuBufferSlice) args[1]);
                    if (args[0].equals(BONES)) bones[0] = bytes;
                    else if (args[0].equals("DynamicTransforms")) inputs.put("DynamicTransforms", copy(bytes));
                }
                case "drawIndexed" -> {
                    var layouts = Arrays.stream(pipeline[0].getVertexFormatBindings()).map(FakeGpu::layout).toArray(Layout[]::new);
                    draw(label, pipeline[0].getLocation().toString(), inputs, layouts, Arrays.stream(vertices).map(slice -> slice == null ? null : read(slice)).toArray(ByteBuffer[]::new),
                        bones[0], (int) args[0], (int) args[1], (int) args[2], (int) args[3]);
                }
                case "draw" -> draws.add(new Draw(label, pipeline[0].getLocation().toString(), Map.copyOf(inputs), List.of()));
                case "multiDrawIndexed", "drawMultipleIndexed", "multiDraw", "drawIndirect", "drawIndexedIndirect" -> throw new UnsupportedOperationException(method.getName());
                default -> { }
            }
            return null;
        });
    }

    private static Layout layout(VertexFormat format) {
        return format == null ? null : new Layout(format.getVertexSize(), format.getElements().stream().collect(Collectors.toMap(VertexFormatElement::name, VertexFormatElement::offset)));
    }
}
