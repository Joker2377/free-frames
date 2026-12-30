package dev.loadweave;

import dev.loadweave.optimize.AttributeLayersAccess;
import dev.loadweave.optimize.AttributeSystemAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.attribute.EnvironmentAttributeLayer;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;

public final class AmbientArea {
    private static final int REACH = 32;
    private static final int BLUR = 2;
    private static final int SIZE = SectionPos.blockToSectionCoord(2 * (REACH + BLUR)) + 2;

    private static final int MAPPED_PER_TICK = 2;

    private final AmbientSection[] sections = new AmbientSection[SIZE * SIZE * SIZE];
    private Object knownAttributes;
    private boolean extraLayers;
    private boolean everywhere;
    private int minX, minY, minZ;

    public boolean scan(Level level, int x, int y, int z) {
        minX = SectionPos.blockToSectionCoord(x - REACH - BLUR);
        minY = SectionPos.blockToSectionCoord(y - REACH - BLUR);
        minZ = SectionPos.blockToSectionCoord(z - REACH - BLUR);
        if (knownAttributes != level.environmentAttributes()) {
            knownAttributes = level.environmentAttributes();
            extraLayers = hasExtraLayers(level);
        }
        everywhere = extraLayers || !level.environmentAttributes().getDimensionValue(EnvironmentAttributes.AMBIENT_PARTICLES).isEmpty();
        boolean any = false;
        int budget = MAPPED_PER_TICK;
        for (int cx = 0; cx < SIZE; cx++) {
            for (int cz = 0; cz < SIZE; cz++) {
                var chunk = level.getChunkSource().getChunk(minX + cx, minZ + cz, ChunkStatus.FULL, false);
                for (int cy = 0; cy < SIZE; cy++) {
                    AmbientSection found = null;
                    if (chunk instanceof LevelChunk) {
                        int index = level.getSectionIndexFromSectionY(minY + cy);
                        var column = chunk.getSections();
                        everywhere |= ((AmbientSection) column[Math.clamp(index, 0, column.length - 1)]).loadweave$hasAmbientBiome();
                        if (index >= 0 && index < column.length && ((AmbientSection) column[index]).loadweave$hasEffects()) {
                            found = (AmbientSection) column[index];
                            if (!found.loadweave$isMapped() && budget-- > 0) found.loadweave$mapEffects();
                        }
                    }
                    sections[index(cx, cy, cz)] = found;
                    any |= found != null;
                }
            }
        }
        return any || everywhere;
    }

    private static boolean hasExtraLayers(Level level) {
        var sampler = ((AttributeSystemAccess) level.environmentAttributes()).loadweave$samplers().get(EnvironmentAttributes.AMBIENT_PARTICLES);
        if (sampler == null) return false;
        long positional = ((AttributeLayersAccess) sampler).loadweave$layers().stream().filter(EnvironmentAttributeLayer.Positional.class::isInstance).count();
        boolean biomes = level.registryAccess().lookupOrThrow(Registries.BIOME).listElements().anyMatch(biome -> AmbientSection.hasAmbientParticles(biome.value()));
        return positional > (biomes ? 1 : 0);
    }

    public boolean hasEffect(int x, int y, int z) {
        if (everywhere) return true;
        int cx = SectionPos.blockToSectionCoord(x) - minX, cy = SectionPos.blockToSectionCoord(y) - minY, cz = SectionPos.blockToSectionCoord(z) - minZ;
        if ((cx | cy | cz) < 0 || cx >= SIZE || cy >= SIZE || cz >= SIZE) return true;
        var section = sections[index(cx, cy, cz)];
        return section != null && section.loadweave$hasEffect(SectionPos.sectionRelative(x), SectionPos.sectionRelative(y), SectionPos.sectionRelative(z));
    }

    private static int index(int x, int y, int z) {
        return (x * SIZE + z) * SIZE + y;
    }
}
