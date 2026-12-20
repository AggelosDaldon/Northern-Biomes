package com.daldon.northernbiomes;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
/** Broad-crowned, branching deciduous tree, not a reskinned conifer. */
public final class ChestnutTreeFeature extends Feature<NoneFeatureConfiguration>{
    public ChestnutTreeFeature(){super(NoneFeatureConfiguration.CODEC);}
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx){
        var level=ctx.level();var random=ctx.random();var origin=ctx.origin();
        var soil=level.getBlockState(origin.below());
        if(!soil.is(BlockTags.DIRT)&&!soil.is(Blocks.SNOW_BLOCK))return false;
        int height=10+random.nextInt(5);
        if(origin.getY()+height+5>=level.getMaxBuildHeight())return false;
        Map<BlockPos,Direction.Axis> logs=new LinkedHashMap<>();
        Set<BlockPos> leaves=new LinkedHashSet<>();
        for(int k=0;k<height;k++)logs.put(origin.above(k),Direction.Axis.Y);
        double phase=random.nextDouble()*Math.PI*2;
        for(int n=0;n<5;n++){
            double angle=phase+n*Math.PI*2/5+(random.nextDouble()-.5)*.4;
            int len=3+random.nextInt(3);
            BlockPos start=origin.above(height-6+random.nextInt(3)),prev=start;
            for(int i=1;i<=len;i++){
                double t=(double)i/len;
                BlockPos end=start.offset((int)Math.round(Math.cos(angle)*i), (int)Math.round(t*t*4), (int)Math.round(Math.sin(angle)*i));
                connect(logs,prev,end);prev=end;
                if(i>=len-2)lobe(leaves,end.above(1),2.4+random.nextDouble()*.8,1.8+random.nextDouble(),random);
            }
            lobe(leaves,prev,2.4,2.0,random);
        }
        lobe(leaves,origin.above(height),3.0,2.6,random);
        for(BlockPos b:logs.keySet())if(!replace(level,b))return false;
        leaves.removeAll(logs.keySet());leaves.removeIf(b->!replace(level,b)||NorthernBiomes.barren(level.getBiome(b)));
        Map<BlockPos,Integer> distance=new HashMap<>();ArrayDeque<BlockPos> q=new ArrayDeque<>();
        for(BlockPos b:logs.keySet()){distance.put(b,0);q.add(b);}
        while(!q.isEmpty()){
            BlockPos b=q.removeFirst();int d=distance.get(b);if(d>=6)continue;
            for(Direction dir:Direction.values()){BlockPos next=b.relative(dir);if(leaves.contains(next)&&!distance.containsKey(next)){distance.put(next,d+1);q.add(next);}}
        }
        for(var e:logs.entrySet())level.setBlock(e.getKey(),ChestnutWood.LOG.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS,e.getValue()),2);
        for(BlockPos b:leaves){Integer d=distance.get(b);if(d!=null)level.setBlock(b,ChestnutWood.LEAVES.get().defaultBlockState().setValue(LeavesBlock.DISTANCE,d),2);}
        return true;
    }
    private static boolean replace(WorldGenLevel level,BlockPos b){
        if(!level.ensureCanWrite(b))return false;
        var s=level.getBlockState(b);
        return s.getFluidState().isEmpty()&&(s.isAir()||s.is(BlockTags.LEAVES)||s.is(ChestnutWood.SAPLING.get())||s.canBeReplaced());
    }
    private static void connect(Map<BlockPos,Direction.Axis> logs,BlockPos p,BlockPos to){
        while(p.getX()!=to.getX()){p=p.offset(Integer.signum(to.getX()-p.getX()),0,0);logs.putIfAbsent(p,Direction.Axis.X);}
        while(p.getZ()!=to.getZ()){p=p.offset(0,0,Integer.signum(to.getZ()-p.getZ()));logs.putIfAbsent(p,Direction.Axis.Z);}
        while(p.getY()!=to.getY()){p=p.offset(0,Integer.signum(to.getY()-p.getY()),0);logs.putIfAbsent(p,Direction.Axis.Y);}
    }
    private static void lobe(Set<BlockPos> leaves,BlockPos p,double r,double h,RandomSource random){
        int n=(int)Math.ceil(r);
        for(int x=-n;x<=n;x++)for(int z=-n;z<=n;z++)for(int y=-(int)Math.ceil(h);y<=h;y++){
            double d=(x*x+z*z)/(r*r)+y*y/(h*h);
            if(d<.75||d<1.10&&random.nextFloat()<.72F)leaves.add(p.offset(x,y,z));
        }
    }
}
