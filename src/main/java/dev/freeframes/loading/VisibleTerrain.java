package dev.freeframes.loading;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

final class VisibleTerrain {
    private static final int RANGE = 3 * SectionPos.SECTION_SIZE;
    private static final int COLUMNS = 5;
    private static final int ROWS = 3;
    private static final double STEEP = -0.25;

    private VisibleTerrain() {}

    static boolean drawn(Minecraft client) {
        var player = client.player;
        if (player == null) return false;
        Vec3 eye = player.getEyePosition();
        Vec3 forward = player.getViewVector(1);
        Vec3 up = player.getUpVector(1);
        Vec3 right = forward.cross(up);
        double tall = Math.tan(Math.toRadians(client.options.fov().get()) / 2);
        double wide = tall * client.getWindow().getWidth() / client.getWindow().getHeight();
        for (int column = 0; column < COLUMNS; column++) {
            for (int row = 0; row < ROWS; row++) {
                Vec3 direction = forward.add(right.scale(wide * acrossWindow(column, COLUMNS))).add(up.scale(tall * acrossWindow(row, ROWS)));
                if (!drawn(client, eye, direction.normalize())) return false;
            }
        }
        return true;
    }

    private static double acrossWindow(int index, int count) {
        return (2 * index + 1.0) / count - 1;
    }

    private static boolean drawn(Minecraft client, Vec3 eye, Vec3 direction) {
        int edge = (client.options.getEffectiveRenderDistance() - 1) * SectionPos.SECTION_SIZE;
        int range = Math.min(RANGE, edge);
        if (direction.y < STEEP) range = (int) Math.min(edge / Math.hypot(direction.x, direction.z), (client.level.getMinY() - eye.y) / direction.y);
        Level level = client.level;
        var hit = level.clip(new ClipContext(eye, eye.add(direction.scale(range)), ClipContext.Block.VISUAL, ClipContext.Fluid.ANY,
            CollisionContext.empty()));
        double distance = hit.getLocation().distanceTo(eye);
        for (int step = 0; step <= distance; step += SectionPos.SECTION_SIZE) {
            if (!arrived(level, BlockPos.containing(eye.add(direction.scale(step))))) return false;
        }
        return arrived(level, hit.getBlockPos()) && (hit.getType() == HitResult.Type.MISS || Sections.built(client, hit.getBlockPos()));
    }

    private static boolean arrived(Level level, BlockPos pos) {
        return level.getChunkSource().hasChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
    }
}
