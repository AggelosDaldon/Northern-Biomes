package com.daldon.northernbiomes;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Leafless conifers with the same slender 12–18 block silhouette as Nordic Taiga. */
public final class BareNordicTreeFeature extends Feature<NoneFeatureConfiguration> {
    public BareNordicTreeFeature(){ super(NoneFeatureConfiguration.CODEC); }
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx){
        var level=ctx.level(); var random=ctx.random(); BlockPos base=ctx.origin();
        var soil=level.getBlockState(base.below());
        if(LargeLandformFeature.withinMountain(ctx,base.getX(),base.getZ())||!level.getBiome(base).is(NorthernBiomes.DEEP_FROZEN_TAIGA)
                || !(soil.is(Blocks.SNOW_BLOCK)||soil.is(BlockTags.DIRT)))return false;
        int height=12+random.nextInt(7);
        if(base.getY()+height+1>=level.getMaxBuildHeight())return false;
        Map<BlockPos,Direction.Axis> logs=new LinkedHashMap<>();
        for(int y=0;y<height;y++)logs.put(base.above(y),Direction.Axis.Y);
        Direction[] dirs={Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST};
        int phase=random.nextInt(4);
        for(int y=3+random.nextInt(2),whorl=0;y<height-2;y+=3+random.nextInt(2),whorl++){
            int arms=1+random.nextInt(3);
            int reach=y<height/2?2+random.nextInt(2):1+random.nextInt(2);
            for(int arm=0;arm<arms;arm++){
                Direction dir=dirs[(phase+whorl+arm+(arm==2?1:0))%4];
                BlockPos p=base.above(y);
                int len=Math.max(1,reach-random.nextInt(2));
                for(int i=1;i<=len;i++){
                    p=p.relative(dir); logs.putIfAbsent(p,dir.getAxis());
                    if(i==len && random.nextInt(3)==0 && y<height-4)
                        logs.putIfAbsent(p.above(),Direction.Axis.Y);
                }
                if(len>=3&&random.nextBoolean()){
                    Direction fork=random.nextBoolean()?dir.getClockWise():dir.getCounterClockWise();
                    logs.putIfAbsent(p.relative(fork),fork.getAxis());
                }
            }
        }
        for(BlockPos p:logs.keySet()){
            var state=level.getBlockState(p);
            if(!level.ensureCanWrite(p)||!state.getFluidState().isEmpty()
                    ||!(state.isAir()||state.is(Blocks.SNOW)||state.canBeReplaced()))return false;
        }
        var wood=NorthernBiomes.LOG.get().defaultBlockState();
        var bark=NorthernBiomes.WOOD.get().defaultBlockState();
        logs.forEach((p,axis)->{
            boolean exposed=false;
            for(Direction dir:Direction.values()){
                if(dir.getAxis()==axis&&!logs.containsKey(p.relative(dir))&&level.getBlockState(p.relative(dir)).isAir()){exposed=true;break;}
            }
            level.setBlock(p,(exposed?bark:wood).setValue(RotatedPillarBlock.AXIS,axis),2);
        });
        return true;
    }
}
