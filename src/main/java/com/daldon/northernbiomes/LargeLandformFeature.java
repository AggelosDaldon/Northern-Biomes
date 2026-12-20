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
    private static final int CELL=384;
    private static final int MOUNTAIN_CELL=1024, MOUNTAIN_RADIUS=350, MOUNTAIN_APRON=56;
    // The asymmetric footprint can extend across a planning-cell boundary.
    private static final int MOUNTAIN_REACH=610;
    private static final int[][] RING={{1,0},{1,1},{0,1},{-1,1},{-1,0},{-1,-1},{0,-1},{1,-1}};
    private record Tarn(int x,int z,int water,int radius){}
    private record Plan(int x,int z,int radius,int apron,int y,int rise,boolean lake,Tarn tarn){}
    private static final class Cache {
        final ConcurrentHashMap<Long,Optional<Plan>> lake=new ConcurrentHashMap<>();
        final ConcurrentHashMap<Long,Optional<Plan>> mountain=new ConcurrentHashMap<>();
        final ConcurrentHashMap<Long,Boolean> active=new ConcurrentHashMap<>();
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
        if(map.size()>4096){map.clear();if(!lake)cache.active.clear();}
        return map.computeIfAbsent(key(cellX,cellZ),k->Optional.ofNullable(findPlan(ctx,state,cellX,cellZ,lake))).orElse(null);
    }
    // Give overlapping plans a stable priority before constructing their terraces.
    // The test uses only raw plans, never recurses to other active-plan tests.
    private static Plan activeMountain(FeaturePlaceContext<NoneFeatureConfiguration> ctx,int cx,int cz){
        Plan p=plan(ctx,cx,cz,false);
        if(p==null)return null;
        Cache c=cache(state(ctx));
        boolean active=c.active.computeIfAbsent(key(cx,cz),k->{
            long priority=columnHash(p.x(),p.z());
            for(int i=cx-1;i<=cx+1;i++)for(int j=cz-1;j<=cz+1;j++){
                if(i==cx&&j==cz)continue;
                Plan q=plan(ctx,i,j,false);
                if(q==null||Math.hypot(p.x()-q.x(),p.z()-q.z())>=p.radius()*1.7)continue;
                long other=columnHash(q.x(),q.z());
                if(other>priority||other==priority&&key(i,j)>key(cx,cz))return false;
            }
            return true;
        });
        return active?p:null;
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
        int cell=lake?CELL:MOUNTAIN_CELL;
        int originX=cellX*cell,originZ=cellZ*cell,sea=ctx.chunkGenerator().getSeaLevel();
        var random=new Random(ctx.level().getSeed()^key(cellX,cellZ)^(lake?0x27b2c9e6L:0xa87ce8d1L));
        List<int[]> sites=new ArrayList<>();
        int margin=lake?80:24,step=lake?18:40;
        for(int dx=margin;dx<=cell-margin;dx+=step)for(int dz=margin;dz<=cell-margin;dz+=step)sites.add(new int[]{originX+dx,originZ+dz});
        List<Plan> nearbyMountains=null;
        Collections.shuffle(sites,random);
        Plan best=null;int bestScore=Integer.MIN_VALUE;
        for(var site:sites){
            int x=site[0],z=site[1];
            // Cheap climate prefilter before any expensive base-height samples.
            if(!target(sample(ctx,state,x,lake?64:112,z),lake)&&!target(sample(ctx,state,x,84,z),lake)
                    &&!target(sample(ctx,state,x,144,z),lake))continue;
            int center=height(ctx,state,x,z);
            if(center<sea-2||!target(sample(ctx,state,x,center,z),lake))continue;
            int radius=lake?65:MOUNTAIN_RADIUS;
            int apron=lake?14:MOUNTAIN_APRON;
            int edge=radius+apron;
            if(lake&&(x-originX<edge||z-originZ<edge||originX+cell-x<edge||originZ+cell-z<edge))continue;
            if(lake){
                // Mountain plans never consult the lake map. This avoids cyclical cache
                // dependencies and gives natural highlands priority over a nearby lake.
                if(nearbyMountains==null){
                    nearbyMountains=new ArrayList<>();
                    for(int i=Math.floorDiv(originX-MOUNTAIN_REACH,MOUNTAIN_CELL);i<=Math.floorDiv(originX+cell+MOUNTAIN_REACH,MOUNTAIN_CELL);i++)
                        for(int k=Math.floorDiv(originZ-MOUNTAIN_REACH,MOUNTAIN_CELL);k<=Math.floorDiv(originZ+cell+MOUNTAIN_REACH,MOUNTAIN_CELL);k++){
                            Plan m=activeMountain(ctx,i,k);if(m!=null)nearbyMountains.add(m);
                        }
                }
                boolean overlap=false;
                for(Plan m:nearbyMountains)
                    if(Math.hypot(x-m.x(),z-m.z())<radius+apron+MOUNTAIN_REACH){
                        if(mountainDistance(m,x,z)<m.radius()+m.apron()+radius+apron){overlap=true;break;}
                    }
                if(overlap)continue;
            }
            int min=center,max=center,matching=1,plains=0,eligible=1;
            List<Integer> rims=new ArrayList<>();
            for(int[] d:RING){
                double length=Math.hypot(d[0],d[1]);
                int sx=x+(int)Math.round(d[0]*(lake?radius:radius*.78)/length),sz=z+(int)Math.round(d[1]*(lake?radius:radius*.78)/length);
                int y=height(ctx,state,sx,sz);rims.add(y);
                min=Math.min(min,y);max=Math.max(max,y);
                var b=sample(ctx,state,sx,y,sz);
                if(target(b,lake))matching++;
                if(b.is(Biomes.SNOWY_PLAINS))plains++;
                if(!ocean(b)&&(!lake||cold(b)&&!b.is(NorthernBiomes.NORDIC_MOUNTAINS)))eligible++;
            }
            if(eligible<(lake?7:6)||matching<1||max-min>(lake?42:155)||min<sea-9)continue;
            Collections.sort(rims);
            int base=lake?Math.max(sea,Math.min(rims.get(2)-1,Math.round((rims.get(3)+rims.get(4)+center)/3F)-3)):Math.max(sea+2,(rims.get(3)+rims.get(4))/2);
            int rise=lake?0:Math.min(176,Math.max(152,center-base+75));
            if(!lake)rise=Math.min(rise,ctx.level().getMaxBuildHeight()-base-34);
            if(!lake&&rise<100)continue;
            if(base+rise+8>=ctx.level().getMaxBuildHeight())continue;
            int score=matching*9+plains*3-(max-min);
            if(score>bestScore){bestScore=score;best=new Plan(x,z,radius,apron,base,rise,lake,null);}
            if(score>54)break;
        }
        if(best!=null&&!lake)best=new Plan(best.x(),best.z(),best.radius(),best.apron(),best.y(),best.rise(),false,chooseTarn(best));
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
        Plan lake=plan(ctx,cellX,cellZ,true);
        List<Plan> mountains=mountainsFor(ctx,x0,z0);
        if(lake==null&&mountains.isEmpty())return false;
        boolean changed=false;
        List<BlockPos> trees=new ArrayList<>();
        for(int x=x0;x<x0+16;x++)for(int z=z0;z<z0+16;z++){
            double dl=lake==null?Double.MAX_VALUE:Math.hypot(x-lake.x(),z-lake.z());
            Plan mountain=dominantMountain(mountains,x,z);
            double dm=mountain==null?Double.MAX_VALUE:mountainDistance(mountain,x,z);
            if(lake!=null&&dl<=lake.radius()+lake.apron()){
                if(shapeLake(level,lake,x,z,dl)){changed=true;
                    if(dl>=lake.radius()+3&&dl<=lake.radius()+5&&Math.floorMod(x,7)==0&&Math.floorMod(z,7)==0)trees.add(top(level,x,z).above());
                }
            }else if(mountain!=null&&dm<=mountain.radius()+mountain.apron()){
                if(shapeMountain(level,mountain,x,z,dm))changed=true;
            }
        }
        // Lake shore trees remain here. The mountain forest is a later vegetation feature.
        for(BlockPos b:trees){
            if(ctx.random().nextInt(4)==0)continue;
            new MixedNordicTreeFeature(false).place(new FeaturePlaceContext<>(Optional.empty(),level,ctx.chunkGenerator(),ctx.random(),b,NoneFeatureConfiguration.INSTANCE));
        }
        return changed;
    }
    private static List<Plan> mountainsFor(FeaturePlaceContext<NoneFeatureConfiguration> ctx,int x0,int z0){
        List<Plan> result=new ArrayList<>();
        for(int i=Math.floorDiv(x0-MOUNTAIN_REACH,MOUNTAIN_CELL);i<=Math.floorDiv(x0+15+MOUNTAIN_REACH,MOUNTAIN_CELL);i++)
            for(int k=Math.floorDiv(z0-MOUNTAIN_REACH,MOUNTAIN_CELL);k<=Math.floorDiv(z0+15+MOUNTAIN_REACH,MOUNTAIN_CELL);k++){
                Plan p=activeMountain(ctx,i,k);
                if(p!=null&&Math.hypot(Math.max(0,Math.abs(x0+8-p.x())-8),Math.max(0,Math.abs(z0+8-p.z())-8))<=MOUNTAIN_REACH)result.add(p);
            }
        return result;
    }
    private static Plan dominantMountain(List<Plan> mountains,int x,int z){
        Plan best=null;double bestHeight=Double.NEGATIVE_INFINITY;
        for(Plan m:mountains){
            double d=mountainDistance(m,x,z);
            if(d>m.radius()+m.apron())continue;
            double h=mountainHeight(m,x,z,d)-Math.max(0,d-m.radius())*1.4;
            if(h>bestHeight){best=m;bestHeight=h;}
        }
        return best;
    }
    // The terrain pass has already finished here, so neighboring conifer crowns
    // are not carved away by the mountain generator in other chunks.
    static boolean decorateMountain(FeaturePlaceContext<NoneFeatureConfiguration> ctx){
        WorldGenLevel level=ctx.level();
        if(!level.getLevel().dimension().equals(Level.OVERWORLD))return false;
        int x0=ctx.origin().getX()&~15,z0=ctx.origin().getZ()&~15;
        List<Plan> mountains=mountainsFor(ctx,x0,z0);
        if(mountains.isEmpty())return false;
        boolean changed=false;BlockPos wolfSite=null;
        // Jittered eight-block lattice, with big coherent groves and open clearings.
        for(int dx=0;dx<16;dx+=8)for(int dz=0;dz<16;dz+=8){
            long h=columnHash(x0+dx,z0+dz);
            int x=x0+dx+2+(int)(h%4),z=z0+dz+2+(int)((h>>>12)%4);
            Plan m=dominantMountain(mountains,x,z);if(m==null)continue;
            double d=mountainDistance(m,x,z),t=1-d/m.radius();
            if(t<.055||t>.82||inTarn(m,x,z,5))continue;
            BlockPos b=top(level,x,z).above();
            if(Math.abs(b.getY()-1-mountainHeight(m,x,z,d))>3||!level.ensureCanWrite(b))continue;
            var ground=level.getBlockState(b.below());
            if(!ground.is(Blocks.SNOW_BLOCK)&&!ground.is(BlockTags.DIRT))continue;
            int relief=0;
            for(var dir:net.minecraft.core.Direction.Plane.HORIZONTAL){
                BlockPos near=top(level,x+dir.getStepX()*2,z+dir.getStepZ()*2);
                relief=Math.max(relief,Math.abs(near.getY()-(b.getY()-1)));
            }
            if(relief>2)continue;
            boolean bench=onShelf(m,x,z,d);
            double grove=noise(x,z,54,0x829eL)*.65+noise(x,z,25,0x49acL)*.35;
            if(bench&&wolfSite==null)wolfSite=b;
            // Deliberately leave some spacious bare benches for bases and paths.
            double odds=bench?(grove>-.25?.79:.19):(t<.48&&grove>.15?.38:.10);
            if((h%1000)/1000.0>=odds)continue;
            int size=t<.43&&h%5==0?1:0;
            if(new NordicTreeFeature(size).place(new FeaturePlaceContext<>(Optional.empty(),level,ctx.chunkGenerator(),ctx.random(),b,NoneFeatureConfiguration.INSTANCE)))changed=true;
        }
        for(int x=x0;x<x0+16;x++)for(int z=z0;z<z0+16;z++){
            if(columnHash(x,z)%100>=64)continue;
            BlockPos b=top(level,x,z).above();
            if(!level.getBlockState(b.below()).is(Blocks.SNOW_BLOCK)||!level.isEmptyBlock(b)||!level.ensureCanWrite(b))continue;
            Plan m=dominantMountain(mountains,x,z);
            if(m==null||mountainDistance(m,x,z)>m.radius()||inTarn(m,x,z,1))continue;
            int layers=noise(x,z,22,0x5221L)>.45?2:1;
            level.setBlock(b,Blocks.SNOW.defaultBlockState().setValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS,layers),2);
            changed=true;
        }
        // Occasional wild packs on the forest benches at first generation,
        // in addition to the biome's ordinary natural wolf spawn table.
        if(wolfSite!=null&&columnHash(x0,z0)%115==0){
            for(int i=0;i<3;i++){
                BlockPos p=top(level,wolfSite.getX()+i*2,wolfSite.getZ()+2).above();
                if(!level.ensureCanWrite(p)||!level.isEmptyBlock(p)||!level.isEmptyBlock(p.above()))continue;
                var soil=level.getBlockState(p.below());
                if(!soil.is(Blocks.SNOW_BLOCK)&&!soil.is(BlockTags.DIRT))continue;
                var wolf=net.minecraft.world.entity.EntityType.WOLF.create(level.getLevel());
                if(wolf!=null){wolf.moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,ctx.random().nextFloat()*360,0);level.addFreshEntity(wolf);changed=true;}
            }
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
            int depth=Math.max(3,Math.min(15,(int)Math.ceil(3+12*(1-Math.pow(d/p.radius(),1.7)))));
            int bed=water-depth;
            if(!safeColumn(level,x,z,Math.min(bed-1,actual),Math.max(actual,water)))return false;
            for(int y=actual;y>water;y--)set(level,x,y,z,Blocks.AIR.defaultBlockState());
            long detail=columnHash(x,z);
            BlockState sediment=(detail%7==0?Blocks.SAND:detail%3==0?Blocks.GRAVEL:Blocks.CLAY).defaultBlockState();
            for(int y=Math.min(actual+1,bed-1);y<=bed;y++)set(level,x,y,z,y==bed?sediment:Blocks.CLAY.defaultBlockState());
            for(int y=bed+1;y<water;y++)set(level,x,y,z,Blocks.WATER.defaultBlockState());
            set(level,x,water,z,(d>p.radius()-2?Blocks.PACKED_ICE:Blocks.ICE).defaultBlockState());
            // Clustered freshwater vegetation; all plants are in submerged source water.
            if(depth>=4&&detail%100<18&&(Math.sin(x*.17)+Math.cos(z*.13)>-.45)){
                BlockPos plant=new BlockPos(x,bed+1,z);
                if(detail%5==0&&depth>=5&&Blocks.TALL_SEAGRASS.defaultBlockState().canSurvive(level,plant))
                    net.minecraft.world.level.block.DoublePlantBlock.placeAt(level,Blocks.TALL_SEAGRASS.defaultBlockState(),plant,2);
                else if(Blocks.SEAGRASS.defaultBlockState().canSurvive(level,plant))level.setBlock(plant,Blocks.SEAGRASS.defaultBlockState(),2);
            }
            // Initial fish for a newly generated lake; normal biome spawning also replenishes salmon.
            if(depth>=5&&detail%997==0){
                var salmon=net.minecraft.world.entity.EntityType.SALMON.create(level.getLevel());
                if(salmon!=null){salmon.moveTo(x+.5,water-2,z+.5,0,0);level.addFreshEntity(salmon);}
            }
            return true;
        }
        int target=d<=p.radius()+2?water+1:Math.max(water+1,blend(water+1,actual,(d-p.radius()-2)/(p.apron()-2)));
        if(!safeColumn(level,x,z,Math.min(actual,water-2),Math.max(actual,target)))return false;
        for(int y=actual;y>target;y--)set(level,x,y,z,Blocks.AIR.defaultBlockState());
        for(int y=Math.min(actual+1,water-2);y<target;y++)set(level,x,y,z,Blocks.DIRT.defaultBlockState());
        set(level,x,target,z,Blocks.SNOW_BLOCK.defaultBlockState());return true;
    }
    private static long columnHash(int x,int z){
        long h=x*341873128712L+z*132897987541L;
        h^=h>>>33;h*=0xff51afd7ed558ccdL;h^=h>>>33;
        return h&Long.MAX_VALUE;
    }
    // Smooth deterministic value noise avoids chunk seams and artificial repeated rings.
    private static double gridValue(int x,int z,long salt){
        return ((columnHash(x+(int)salt,z-(int)(salt*31))>>>11)&0xffffL)/32767.5-1;
    }
    private static double smooth(double t){return t*t*(3-2*t);}
    private static double mix(double a,double b,double t){return a+(b-a)*t;}
    private static double noise(int x,int z,int scale,long salt){
        int gx=Math.floorDiv(x,scale),gz=Math.floorDiv(z,scale);
        double tx=smooth(Math.floorMod(x,scale)/(double)scale),tz=smooth(Math.floorMod(z,scale)/(double)scale);
        return mix(mix(gridValue(gx,gz,salt),gridValue(gx+1,gz,salt),tx),mix(gridValue(gx,gz+1,salt),gridValue(gx+1,gz+1,salt),tx),tz);
    }
    private static double mountainDistance(Plan p,int x,int z){
        double dx=x-p.x(),dz=z-p.z(),phase=(columnHash(p.x(),p.z())%628)/100.0;
        // Warp the footprint by broad terrain-scale ridges rather than concentric circles.
        long salt=columnHash(p.x(),p.z())&0xffffL;
        dx+=16*(noise(x,z,90,salt)-noise(p.x(),p.z(),90,salt));
        dz+=16*(noise(x,z,90,salt+927)-noise(p.x(),p.z(),90,salt+927));
        double a=Math.atan2(dz,dx);
        double stretch=1+.18*Math.cos(2*a+phase)+.095*Math.cos(3*a-phase)+.06*Math.cos(5*a+phase);
        return Math.hypot(dx,dz)/stretch;
    }
    private static double clamp(double t){return Math.max(0,Math.min(1,t));}
    // One broad rising spiral with three turns. The phase is periodic across
    // atan2's seam: the shelf never jumps by a full storey at the seam.
    private static double spiralPhase(Plan p,int x,int z,double d){
        double t=1-d/p.radius();
        double angle=Math.atan2(z-p.z(),x-p.x())/(Math.PI*2);
        double phase=3*t-angle+(columnHash(p.x(),p.z())%1000)/1000.0;
        return phase-Math.floor(phase);
    }
    private static double terraceCurve(double q){
        if(q<.21)return .43*q/.21;
        if(q<.76)return .43;
        return .43+.57*(q-.76)/.24;
    }
    private static double benchWeight(double q){
        return smooth(clamp((q-.17)/.09))*smooth(clamp((.81-q)/.10));
    }
    private static boolean onShelf(Plan p,int x,int z,double d){
        double t=1-d/p.radius(),q=spiralPhase(p,x,z,d);
        return t>.065&&t<.86&&q>.22&&q<.75;
    }
    private static double crest(Plan p,int x,int z,double t){
        double phase=(columnHash(p.x(),p.z())%628)/100.0;
        double best=0;
        for(int i=0;i<3;i++){
            double a=phase+i*2.12;
            double offset=p.radius()*(i==0?.12:i==1?.22:.18);
            double dx=x-p.x()-Math.cos(a)*offset,dz=z-p.z()-Math.sin(a)*offset;
            double along=dx*Math.cos(a)+dz*Math.sin(a),across=-dx*Math.sin(a)+dz*Math.cos(a);
            double length=p.radius()*.23,width=p.radius()*(i==1?.085:.115);
            double ridge=(i==0?30:i==1?34:27)*Math.exp(-along*along/(length*length)-across*across/(width*width));
            best=Math.max(best,ridge);
        }
        return best*smooth(clamp((t-.53)/.30));
    }
    private static double mountainHeight(Plan p,int x,int z,double d){
        double t=clamp(1-d/p.radius()),q=spiralPhase(p,x,z,d);
        double fade=smooth(clamp(t/.08))*smooth(clamp((1-t)/.14));
        double profile=t+fade*(terraceCurve(q)-q)/3;
        double bench=benchWeight(q)*fade;
        double rough=noise(x,z,100,0x72d9L)*9+noise(x,z,36,0x268bL)*4.3;
        double fine=noise(x,z,14,0x7f31L);
        double edge=smooth(clamp(t*10));
        return p.y()+p.rise()*profile+edge*(rough*(1-.79*bench)+fine*(1.15-.8*bench))
                +crest(p,x,z,t)*(1-.83*bench);
    }
    private static double tarnDistance(Plan p,int x,int z){
        return p.tarn()==null?Double.MAX_VALUE:Math.hypot(x-p.tarn().x(),z-p.tarn().z());
    }
    private static boolean inTarn(Plan p,int x,int z,int margin){
        return p.tarn()!=null&&tarnDistance(p,x,z)<=p.tarn().radius()+margin;
    }
    // Fit a lake on an existing broad lower/middle shelf, never at the summit.
    // Water is below the lowest sampled bank so there is no raised circular rim.
    private static Tarn chooseTarn(Plan p){
        Tarn best=null;double bestScore=Double.POSITIVE_INFINITY;
        int radius=20;
        for(int i=0;i<48;i++){
            double a=i*Math.PI/24;
            for(double t=.18;t<=.50;t+=.025){
                int x=p.x()+(int)Math.round(Math.cos(a)*p.radius()*(1-t));
                int z=p.z()+(int)Math.round(Math.sin(a)*p.radius()*(1-t));
                double d=mountainDistance(p,x,z),q=spiralPhase(p,x,z,d);
                if(!onShelf(p,x,z,d)||q<.32||q>.64)continue;
                double center=mountainHeight(p,x,z,d),min=center,max=center;
                for(int[] offset:RING){
                    double len=Math.hypot(offset[0],offset[1]);
                    int sx=x+(int)Math.round(offset[0]*(radius+4)/len);
                    int sz=z+(int)Math.round(offset[1]*(radius+4)/len);
                    double cy=mountainHeight(p,sx,sz,mountainDistance(p,sx,sz));
                    min=Math.min(min,cy);max=Math.max(max,cy);
                }
                double score=max-min+Math.abs(q-.48)*4;
                if(max-min<=8&&score<bestScore&&min>p.y()+12){
                    bestScore=score;best=new Tarn(x,z,(int)Math.floor(min)-1,radius);
                }
            }
        }
        if(best!=null)com.mojang.logging.LogUtils.getLogger().debug("Northern alpine tarn center {},{},{} radius {}",best.x(),best.water(),best.z(),best.radius());
        return best;
    }
    private static boolean shapeTarn(WorldGenLevel level,Plan p,int x,int z,double d,int actual){
        Tarn lake=p.tarn();int water=lake.water();
        int bed=water-(int)Math.round(2+5*(1-d/lake.radius()));
        if(!safeColumn(level,x,z,Math.min(actual,bed)-2,Math.max(actual,water)))return false;
        for(int y=actual;y>water;y--)set(level,x,y,z,Blocks.AIR.defaultBlockState());
        long detail=columnHash(x,z);
        for(int y=Math.min(actual+1,bed-1);y<=bed;y++)
            set(level,x,y,z,(y==bed&&detail%3==0?Blocks.GRAVEL:Blocks.CLAY).defaultBlockState());
        for(int y=bed+1;y<water;y++)set(level,x,y,z,Blocks.WATER.defaultBlockState());
        set(level,x,water,z,Blocks.ICE.defaultBlockState());
        BlockPos plant=new BlockPos(x,bed+1,z);
        if(water-bed>=4&&detail%7==0&&Blocks.SEAGRASS.defaultBlockState().canSurvive(level,plant))
            level.setBlock(plant,Blocks.SEAGRASS.defaultBlockState(),2);
        if(water-bed>=5&&detail%299==0){
            var salmon=net.minecraft.world.entity.EntityType.SALMON.create(level.getLevel());
            if(salmon!=null){salmon.moveTo(x+.5,water-2,z+.5,0,0);level.addFreshEntity(salmon);}
        }
        return true;
    }
    private static boolean shapeMountain(WorldGenLevel level,Plan p,int x,int z,double d){
        int actual=top(level,x,z).getY();
        double t=1-d/p.radius(),td=tarnDistance(p,x,z);
        if(p.tarn()!=null&&td<=p.tarn().radius())return shapeTarn(level,p,x,z,td,actual);
        int target=d<=p.radius()?(int)Math.round(mountainHeight(p,x,z,d)):
                blend(p.y(),actual,smooth(clamp((d-p.radius())/p.apron())));
        if(inTarn(p,x,z,7)){
            int shore=p.tarn().water()+1;
            target=Math.max(shore,blend(shore,target,smooth(clamp((td-p.tarn().radius())/7))));
        }
        target=Math.min(level.getMaxBuildHeight()-12,target);
        int from=Math.min(actual,target-4)-1,to=Math.max(actual,target);
        if(!safeColumn(level,x,z,from,to))return false;
        long salt=columnHash(p.x(),p.z())&0xffffL;
        double seam=noise(x,z,37,salt)+.40*noise(x,z,15,salt+544);
        double rock=noise(x,z,28,salt+44)+.42*noise(x,z,11,salt+62);
        BlockState stone=seam>.53?Blocks.ANDESITE.defaultBlockState():seam<-.58?Blocks.TUFF.defaultBlockState():seam<-.28?Blocks.DIORITE.defaultBlockState():seam>.26?Blocks.GRANITE.defaultBlockState():Blocks.STONE.defaultBlockState();
        boolean exposed=t>.08&&!onShelf(p,x,z,d)&&rock>(t>.78?.35:.68)&&!inTarn(p,x,z,8);
        for(int y=actual;y>target;y--)set(level,x,y,z,Blocks.AIR.defaultBlockState());
        for(int y=actual+1;y<target-3;y++)set(level,x,y,z,y>=target-8?stone:Blocks.STONE.defaultBlockState());
        // Build snow above a proper dirt horizon, with occasional stone outcrops.
        for(int y=target-3;y<target;y++)set(level,x,y,z,exposed?stone:Blocks.DIRT.defaultBlockState());
        BlockState cap=Blocks.SNOW_BLOCK.defaultBlockState();
        if(exposed)cap=rock>.99&&t>.8?Blocks.PACKED_ICE.defaultBlockState():rock>.90?Blocks.GRAVEL.defaultBlockState():stone;
        set(level,x,target,z,cap);return true;
    }
}
