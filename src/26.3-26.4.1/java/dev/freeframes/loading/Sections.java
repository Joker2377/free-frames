package dev.freeframes.loading;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

final class Sections {
    private Sections() {}

    static boolean built(Minecraft client, BlockPos pos) {
        return client.levelRenderer.isSectionCompiledAndVisible(pos, 0);
    }
}
