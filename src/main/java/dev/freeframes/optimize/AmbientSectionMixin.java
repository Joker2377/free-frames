package dev.freeframes.optimize;

import dev.freeframes.AmbientSection;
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

    @Unique private boolean freeframes$known;
    @Unique private boolean freeframes$effects;
    @Unique private long[] freeframes$map;
    @Unique private PalettedContainerRO<Holder<Biome>> freeframes$knownBiomes;
    @Unique private boolean freeframes$ambientBiome;

    @Override
    public boolean freeframes$hasEffects() {
        if (!this.freeframes$known) {
            this.freeframes$effects = this.states.maybeHas(AmbientSection::hasEffect);
            this.freeframes$known = true;
        }
        return this.freeframes$effects;
    }

    @Override
    public boolean freeframes$hasEffect(int x, int y, int z) {
        int block = y << 8 | z << 4 | x;
        return this.freeframes$map == null || (this.freeframes$map[block >> 6] & 1L << block) != 0;
    }

    @Override
    public boolean freeframes$isMapped() {
        return this.freeframes$map != null;
    }

    @Override
    public void freeframes$mapEffects() {
        var map = new long[SectionPos.SECTION_BLOCK_COUNT / Long.SIZE];
        for (int block = 0; block < SectionPos.SECTION_BLOCK_COUNT; block++) {
            if (AmbientSection.hasEffect(this.states.get(block & 15, block >> 8, block >> 4 & 15))) map[block >> 6] |= 1L << block;
        }
        this.freeframes$map = map;
    }

    @Override
    public boolean freeframes$hasAmbientBiome() {
        if (this.freeframes$knownBiomes != this.biomes) {
            this.freeframes$ambientBiome = this.biomes.maybeHas(biome -> AmbientSection.hasAmbientParticles(biome.value()));
            this.freeframes$knownBiomes = this.biomes;
        }
        return this.freeframes$ambientBiome;
    }

    @Inject(method = "setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;",
        at = @At("RETURN"), require = 1)
    private void freeframes$update(int x, int y, int z, BlockState state, boolean checkThreading, CallbackInfoReturnable<BlockState> cir) {
        if (!this.freeframes$known) return;
        boolean effect = AmbientSection.hasEffect(state);
        this.freeframes$effects |= effect;
        if (this.freeframes$map == null) return;
        int block = y << 8 | z << 4 | x;
        if (effect) this.freeframes$map[block >> 6] |= 1L << block;
        else this.freeframes$map[block >> 6] &= ~(1L << block);
    }

    @Inject(method = {"read", "recalcBlockCounts"}, at = @At("RETURN"), require = 1)
    private void freeframes$forget(CallbackInfo ci) {
        this.freeframes$known = false;
        this.freeframes$map = null;
    }
}
