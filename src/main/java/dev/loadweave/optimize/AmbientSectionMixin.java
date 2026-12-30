package dev.loadweave.optimize;

import dev.loadweave.AmbientSection;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerRO;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunkSection.class)
abstract class AmbientSectionMixin implements AmbientSection {
    @Shadow @Final private PalettedContainer<BlockState> states;
    @Shadow private PalettedContainerRO<Holder<Biome>> biomes;

    @Unique private boolean loadweave$known;
    @Unique private boolean loadweave$effects;
    @Unique private long[] loadweave$map;
    @Unique private PalettedContainerRO<Holder<Biome>> loadweave$knownBiomes;
    @Unique private boolean loadweave$ambientBiome;

    @Override
    public boolean loadweave$hasEffects() {
        if (!this.loadweave$known) {
            this.loadweave$effects = this.states.maybeHas(AmbientSection::hasEffect);
            this.loadweave$known = true;
        }
        return this.loadweave$effects;
    }

    @Override
    public boolean loadweave$hasEffect(int x, int y, int z) {
        int block = y << 8 | z << 4 | x;
        return this.loadweave$map == null || (this.loadweave$map[block >> 6] & 1L << block) != 0;
    }

    @Override
    public boolean loadweave$isMapped() {
        return this.loadweave$map != null;
    }

    @Override
    public void loadweave$mapEffects() {
        var map = new long[SectionPos.SECTION_BLOCK_COUNT / Long.SIZE];
        for (int block = 0; block < SectionPos.SECTION_BLOCK_COUNT; block++) {
            if (AmbientSection.hasEffect(this.states.get(block & 15, block >> 8, block >> 4 & 15))) map[block >> 6] |= 1L << block;
        }
        this.loadweave$map = map;
    }

    @Override
    public boolean loadweave$hasAmbientBiome() {
        if (this.loadweave$knownBiomes != this.biomes) {
            this.loadweave$ambientBiome = this.biomes.maybeHas(biome -> AmbientSection.hasAmbientParticles(biome.value()));
            this.loadweave$knownBiomes = this.biomes;
        }
        return this.loadweave$ambientBiome;
    }

    @Inject(method = "setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;",
        at = @At("RETURN"), require = 1)
    private void loadweave$update(int x, int y, int z, BlockState state, boolean checkThreading, CallbackInfoReturnable<BlockState> cir) {
        if (!this.loadweave$known) return;
        boolean effect = AmbientSection.hasEffect(state);
        this.loadweave$effects |= effect;
        if (this.loadweave$map == null) return;
        int block = y << 8 | z << 4 | x;
        if (effect) this.loadweave$map[block >> 6] |= 1L << block;
        else this.loadweave$map[block >> 6] &= ~(1L << block);
    }

    @Inject(method = {"read", "recalcBlockCounts"}, at = @At("RETURN"), require = 1)
    private void loadweave$forget(CallbackInfo ci) {
        this.loadweave$known = false;
        this.loadweave$map = null;
    }
}
