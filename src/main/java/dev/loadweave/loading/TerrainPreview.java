package dev.loadweave.loading;

import net.minecraft.client.Minecraft;

public interface TerrainPreview {
    boolean loadweave$playerSectionBuilt();

    default boolean loadweave$canShow(Minecraft client) {
        var player = client.player;
        return loadweave$playerSectionBuilt() && player != null && client.level != null && player.level() == client.level
            && client.getCameraEntity() == player && client.isGameLoadFinished();
    }
}
