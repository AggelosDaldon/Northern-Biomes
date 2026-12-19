package com.daldon.northernbiomes;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.util.RandomSource;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Decoration-only winter floor: works with the active Overworld terrain generator.
 * Never writes outside the current chunk or either frosted biome, and never excavates
 * existing fluids, structures, caves, trunks, or stone outcrops to make a pond. */
public final class FrostedLandscapeFeature extends Feature<NoneFeatureConfiguration> {
    private final boolean drifts;
    public FrostedLandscapeFeature(boolean drifts) {
        super(NoneFeatureConfiguration.CODEC);
        this.drifts=drifts;
    }
    private static BlockPos ground(WorldGenLevel level,int x,int z) {
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,new BlockPos(x,0,z)).below();
    }
    private static boolean frost(WorldGenLevel level,BlockPos p) {
        return level.ensureCanWrite(p) && NorthernBiomes.frosted(level.getBiome(p.above()));
    }
    private static boolean dirt(BlockState s){return s.is(BlockTags.DIRT);}
    private static boolean solidSoil(BlockState s){return s.is(Blocks.SNOW_BLOCK)||dirt(s);}
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx){
        WorldGenLevel level=ctx.level();RandomSource random=ctx.random();
        int minX=ctx.origin().getX() & ~15,minZ=ctx.origin().getZ() & ~15;
        if(drifts)return snowDrifts(level,random,minX,minZ);
        boolean changed=false;
        for(int x=minX;x<minX+16;x++)for(int z=minZ;z<minZ+16;z++){
            BlockPos p=ground(level,x,z);
            if(!frost(level,p)||!dirt(level.getBlockState(p))||!level.getFluidState(p.above()).isEmpty())continue;
            // Keep the underlying subsoil and topography; only the exposed dirt cap becomes snow.
            level.setBlock(p,Blocks.SNOW_BLOCK.defaultBlockState(),2);changed=true;
        }
        // Rare, small, flat-surface ice ponds. Trying a few candidate centers prevents
        // a single rock or slope from suppressing all ponds in an otherwise flat chunk.
        if(random.nextInt(3)==0){
            for(int i=0;i<12;i++){
                int x=minX+5+random.nextInt(6),z=minZ+5+random.nextInt(6);
                if(!level.getBiome(ground(level,x,z).above()).is(NorthernBiomes.GLACIAL_LAKES)&&frozenPond(level,random,x,z)){changed=true;break;}
            }
        }
        if(random.nextInt(3)==0) {
            int cx=minX+4+random.nextInt(8),cz=minZ+4+random.nextInt(8);
            for(int dx=-3;dx<=3;dx++)for(int dz=-3;dz<=3;dz++){
                if(dx*dx+dz*dz>7+random.nextInt(4))continue;
                BlockPos p=ground(level,cx+dx,cz+dz);
                if(frost(level,p)&&level.getBiome(p.above()).is(NorthernBiomes.DEEP_FROZEN_TAIGA)
                        &&level.getBlockState(p).is(Blocks.SNOW_BLOCK)){
                    level.setBlock(p,random.nextInt(14)==0?Blocks.BLUE_ICE.defaultBlockState():Blocks.PACKED_ICE.defaultBlockState(),2);
                    changed=true;
                }
            }
        }
        return changed;
    }
    private static boolean frozenPond(WorldGenLevel level,RandomSource random,int cx,int cz){
        int rx=2+random.nextInt(2),rz=2+random.nextInt(2);
        List<BlockPos> basin=new ArrayList<>();Set<Long> footprint=new HashSet<>();
        int low=Integer.MAX_VALUE,high=Integer.MIN_VALUE;
        for(int dx=-rx;dx<=rx;dx++)for(int dz=-rz;dz<=rz;dz++){
            double d=(double)(dx*dx)/(rx*rx)+(double)(dz*dz)/(rz*rz);
            if(d>1.0)continue;
            BlockPos p=ground(level,cx+dx,cz+dz);
            if(!frost(level,p)||level.getBiome(p.above()).is(NorthernBiomes.GLACIAL_LAKES)||!level.getBlockState(p).is(Blocks.SNOW_BLOCK)||!level.isEmptyBlock(p.above()))return false;
            low=Math.min(low,p.getY());high=Math.max(high,p.getY());
            basin.add(p);footprint.add(key(p.getX(),p.getZ()));
        }
        if(basin.size()<12||high-low>2||low<level.getMinBuildHeight()+5)return false;
        // The lowest adjacent snow cap sets the pond elevation, so a little natural
        // undulation is acceptable without opening an accidental water channel.
        for(BlockPos p:basin)for(var side:net.minecraft.core.Direction.Plane.HORIZONTAL){
            BlockPos neighbor=p.relative(side);
            if(footprint.contains(key(neighbor.getX(),neighbor.getZ())))continue;
            BlockPos rim=ground(level,neighbor.getX(),neighbor.getZ());
            if(!frost(level,rim)||!level.getBlockState(rim).is(Blocks.SNOW_BLOCK))return false;
            low=Math.min(low,rim.getY());
        }
        if(high-low>2)return false;
        // The entire pond and its 1-block shore must be supported. A natural 1-block
        // water layer sits below the ice and is sealed by remaining soil around the rim.
        for(BlockPos p:basin){
            for(int y=low-1;y<=p.getY();y++){
                BlockPos q=new BlockPos(p.getX(),y,p.getZ());
                if(!level.ensureCanWrite(q)||(!solidSoil(level.getBlockState(q))&&!level.getBlockState(q).is(Blocks.STONE)))return false;
            }
            BlockPos bottom=new BlockPos(p.getX(),low-2,p.getZ());
            if(!level.getBlockState(bottom).isSolidRender(level,bottom))return false;
            for(var side:net.minecraft.core.Direction.Plane.HORIZONTAL){
                BlockPos edge=new BlockPos(p.getX(),low,p.getZ()).relative(side);
                if(footprint.contains(key(edge.getX(),edge.getZ())))continue;
                BlockPos rim=ground(level,edge.getX(),edge.getZ());
                if(!frost(level,rim)||rim.getY()<low||!level.getBlockState(rim).is(Blocks.SNOW_BLOCK))return false;
                BlockPos seal=edge.below();
                if(!level.getBlockState(seal).isSolidRender(level,seal))return false;
            }
        }
        boolean firstShore=true;
        for(BlockPos p:basin){
            BlockPos ice=new BlockPos(p.getX(),low,p.getZ());
            for(int y=low+1;y<=p.getY();y++)level.setBlock(new BlockPos(p.getX(),y,p.getZ()),Blocks.AIR.defaultBlockState(),2);
            level.setBlock(ice.below(),Blocks.WATER.defaultBlockState(),2);
            boolean shore=false;
            for(var side:net.minecraft.core.Direction.Plane.HORIZONTAL){
                BlockPos q=ice.relative(side);
                if(!footprint.contains(key(q.getX(),q.getZ()))){shore=true;break;}
            }
            boolean packed=shore&&(firstShore||random.nextInt(4)==0);
            if(packed)firstShore=false;
            level.setBlock(ice,packed?Blocks.PACKED_ICE.defaultBlockState():Blocks.ICE.defaultBlockState(),2);
        }
        return true;
    }
    private static long key(int x,int z){return ((long)x<<32)^(z&0xffffffffL);}
    private static boolean snowDrifts(WorldGenLevel level,RandomSource random,int minX,int minZ){
        if(random.nextInt(4)!=0)return false;
        boolean changed=false;int count=1+random.nextInt(2);
        for(int i=0;i<count;i++){
            int cx=minX+4+random.nextInt(8),cz=minZ+4+random.nextInt(8),radius=2+random.nextInt(2);
            BlockPos center=ground(level,cx,cz);
            if(!frost(level,center)||!level.getBlockState(center).is(Blocks.SNOW_BLOCK))continue;
            boolean deeper=random.nextInt(3)==0;
            for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
                double distance=Math.sqrt(dx*dx+dz*dz)/radius;
                if(distance>1.0)continue;
                BlockPos base=ground(level,cx+dx,cz+dz);
                BlockPos p=base.above();
                if(!frost(level,base)||Math.abs(base.getY()-center.getY())>1||!level.getBlockState(base).is(Blocks.SNOW_BLOCK))continue;
                if(!level.isEmptyBlock(p)&&!level.getBlockState(p).is(Blocks.SNOW))continue;
                int layers=Math.max(2,Math.min(7,(int)(7*(1-distance))+random.nextInt(2)));
                if(deeper&&distance<.28&&level.isEmptyBlock(p.above())&&level.ensureCanWrite(p.above())){
                    level.setBlock(p,Blocks.SNOW_BLOCK.defaultBlockState(),2);
                    p=p.above();layers=3+random.nextInt(3);
                }
                level.setBlock(p,Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS,layers),2);
                changed=true;
            }
        }
        return changed;
    }
}
