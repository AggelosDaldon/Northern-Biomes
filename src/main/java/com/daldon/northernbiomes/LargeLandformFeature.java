package com.daldon.northernbiomes;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Seed-aligned multi-chunk landforms. Each cell has at most one plan of each
 * kind, and every chunk builds only its own columns, using the same profile.
 * No biome-source or noise-generator replacement and no cross-chunk writes.
 */
public final class LargeLandformFeature extends Feature<NoneFeatureConfiguration> {
    private static final int CELL=224;
    private static final int[][] RING={{1,0},{1,1},{0,1},{-1,1},{-1,0},{-1,-1},{0,-1},{1,-1}};
    private record Plan(int x,int z,int radius,int apron,int y,int rise,boolean lake){}
    private static final class Cache {
        final ConcurrentHashMap<Long,Optional<Plan>> lake=new ConcurrentHashMap<>();
        final ConcurrentHashMap<Long,Optional<Plan>> mountain=new ConcurrentHashMap<>();
    }
    private static final Map<RandomState,Cache> CACHES=new WeakHashMap<>();
    public LargeLandformFeature(){super(NoneFeatureConfiguration.CODEC);}
    private static RandomState state(FeaturePlaceContext<NoneFeatureConfiguration> ctx){
        return ctx.level().getLevel().getChunkSource().randomState();
    }
    private static Cache cache(RandomState s){
        synchronized(CACHES){return CACHES.computeIfAbsent(s,key->new Cache());}
    }
    private static long key(int x,int z){return ((long)x<<32)^(z&0xffffffffL);}
    private static Plan plan(FeaturePlaceContext<NoneFeatureConfiguration> ctx,int cellX,int cellZ,boolean lake){
        RandomState state=state(ctx);Cache cache=cache(state);
        var map=lake?cache.lake:cache.mountain;
        if(map.size()>4096)map.clear();
        return map.computeIfAbsent(key(cellX,cellZ),k->Optional.ofNullable(findPlan(ctx,state,cellX,cellZ,lake))).orElse(null);
    }
    private static Holder<Biome> sample(FeaturePlaceContext<NoneFeatureConfiguration> ctx,RandomState state,int x,int y,int z){
        return ctx.chunkGenerator().getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x),QuartPos.fromBlock(y),QuartPos.fromBlock(z),state.sampler());
    }
    private static int height(FeaturePlaceContext<NoneFeatureConfiguration> ctx,RandomState state,int x,int z){
        return ctx.chunkGenerator().getBaseHeight(x,z,Heightmap.Types.WORLD_SURFACE_WG,ctx.level(),state)-1;
    }
    private static boolean target(Holder<Biome> b,boolean lake){return b.is(lake?NorthernBiomes.GLACIAL_LAKES:NorthernBiomes.NORDIC_MOUNTAINS);}
    private static boolean cold(Holder<Biome> b){
        return NorthernBiomes.frosted(b)||b.is(Biomes.SNOWY_PLAINS)||b.is(Biomes.SNOWY_TAIGA)||b.is(Biomes.FROZEN_RIVER)
                ||b.is(Biomes.GROVE)||b.is(Biomes.SNOWY_SLOPES);
    }
    private static boolean ocean(Holder<Biome> b){
        return b.is(net.minecraft.tags.BiomeTags.IS_OCEAN)||b.is(net.minecraft.tags.BiomeTags.IS_DEEP_OCEAN);
    }
    private static Plan findPlan(FeaturePlaceContext<NoneFeatureConfiguration> ctx,RandomState state,int cellX,int cellZ,boolean lake){
        int originX=cellX*CELL,originZ=cellZ*CELL,sea=ctx.chunkGenerator().getSeaLevel();
        var random=new Random(ctx.level().getSeed()^key(cellX,cellZ)^(lake?0x27b2c9e6L:0xa87ce8d1L));
        List<int[]> sites=new ArrayList<>();
        for(int dx=56;dx<=168;dx+=22)for(int dz=56;dz<=168;dz+=22)sites.add(new int[]{originX+dx,originZ+dz});
        Collections.shuffle(sites,random);
        Plan best=null;int bestScore=Integer.MIN_VALUE;
        for(var site:sites){
            int x=site[0],z=site[1];
            // Cheap climate prefilter before any expensive base-height samples.
            if(!target(sample(ctx,state,x,lake?64:112,z),lake)&&!target(sample(ctx,state,x,84,z),lake)
                    &&!target(sample(ctx,state,x,144,z),lake))continue;
            int center=height(ctx,state,x,z);
            if(center<sea-2||!target(sample(ctx,state,x,center,z),lake))continue;
            int radius=lake?38:45;
            int apron=lake?8:11;
            int edge=radius+apron;
            if(x-originX<edge||z-originZ<edge||originX+CELL-x<edge||originZ+CELL-z<edge)continue;
            int min=center,max=center,matching=1,plains=0,eligible=1;
            List<Integer> rims=new ArrayList<>();
            for(int[] d:RING){
                double length=Math.hypot(d[0],d[1]);
                int sx=x+(int)Math.round(d[0]*radius/length),sz=z+(int)Math.round(d[1]*radius/length);
                int y=height(ctx,state,sx,sz);rims.add(y);
                min=Math.min(min,y);max=Math.max(max,y);
                var b=sample(ctx,state,sx,y,sz);
                if(target(b,lake))matching++;
                if(b.is(Biomes.SNOWY_PLAINS))plains++;
                if(!ocean(b)&&(!lake||cold(b)&&!b.is(NorthernBiomes.NORDIC_MOUNTAINS)))eligible++;
            }
            if(eligible<8||matching<(lake?2:3)||max-min>(lake?28:65)||min<sea-4)continue;
            Collections.sort(rims);
            int base=lake?Math.max(sea,Math.round((rims.get(3)+rims.get(4)+center)/3F)-2):Math.max(sea+2,(rims.get(3)+rims.get(4))/2);
            int rise=lake?0:Math.min(38,Math.max(28,center-base+10));
            if(base+rise+8>=ctx.level().getMaxBuildHeight())continue;
            int score=matching*9+plains*3-(max-min);
            if(score>bestScore){bestScore=score;best=new Plan(x,z,radius,apron,base,rise,lake);}
            if(score>54)break;
        }
        if(best!=null)com.mojang.logging.LogUtils.getLogger().debug("Northern large {} plan center {},{},{} diameter {}",
                lake?"lake":"mountain",best.x(),best.y(),best.z(),2*best.radius()+1);
        return best;
    }
    static boolean nearLargeLake(FeaturePlaceContext<NoneFeatureConfiguration> ctx,int x,int z,int margin){
        if(!ctx.level().getLevel().dimension().equals(Level.OVERWORLD))return false;
        int cellX=Math.floorDiv(x,CELL),cellZ=Math.floorDiv(z,CELL);
        // Check the adjacent cell too if a small pond would reach across a cell border.
        for(int cx=cellX-1;cx<=cellX+1;cx++)for(int cz=cellZ-1;cz<=cellZ+1;cz++){
            if(x<cx*CELL-margin||x>(cx+1)*CELL+margin||z<cz*CELL-margin||z>(cz+1)*CELL+margin)continue;
            Plan p=plan(ctx,cx,cz,true);
            if(p!=null&&Math.hypot(x-p.x(),z-p.z())<=p.radius()+p.apron()+margin)return true;
        }
        return false;
    }
    private static boolean replaceableNatural(BlockState s){
        return s.isAir()||s.getFluidState().isSource()||s.canBeReplaced()||s.is(BlockTags.DIRT)||s.is(BlockTags.BASE_STONE_OVERWORLD)
                ||s.is(Blocks.SNOW_BLOCK)||s.is(Blocks.SNOW)||s.is(Blocks.STONE)||s.is(Blocks.GRAVEL)||s.is(Blocks.SAND)
                ||s.is(Blocks.CLAY)||s.is(Blocks.ICE)||s.is(Blocks.PACKED_ICE)||s.is(Blocks.BLUE_ICE)||s.is(Blocks.SANDSTONE)
                ||s.is(Blocks.ANDESITE)||s.is(Blocks.DIORITE)||s.is(Blocks.GRANITE)||s.is(Blocks.TUFF)
                ||s.is(BlockTags.COAL_ORES)||s.is(BlockTags.IRON_ORES)||s.is(BlockTags.COPPER_ORES)
                ||s.is(BlockTags.GOLD_ORES)||s.is(BlockTags.REDSTONE_ORES)||s.is(BlockTags.LAPIS_ORES)||s.is(BlockTags.DIAMOND_ORES)||s.is(BlockTags.EMERALD_ORES);
    }
    private static BlockPos top(WorldGenLevel level,int x,int z){
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,new BlockPos(x,0,z)).below();
    }
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx){
        WorldGenLevel level=ctx.level();
        if(!level.getLevel().dimension().equals(Level.OVERWORLD))return false;
        int x0=ctx.origin().getX()&~15,z0=ctx.origin().getZ()&~15;
        int cellX=Math.floorDiv(x0,CELL),cellZ=Math.floorDiv(z0,CELL);
        Plan lake=plan(ctx,cellX,cellZ,true),mountain=plan(ctx,cellX,cellZ,false);
        if(lake==null&&mountain==null)return false;
        boolean changed=false;
        List<BlockPos> trees=new ArrayList<>();
        for(int x=x0;x<x0+16;x++)for(int z=z0;z<z0+16;z++){
            double dl=lake==null?Double.MAX_VALUE:Math.hypot(x-lake.x(),z-lake.z());
            double dm=mountain==null?Double.MAX_VALUE:Math.hypot(x-mountain.x(),z-mountain.z());
            if(lake!=null&&dl<=lake.radius()+lake.apron()){
                if(shapeLake(level,lake,x,z,dl)){changed=true;
                    if(dl>=lake.radius()+3&&dl<=lake.radius()+5&&Math.floorMod(x,7)==0&&Math.floorMod(z,7)==0)trees.add(top(level,x,z).above());
                }
            }else if(mountain!=null&&dm<=mountain.radius()+mountain.apron()){
                if(shapeMountain(level,mountain,x,z,dm))changed=true;
            }
        }
        // Trees are planted from chunk-local shore positions, after this chunk's surface is shaped.
        for(BlockPos b:trees){
            if(ctx.random().nextInt(4)==0)continue;
            new NordicTreeFeature(false).place(new FeaturePlaceContext<>(Optional.empty(),level,ctx.chunkGenerator(),ctx.random(),b,NoneFeatureConfiguration.INSTANCE));
        }
        return changed;
    }
    private static boolean safeColumn(WorldGenLevel level,int x,int z,int from,int to){
        if(from<level.getMinBuildHeight()+1||to>=level.getMaxBuildHeight()-1)return false;
        for(int y=from;y<=to;y++){BlockPos p=new BlockPos(x,y,z);if(!level.ensureCanWrite(p)||!replaceableNatural(level.getBlockState(p)))return false;}
        return true;
    }
    private static void set(WorldGenLevel level,int x,int y,int z,BlockState s){level.setBlock(new BlockPos(x,y,z),s,2);}
    private static int blend(int base,int actual,double t){return (int)Math.round(base+(actual-base)*Math.max(0,Math.min(1,t)));}
    private static boolean shapeLake(WorldGenLevel level,Plan p,int x,int z,double d){
        int actual=top(level,x,z).getY(),water=p.y();
        if(d<=p.radius()){
            int depth=Math.max(2,Math.min(8,(int)Math.ceil(8*(1-d/p.radius()))));
            int bed=water-depth;
            if(!safeColumn(level,x,z,Math.min(bed-1,actual),Math.max(actual,water)))return false;
            for(int y=actual;y>water;y--)set(level,x,y,z,Blocks.AIR.defaultBlockState());
            for(int y=Math.min(actual+1,bed-1);y<=bed;y++)set(level,x,y,z,Blocks.CLAY.defaultBlockState());
            for(int y=bed+1;y<water;y++)set(level,x,y,z,Blocks.WATER.defaultBlockState());
            set(level,x,water,z,(d>p.radius()-2?Blocks.PACKED_ICE:Blocks.ICE).defaultBlockState());
            return true;
        }
        int target=d<=p.radius()+2?water+1:Math.max(water+1,blend(water+1,actual,(d-p.radius()-2)/(p.apron()-2)));
        if(!safeColumn(level,x,z,Math.min(actual,water-2),Math.max(actual,target)))return false;
        for(int y=actual;y>target;y--)set(level,x,y,z,Blocks.AIR.defaultBlockState());
        for(int y=Math.min(actual+1,water-2);y<target;y++)set(level,x,y,z,Blocks.DIRT.defaultBlockState());
        set(level,x,target,z,Blocks.SNOW_BLOCK.defaultBlockState());return true;
    }
    private static boolean shapeMountain(WorldGenLevel level,Plan p,int x,int z,double d){
        int actual=top(level,x,z).getY();
        // Rounded trails in every direction: a rise of at most 38 over 45 horizontal blocks.
        int target=d<=p.radius()?p.y()+(int)Math.floor(p.rise()*(1-d/p.radius())):
                blend(p.y(),actual,(d-p.radius())/p.apron());
        int from=Math.min(actual,target)-1,to=Math.max(actual,target);
        if(!safeColumn(level,x,z,from,to))return false;
        for(int y=actual;y>target;y--)set(level,x,y,z,Blocks.AIR.defaultBlockState());
        for(int y=actual+1;y<target;y++)set(level,x,y,z,Blocks.STONE.defaultBlockState());
        set(level,x,target,z,Blocks.SNOW_BLOCK.defaultBlockState());return true;
    }
}
