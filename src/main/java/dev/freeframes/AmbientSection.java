package dev.freeframes;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public interface AmbientSection {
    boolean freeframes$hasEffects();

    boolean freeframes$hasEffect(int x, int y, int z);

    boolean freeframes$isMapped();

    void freeframes$mapEffects();

    boolean freeframes$hasAmbientBiome();

    ClassValue<Boolean> ANIMATED = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            try {
                return type.getMethod("animateTick", BlockState.class, Level.class, BlockPos.class, RandomSource.class).getDeclaringClass() != Block.class;
            } catch (NoSuchMethodException | LinkageError ex) {
                return true;
            }
        }
    };

    static boolean hasEffect(BlockState state) {
        return !state.getFluidState().isEmpty() || ANIMATED.get(state.getBlock().getClass());
    }

    static boolean hasAmbientParticles(Biome biome) {
        return biome.getAttributes().keySet().contains(EnvironmentAttributes.AMBIENT_PARTICLES);
    }
}
