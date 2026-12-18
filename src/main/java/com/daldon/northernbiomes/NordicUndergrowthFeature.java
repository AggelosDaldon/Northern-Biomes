package com.daldon.northernbiomes;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Organic patches of short evergreen shrubs, native grasses and occasional taller ferns. */
public final class NordicUndergrowthFeature extends Feature<NoneFeatureConfiguration>{
    public NordicUndergrowthFeature(){super(NoneFeatureConfiguration.CODEC);}
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx){
        var level=ctx.level();var random=ctx.random();var origin=ctx.origin();
        int radius=3+random.nextInt(4);boolean shrubPatch=random.nextInt(4)==0,changed=false;
        for(int x=-radius;x<=radius;x++)for(int z=-radius;z<=radius;z++){
            double d=Math.sqrt(x*x+z*z)/(double)radius;
            if(d>1.0||random.nextDouble()>(shrubPatch?.22:.48)*(1.12-d*.62))continue;
            BlockPos p=level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,origin.offset(x,0,z));
            if(!level.ensureCanWrite(p)||!level.getFluidState(p).isEmpty())continue;
            BlockState at=level.getBlockState(p);
            if(!at.isAir()&&!at.is(Blocks.GRASS)&&!at.is(Blocks.FERN))continue;
            int roll=random.nextInt(100);
            BlockState plant=shrubPatch&&roll<66?NorthernBiomes.SHRUB.get().defaultBlockState():roll<78?NorthernBiomes.GRASS.get().defaultBlockState():roll<92?Blocks.FERN.defaultBlockState():Blocks.TALL_GRASS.defaultBlockState();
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
