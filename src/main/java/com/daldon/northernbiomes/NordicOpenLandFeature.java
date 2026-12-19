package com.daldon.northernbiomes;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Grass, low scrub and scattered erratics for open northern terrain. */
public final class NordicOpenLandFeature extends Feature<NoneFeatureConfiguration> {
    public NordicOpenLandFeature(){super(NoneFeatureConfiguration.CODEC);}
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx){
        var level=ctx.level();var random=ctx.random();var origin=ctx.origin();
        var biome=level.getBiome(origin);
        if(!NorthernBiomes.openLand(biome))return false;
        boolean meadow=biome.is(NorthernBiomes.NORDIC_MEADOW);
        boolean frozen=biome.is(NorthernBiomes.FROZEN_NORDIC_TUNDRA);
        boolean changed=false;
        int radius=meadow?5:3+random.nextInt(2);
        // Keep tundra mostly empty, with pockets of vegetation rather than continuous grass.
        for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
            double d=(dx*dx+dz*dz)/(double)(radius*radius);
            if(d>1||random.nextDouble()>(meadow?.72:frozen?.13:.34)*(1-d*.4))continue;
            BlockPos p=level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,origin.offset(dx,0,dz));
            if(!level.ensureCanWrite(p)||!level.getBiome(p).is(biome.unwrapKey().orElseThrow())||!level.isEmptyBlock(p))continue;
            var ground=level.getBlockState(p.below());
            if(!(ground.is(BlockTags.DIRT)||ground.is(Blocks.SNOW_BLOCK)))continue;
            BlockState plant=NorthernBiomes.GRASS.get().defaultBlockState();
            int roll=random.nextInt(100);
            if(meadow&&roll<18){
                plant=(roll<6?Blocks.OXEYE_DAISY:roll<12?Blocks.CORNFLOWER:Blocks.AZURE_BLUET).defaultBlockState();
            }else if(!meadow&&!frozen&&roll<13){
                plant=NorthernBiomes.LEAVES.get().defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
            }
            if(plant.canSurvive(level,p)){level.setBlock(p,plant,2);changed=true;}
        }
        // Low boulders: much rarer in the meadow and never large stone pillars.
        if(random.nextInt(meadow?18:6)==0){
            BlockPos p=level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,origin);
            var ground=level.getBlockState(p.below());
            if(level.ensureCanWrite(p)&&NorthernBiomes.openLand(level.getBiome(p))&&level.isEmptyBlock(p)
                    &&(ground.is(BlockTags.DIRT)||ground.is(Blocks.SNOW_BLOCK))){
                level.setBlock(p,(frozen?Blocks.STONE:Blocks.MOSSY_COBBLESTONE).defaultBlockState(),2);
                for(var dir:net.minecraft.core.Direction.Plane.HORIZONTAL){
                    BlockPos q=p.relative(dir);
                    if(random.nextBoolean()&&level.ensureCanWrite(q)&&level.getBiome(q).is(biome.unwrapKey().orElseThrow())
                            &&level.isEmptyBlock(q)&&level.getBlockState(q.below()).isSolidRender(level,q.below()))
                        level.setBlock(q,Blocks.COBBLESTONE.defaultBlockState(),2);
                }
                changed=true;
            }
        }
        return changed;
    }
}
