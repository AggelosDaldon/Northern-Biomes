package com.daldon.northernbiomes;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Organic patches of short evergreen shrubs, native grasses and occasional taller ferns. */
public final class NordicUndergrowthFeature extends Feature<NoneFeatureConfiguration>{
    private static boolean ground(BlockState state){return state.is(net.minecraft.tags.BlockTags.DIRT)||state.is(Blocks.SNOW_BLOCK);}
    public NordicUndergrowthFeature(){super(NoneFeatureConfiguration.CODEC);}
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx){
        var level=ctx.level();var random=ctx.random();var origin=ctx.origin();
        int radius=3+random.nextInt(4);boolean shrubPatch=random.nextInt(4)==0,changed=false;
        for(int x=-radius;x<=radius;x++)for(int z=-radius;z<=radius;z++){
            double d=Math.sqrt(x*x+z*z)/(double)radius;
            if(d>1.0||random.nextDouble()>(shrubPatch?.22:.48)*(1.12-d*.62))continue;
            BlockPos p=LargeLandformFeature.plantingSurface(level,origin.offset(x,0,z));
            if(!LargeLandformFeature.sameChunk(origin,p)||!level.ensureCanWrite(p)||!level.getFluidState(p).isEmpty())continue;
            if(NorthernBiomes.barren(level.getBiome(p))||NorthernBiomes.openLand(level.getBiome(p)))continue;
            boolean frost=NorthernBiomes.frosted(level.getBiome(p));
            if(frost&&random.nextInt(3)!=0)continue;
            BlockState at=level.getBlockState(p);
            if(!at.isAir()&&!at.is(Blocks.GRASS)&&!at.is(Blocks.FERN))continue;
            int roll=random.nextInt(100);
            if(shrubPatch && roll<45){
                // Irregular one/two-block-high bushes made of real leaves; never decay without a trunk.
                if(!ground(level.getBlockState(p.below())))continue;
                BlockState leaf=NorthernBiomes.LEAVES.get().defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
                level.setBlock(p,leaf,2);changed=true;
                for(var dir:net.minecraft.core.Direction.Plane.HORIZONTAL){
                    if(random.nextInt(3)!=0)continue;
                    BlockPos q=p.relative(dir);
                    if(LargeLandformFeature.sameChunk(origin,q)&&level.ensureCanWrite(q)&&!NorthernBiomes.barren(level.getBiome(q))&&!NorthernBiomes.openLand(level.getBiome(q))&&ground(level.getBlockState(q.below()))&&level.getBlockState(q).canBeReplaced()&&level.getFluidState(q).isEmpty())level.setBlock(q,leaf,2);
                }
                if(random.nextInt(5)==0&&level.ensureCanWrite(p.above())&&level.isEmptyBlock(p.above()))level.setBlock(p.above(),leaf,2);
                continue;
            }
            BlockState plant=frost||roll<78?NorthernBiomes.GRASS.get().stateFor(level,p):roll<92?Blocks.FERN.defaultBlockState():Blocks.TALL_GRASS.defaultBlockState();
            if(!plant.canSurvive(level,p))continue;
            if(plant.is(Blocks.TALL_GRASS)){
                if(!level.ensureCanWrite(p.above())||!level.isEmptyBlock(p.above()))continue;
                DoublePlantBlock.placeAt(level,plant,p,2);
            }else level.setBlock(p,plant,2);
            changed=true;
        }
        return changed;
    }
}
