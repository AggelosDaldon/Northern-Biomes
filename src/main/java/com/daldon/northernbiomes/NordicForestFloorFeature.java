package com.daldon.northernbiomes;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Small broken-up patches of Nordic loam and needle-covered soil, leaving most clearings green. */
public final class NordicForestFloorFeature extends Feature<NoneFeatureConfiguration> {
    public NordicForestFloorFeature() { super(NoneFeatureConfiguration.CODEC); }
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        var level = ctx.level(); var random = ctx.random(); var origin = ctx.origin();
        int radius = 1 + random.nextInt(2); boolean changed = false;
        BlockState ground = random.nextInt(3) == 0 ? NorthernBiomes.NORDIC_LOAM.get().defaultBlockState() : NorthernBiomes.NEEDLE_SOIL.get().defaultBlockState();
        for (int x=-radius; x<=radius; x++) for (int z=-radius; z<=radius; z++) {
            if (x*x + z*z > radius*radius + random.nextInt(4) || random.nextInt(4)==0) continue;
            BlockPos pos = LargeLandformFeature.plantingSurface(level,origin.offset(x,0,z)).below();
            if (LargeLandformFeature.sameChunk(origin,pos)&&level.ensureCanWrite(pos) && (level.getBiome(pos).is(NorthernBiomes.NORDIC_TAIGA)||level.getBiome(pos).is(NorthernBiomes.GRAND_NORDIC_TAIGA)) && level.getBlockState(pos).is(Blocks.GRASS_BLOCK)) { level.setBlock(pos, ground, 2); changed=true; }
        }
        return changed;
    }
}
