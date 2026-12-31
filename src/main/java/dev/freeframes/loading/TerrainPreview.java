package dev.freeframes.loading;

import net.minecraft.client.Minecraft;

public interface TerrainPreview {
    boolean freeframes$playerSectionBuilt();

    default boolean freeframes$canShow(Minecraft client) {
        var player = client.player;
        return freeframes$playerSectionBuilt() && player != null && client.level != null && player.level() == client.level
            && client.getCameraEntity() == player && client.isGameLoadFinished();
    }
}
