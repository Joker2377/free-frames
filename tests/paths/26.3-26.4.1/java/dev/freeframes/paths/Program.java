package dev.freeframes.paths;

import com.mojang.renderpearl.backend.api.BackendRenderPipeline;
import java.util.Map;

record Program(String name, Layout[] layouts, Map<Integer, String> uniforms) implements BackendRenderPipeline {
    @Override
    public boolean isClosed() {
        return false;
    }

    @Override
    public void close() {}
}
