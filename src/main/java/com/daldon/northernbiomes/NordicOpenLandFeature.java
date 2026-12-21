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
        boolean plains=biome.is(NorthernBiomes.NORDIC_FROZEN_PLAINS);
        boolean snowyMeadow=biome.is(NorthernBiomes.FROSTED_NORDIC_MEADOW);
        boolean meadow=biome.is(NorthernBiomes.NORDIC_MEADOW)||snowyMeadow;
        boolean frozen=plains||biome.is(NorthernBiomes.FROZEN_NORDIC_TUNDRA)||snowyMeadow;
        boolean changed=false;
        int radius=meadow?5:3+random.nextInt(2);
        // Keep tundra mostly empty, with pockets of vegetation rather than continuous grass.
        for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
            double d=(dx*dx+dz*dz)/(double)(radius*radius);
            if(d>1||random.nextDouble()>(plains?.09:snowyMeadow?.47:meadow?.72:frozen?.13:.34)*(1-d*.4))continue;
            BlockPos p=LargeLandformFeature.plantingSurface(level,origin.offset(dx,0,dz));
            if(!LargeLandformFeature.sameChunk(origin,p)||!level.ensureCanWrite(p)||!level.getBiome(p).is(biome.unwrapKey().orElseThrow())||!level.isEmptyBlock(p))continue;
            var ground=level.getBlockState(p.below());
            if(!(ground.is(BlockTags.DIRT)||ground.is(Blocks.SNOW_BLOCK)))continue;
            BlockState plant=NorthernBiomes.GRASS.get().stateFor(level,p);
            int roll=random.nextInt(100);
            if(meadow&&!snowyMeadow&&roll<18){
                plant=(roll<6?Blocks.OXEYE_DAISY:roll<12?Blocks.CORNFLOWER:Blocks.AZURE_BLUET).defaultBlockState();
            }
            if(plant.canSurvive(level,p)){level.setBlock(p,plant,2);changed=true;}
        }
        // Distinct, persistent leaf bushes instead of isolated floating leaf blocks.
        if(!plains&&!meadow && random.nextInt(frozen?3:1)==0){
            int cx=origin.getX()+random.nextInt(7)-3,cz=origin.getZ()+random.nextInt(7)-3;
            BlockPos center=LargeLandformFeature.plantingSurface(level,new BlockPos(cx,0,cz));
            BlockState leaves=NorthernBiomes.LEAVES.get().defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
            int spread=1+random.nextInt(2);
            for(int dx=-spread;dx<=spread;dx++)for(int dz=-spread;dz<=spread;dz++){
                if(dx*dx+dz*dz>spread*spread||((dx!=0||dz!=0)&&random.nextInt(4)==0))continue;
                BlockPos p=LargeLandformFeature.plantingSurface(level,center.offset(dx,0,dz));
                if(!LargeLandformFeature.sameChunk(origin,p)||!level.ensureCanWrite(p)||!level.getBiome(p).is(biome.unwrapKey().orElseThrow())
                        ||Math.abs(p.getY()-center.getY())>1||(!level.isEmptyBlock(p)&&!level.getBlockState(p).is(NorthernBiomes.GRASS.get())))continue;
                var soil=level.getBlockState(p.below());
                if(!soil.is(BlockTags.DIRT)&&!soil.is(Blocks.SNOW_BLOCK))continue;
                level.setBlock(p,leaves,2);changed=true;
                if(dx==0&&dz==0&&random.nextInt(3)==0&&level.ensureCanWrite(p.above())&&level.isEmptyBlock(p.above()))
                    level.setBlock(p.above(),leaves,2);
            }
        }
        // Low boulders: much rarer in the meadow and never large stone pillars.
        if(!plains&&random.nextInt(meadow?180:frozen?6:60)==0){
            BlockPos p=LargeLandformFeature.plantingSurface(level,origin);
            var ground=level.getBlockState(p.below());
            if(level.ensureCanWrite(p)&&NorthernBiomes.openLand(level.getBiome(p))&&level.isEmptyBlock(p)
                    &&(ground.is(BlockTags.DIRT)||ground.is(Blocks.SNOW_BLOCK))){
                level.setBlock(p,(frozen?Blocks.STONE:Blocks.MOSSY_COBBLESTONE).defaultBlockState(),2);
                for(var dir:net.minecraft.core.Direction.Plane.HORIZONTAL){
                    BlockPos q=p.relative(dir);
                    if(random.nextBoolean()&&LargeLandformFeature.sameChunk(origin,q)&&level.ensureCanWrite(q)&&level.getBiome(q).is(biome.unwrapKey().orElseThrow())
                            &&level.isEmptyBlock(q)&&level.getBlockState(q.below()).isSolidRender(level,q.below()))
                        level.setBlock(q,Blocks.COBBLESTONE.defaultBlockState(),2);
                }
                changed=true;
            }
        }
        return changed;
    }
}
