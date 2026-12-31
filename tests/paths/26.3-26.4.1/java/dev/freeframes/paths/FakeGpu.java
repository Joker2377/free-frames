package dev.freeframes.paths;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.buffers.TransientMemory;
import com.mojang.renderpearl.api.commands.GpuFence;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.backend.api.CommandEncoderBackend;
import com.mojang.renderpearl.backend.api.RenderPassBackend;
import com.mojang.renderpearl.backend.common.BaseGpuBuffer;
import com.mojang.renderpearl.backend.common.BaseGpuTexture;
import com.mojang.renderpearl.backend.common.BaseGpuTextureView;
import com.mojang.renderpearl.util.TextureViewAndSampler;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.TreeMap;
import java.util.function.Supplier;

final class FakeGpu extends Recording {
    static class Buffer extends BaseGpuBuffer {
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

    static final class Texture extends BaseGpuTexture {
        boolean closed;
        Texture(int usage, String label, GpuFormat format, int w, int h, int d, int m) { super(usage, label, format, w, h, d, m); }
        @Override public void close() { closed = true; }
        @Override public boolean isClosed() { return closed; }
    }

    static final class View extends BaseGpuTextureView {
        boolean closed;
        View(GpuTexture texture, int base, int levels) { super(texture, base, levels); }
        @Override public void close() { closed = true; }
        @Override public boolean isClosed() { return closed; }
    }

    static final class Sampler implements GpuSampler {
        @Override public AddressMode getAddressModeU() { return AddressMode.REPEAT; }
        @Override public AddressMode getAddressModeV() { return AddressMode.REPEAT; }
        @Override public FilterMode getMinFilter() { return FilterMode.NEAREST; }
        @Override public FilterMode getMagFilter() { return FilterMode.NEAREST; }
        @Override public int getMaxAnisotropy() { return 1; }
        @Override public OptionalDouble getMaxLod() { return OptionalDouble.empty(); }
        @Override public boolean isClosed() { return false; }
        @Override public void close() {}
    }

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
        return Driver.device((method, args) -> switch (method.getName()) {
            case "createCommandEncoder" -> encoder;
            case "createSampler" -> new Sampler();
            case "createTexture" -> new Texture((int) args[1], String.valueOf(args[0]), (GpuFormat) args[2], (int) args[3], (int) args[4], (int) args[5], (int) args[6]);
            case "createTextureView" -> new View((GpuTexture) args[0], (int) args[1], (int) args[2]);
            case "createBuffer" -> args[2] instanceof ByteBuffer data ? buffer(args[0], (int) args[1], data, data.remaining()) : buffer(args[0], (int) args[1], null, (long) args[2]);
            case "isDebuggingEnabled" -> true;
            default -> null;
        }, program -> compiled.add(program.name()));
    }

    private RenderPassBackend pass(RenderPassDescriptor descriptor) {
        String label = descriptor.label().get();
        var program = new Program[1];
        var vertices = new GpuBufferSlice[2];
        var inputs = new TreeMap<String, Object>();
        var bones = new ByteBuffer[1];
        return proxy(RenderPassBackend.class, (self, method, args) -> {
            switch (method.getName()) {
                case "setPipeline" -> {
                    program[0] = (Program) args[0];
                    inputs.clear();
                    bones[0] = null;
                }
                case "setVertexBuffer" -> vertices[(int) args[0]] = (GpuBufferSlice) args[1];
                case "setIndexBuffer" -> open((GpuBuffer) args[0]);
                case "setUniform" -> {
                    String name = program[0].uniforms().get(args[0]);
                    if (args[1] instanceof TextureViewAndSampler texture) inputs.put(name, texture.view().texture().getLabel());
                    else if (name.equals(BONES)) bones[0] = read((GpuBufferSlice) args[1]);
                    else inputs.put(name, copy(read((GpuBufferSlice) args[1])));
                }
                case "drawIndexed" -> draw(label, program[0].name(), inputs, program[0].layouts(),
                    Arrays.stream(vertices).map(slice -> slice == null ? null : read(slice)).toArray(ByteBuffer[]::new), bones[0], (int) args[0], (int) args[1], (int) args[2], (int) args[3]);
                case "draw" -> draws.add(new Draw(label, program[0].name(), Map.copyOf(inputs), List.of()));
                case "pushDebugGroup", "popDebugGroup", "enableScissor", "disableScissor", "setViewport" -> { }
                default -> throw new UnsupportedOperationException(method.getName());
            }
            return null;
        });
    }
}
