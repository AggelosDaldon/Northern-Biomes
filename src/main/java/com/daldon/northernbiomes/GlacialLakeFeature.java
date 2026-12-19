package com.daldon.northernbiomes;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Permanent glacial shelves in existing waterways and shallow, fully frozen inland basins. */
public final class GlacialLakeFeature extends Feature<NoneFeatureConfiguration> {
    public GlacialLakeFeature(){super(NoneFeatureConfiguration.CODEC);}
    private static BlockPos top(WorldGenLevel level,int x,int z){
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,new BlockPos(x,0,z)).below();
    }
    private static boolean glacial(WorldGenLevel level,BlockPos p){
        return level.ensureCanWrite(p)&&level.getBiome(p.above()).is(NorthernBiomes.GLACIAL_LAKES);
    }
    private static boolean soil(BlockState state){
        return state.is(BlockTags.DIRT)||state.is(Blocks.SNOW_BLOCK)||state.is(Blocks.STONE)||state.is(Blocks.GRAVEL)||state.is(Blocks.SAND);
    }
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx){
        var level=ctx.level();var random=ctx.random();
        int x0=ctx.origin().getX()&~15,z0=ctx.origin().getZ()&~15;
        boolean changed=false;
        for(int x=x0;x<x0+16;x++)for(int z=z0;z<z0+16;z++){
            BlockPos p=top(level,x,z);
            if(!glacial(level,p)||!level.isEmptyBlock(p.above()))continue;
            BlockState old=level.getBlockState(p);
            if(old.is(Blocks.WATER)||old.is(Blocks.ICE)){
                // Seal the water surface without changing the existing bed or water level.
                double bands=Math.sin(x*.11+Math.sin(z*.09)*1.8)+Math.sin(z*.21);
                BlockState ice=(bands>1.55?Blocks.BLUE_ICE:bands>.25?Blocks.PACKED_ICE:Blocks.ICE).defaultBlockState();
                level.setBlock(p,ice,2); changed=true;
            }
        }
        if(random.nextInt(3)!=0)return changed;
        // A connected 15–25 block wide basin, entirely on natural shallow ground.
        // A solid ice core prevents water spilling into caves/cliffs or neighbors.
        for(int attempt=0;attempt<5;attempt++){
            int cx=x0+4+random.nextInt(8),cz=z0+4+random.nextInt(8);
            int rx=7+random.nextInt(6),rz=7+random.nextInt(6);
            if(basin(level,ctx,cx,cz,rx,rz))return true;
        }
        return changed;
    }
    private static boolean basin(WorldGenLevel level,FeaturePlaceContext<NoneFeatureConfiguration> ctx,int cx,int cz,int rx,int rz){
        List<BlockPos> cells=new ArrayList<>();int low=Integer.MAX_VALUE,high=Integer.MIN_VALUE;
        for(int dx=-rx;dx<=rx;dx++)for(int dz=-rz;dz<=rz;dz++){
            double d=dx*dx/(double)(rx*rx)+dz*dz/(double)(rz*rz);
            if(d>1+.07*Math.sin(dx*.7+dz*.4))continue;
            BlockPos p=top(level,cx+dx,cz+dz);
            if(!glacial(level,p)||!soil(level.getBlockState(p))||!level.isEmptyBlock(p.above()))return false;
            low=Math.min(low,p.getY()); high=Math.max(high,p.getY());
            if(high-low>3)return false;
            cells.add(p);
        }
        if(cells.size()<125||low<level.getMinBuildHeight()+5)return false;
        // Validate the entire footprint before touching terrain; do not remove cave walls,
        // vegetation, or generated structures even when they intersect the proposed basin.
        for(BlockPos p:cells){
            for(int y=low-1;y<=p.getY();y++){
                BlockPos q=new BlockPos(p.getX(),y,p.getZ());
                if(!level.ensureCanWrite(q)||!soil(level.getBlockState(q)))return false;
            }
            BlockPos bed=new BlockPos(p.getX(),low-2,p.getZ());
            if(!level.getBlockState(bed).isSolidRender(level,bed))return false;
        }
        for(BlockPos p:cells){
            double dx=(p.getX()-cx)/(double)rx,dz=(p.getZ()-cz)/(double)rz;
            double d=dx*dx+dz*dz;
            BlockPos cap=new BlockPos(p.getX(),low,p.getZ());
            for(int y=low+1;y<=p.getY();y++)level.setBlock(new BlockPos(p.getX(),y,p.getZ()),Blocks.AIR.defaultBlockState(),2);
            level.setBlock(cap.below(),Blocks.PACKED_ICE.defaultBlockState(),2);
            BlockState ice=(d>.72?Blocks.PACKED_ICE:d<.22&&ctx.random().nextInt(8)==0?Blocks.BLUE_ICE:Blocks.ICE).defaultBlockState();
            level.setBlock(cap,ice,2);
        }
        return true;
    }
}
