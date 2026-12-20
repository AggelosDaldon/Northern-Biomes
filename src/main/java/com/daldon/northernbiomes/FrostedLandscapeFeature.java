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

/** Decoration-only winter floor: works with the active Overworld terrain generator.
 * Modifies only local natural ground; the round-lake generator handles lakes separately. */
public final class FrostedLandscapeFeature extends Feature<NoneFeatureConfiguration> {
    private final boolean drifts;
    public FrostedLandscapeFeature(boolean drifts) {
        super(NoneFeatureConfiguration.CODEC);
        this.drifts=drifts;
    }
    private static BlockPos ground(WorldGenLevel level,int x,int z) {
        return LargeLandformFeature.plantingSurface(level,new BlockPos(x,0,z)).below();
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
        boolean changed=smoothDeep(level,minX,minZ);
        for(int x=minX;x<minX+16;x++)for(int z=minZ;z<minZ+16;z++){
            BlockPos p=ground(level,x,z);
            if(!frost(level,p)||!dirt(level.getBlockState(p))||!level.getFluidState(p.above()).isEmpty())continue;
            // Keep the underlying subsoil and topography; only the exposed dirt cap becomes snow.
            level.setBlock(p,Blocks.SNOW_BLOCK.defaultBlockState(),2);changed=true;
        }
        if(random.nextInt(24)==0) {
            int cx=minX+4+random.nextInt(8),cz=minZ+4+random.nextInt(8);
            for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){
                if(dx*dx+dz*dz>4+random.nextInt(2))continue;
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
    /** Small-scale smoothing, restricted to shallow natural ground in Deep Frozen Taiga.
     * Major terrain shapes are deliberately left to the current noise generator. */
    private static boolean smoothDeep(WorldGenLevel level,int minX,int minZ){
        int[][] heights=new int[16][16],targets=new int[16][16];
        for(int x=0;x<16;x++)for(int z=0;z<16;z++){
            BlockPos p=ground(level,minX+x,minZ+z);
            int y=p.getY();heights[x][z]=y;targets[x][z]=y;
            if(!level.getBiome(p.above()).is(NorthernBiomes.DEEP_FROZEN_TAIGA)||!natural(level.getBlockState(p)))continue;
            int sum=y*2,min=y,max=y,n=2;
            for(var dir:net.minecraft.core.Direction.Plane.HORIZONTAL){
                BlockPos q=ground(level,p.getX()+dir.getStepX()*4,p.getZ()+dir.getStepZ()*4);
                if(!level.getBiome(q.above()).is(NorthernBiomes.DEEP_FROZEN_TAIGA)||!natural(level.getBlockState(q)))continue;
                sum+=q.getY();n++;min=Math.min(min,q.getY());max=Math.max(max,q.getY());
            }
            if(n>=5&&max-min<=9)targets[x][z]=y+Math.max(-2,Math.min(2,Math.round((float)sum/n)-y));
        }
        boolean changed=false;
        for(int x=0;x<16;x++)for(int z=0;z<16;z++){
            int y=heights[x][z],target=targets[x][z];
            if(y==target)continue;
            BlockPos p=new BlockPos(minX+x,y,minZ+z);
            boolean valid=true;
            for(int k=Math.min(y,target)-1;k<=Math.max(y,target);k++){
                BlockPos q=new BlockPos(p.getX(),k,p.getZ());
                if(!level.ensureCanWrite(q)||(k<=y?!natural(level.getBlockState(q)):!level.isEmptyBlock(q))){valid=false;break;}
            }
            if(!valid)continue;
            for(int k=y;k>target;k--)level.setBlock(new BlockPos(p.getX(),k,p.getZ()),Blocks.AIR.defaultBlockState(),2);
            for(int k=y+1;k<target;k++)level.setBlock(new BlockPos(p.getX(),k,p.getZ()),Blocks.DIRT.defaultBlockState(),2);
            level.setBlock(new BlockPos(p.getX(),target,p.getZ()),Blocks.SNOW_BLOCK.defaultBlockState(),2);changed=true;
        }
        return changed;
    }
    private static boolean natural(BlockState s){return dirt(s)||s.is(Blocks.SNOW_BLOCK)||s.is(Blocks.STONE);}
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
                if((base.getX()>>4)!=(minX>>4)||(base.getZ()>>4)!=(minZ>>4)||!frost(level,base)||Math.abs(base.getY()-center.getY())>1||!level.getBlockState(base).is(Blocks.SNOW_BLOCK))continue;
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
