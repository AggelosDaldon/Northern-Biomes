package com.daldon.northernbiomes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.EnumSet;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.server.level.ServerLevel;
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
    private static final int CELL=320, LAKE_REACH=150;
    private static final int MOUNTAIN_CELL=1408, MOUNTAIN_RADIUS=470, MOUNTAIN_APRON=76;
    // The asymmetric footprint can extend across a planning-cell boundary.
    private static final int MOUNTAIN_REACH=840;
    private static final int[][] RING={{1,0},{1,1},{0,1},{-1,1},{-1,0},{-1,-1},{0,-1},{1,-1}};
    private record Tarn(int x,int z,int water,int radius){}
    private record StreamCell(int water,int bed,int bank,boolean channel,double distance,boolean drop){}
    private record StreamNode(int x,int z,int water){}
    private record Outlet(int x,int z,int water,boolean river){}
    private record Plan(int x,int z,int radius,int apron,int y,int rise,boolean lake,boolean frozenLake,Tarn tarn,Map<Long,StreamCell> stream,AlpineLayout.Layout layout){}
    private static final class Cache {
        final ConcurrentHashMap<Long,Optional<Plan>> lake=new ConcurrentHashMap<>();
        final ConcurrentHashMap<Long,Optional<Plan>> warmLake=new ConcurrentHashMap<>();
        final ConcurrentHashMap<Long,Integer> deepHeight=new ConcurrentHashMap<>();
        // Keep cheap center candidates distinct from full trail/cave/watershed plans.
        final ConcurrentHashMap<Long,Optional<Plan>> mountain=new ConcurrentHashMap<>();
        final ConcurrentHashMap<Long,Plan> detailedMountain=new ConcurrentHashMap<>();
        final ConcurrentHashMap<Long,Integer> surfaceProbes=new ConcurrentHashMap<>();
        final ConcurrentHashMap<Long,Integer> floorProbes=new ConcurrentHashMap<>();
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
    private record Terrain(ChunkGenerator chunkGenerator, ServerLevel level, RandomState state){}
    private static Terrain terrain(FeaturePlaceContext<NoneFeatureConfiguration> ctx){
        return new Terrain(ctx.chunkGenerator(),ctx.level().getLevel(),state(ctx));
    }
    private static Plan plan(Terrain ctx,int cellX,int cellZ){
        RandomState state=ctx.state();Cache cache=cache(state);
        trimCellCache(cache.mountain,cellX,cellZ,1024,12);
        return cache.mountain.computeIfAbsent(key(cellX,cellZ),k->Optional.ofNullable(findMountainPlan(ctx,state,cellX,cellZ))).orElse(null);
    }
    private static Plan lakePlan(FeaturePlaceContext<NoneFeatureConfiguration> ctx,int cx,int cz,boolean frozen){
        RandomState state=state(ctx);Cache cache=cache(state);
        var map=frozen?cache.lake:cache.warmLake;
        trimCellCache(map,cx,cz,1024,12);
        return map.computeIfAbsent(key(cx,cz),k->Optional.ofNullable(findLakePlan(ctx,state,cx,cz,frozen))).orElse(null);
    }
    // Evict distant entries only, never dump all the expensive plans at once.
    private static void trimCellCache(ConcurrentHashMap<Long,?> map,int x,int z,int limit,int keep){
        if(map.size()<=limit)return;
        map.keySet().removeIf(k->Math.abs((long)(int)(k>>32)-x)>keep||Math.abs((long)k.intValue()-z)>keep);
    }
    // Decide overlap from lightweight center plans. Only build the expensive
    // watershed, trails, caves and glades for an active nearby massif.
    private static Plan activeMountain(FeaturePlaceContext<NoneFeatureConfiguration> ctx,int cx,int cz){
        Plan p=activeCenter(terrain(ctx),cx,cz);
        if(p==null)return null;
        Cache c=cache(state(ctx));
        trimCellCache(c.detailedMountain,cx,cz,36,3);
        return c.detailedMountain.computeIfAbsent(key(cx,cz),k->detailMountain(ctx,state(ctx),p));
    }
    private static Plan activeCenter(Terrain ctx,int cx,int cz){
        Plan p=plan(ctx,cx,cz);
        if(p==null)return null;
        Cache c=cache(ctx.state());
        trimCellCache(c.active,cx,cz,1024,12);
        boolean active=c.active.computeIfAbsent(key(cx,cz),k->{
            long priority=columnHash(p.x(),p.z());
            for(int i=cx-1;i<=cx+1;i++)for(int j=cz-1;j<=cz+1;j++){
                if(i==cx&&j==cz)continue;
                // No possible center in this cell can compete outside 1.7 radii.
                int gx=Math.max(0,Math.abs(p.x()-(i*MOUNTAIN_CELL+MOUNTAIN_CELL/2))-MOUNTAIN_CELL/2);
                int gz=Math.max(0,Math.abs(p.z()-(j*MOUNTAIN_CELL+MOUNTAIN_CELL/2))-MOUNTAIN_CELL/2);
                if(Math.hypot(gx,gz)>=p.radius()*1.7)continue;
                Plan q=plan(ctx,i,j);
                if(q==null||Math.hypot(p.x()-q.x(),p.z()-q.z())>=p.radius()*1.7)continue;
                long other=columnHash(q.x(),q.z());
                if(other>priority||other==priority&&key(i,j)>key(cx,cz))return false;
            }
            return true;
        });
        return active?p:null;
    }

    /** Reject new surface sites before references and terrain adaptation.
     * Same seed, height accessor, climate and overlap priority as the feature.
     * No neighboring chunks, stream, cave or forest plans needed at this step.
     */
    public static boolean conflictsWithMassif(StructureStart start,ChunkGenerator generator,RandomState state,long seed){
        if(start.getStructure().step()!=GenerationStep.Decoration.SURFACE_STRUCTURES)return false;
        var server=net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if(server==null)return false;
        ServerLevel level=server.overworld();
        if(level==null||level.getChunkSource().randomState()!=state||level.getSeed()!=seed
                ||level.getChunkSource().getGenerator()!=generator)return false;
        Terrain ctx=new Terrain(generator,level,state);
        BoundingBox b=start.getBoundingBox();
        boolean village=level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .getTag(net.minecraft.tags.StructureTags.VILLAGE)
                .map(tag->tag.stream().anyMatch(h->h.value()==start.getStructure())).orElse(false);
        int buffer=village?256:64;
        int minX=b.minX()-buffer,maxX=b.maxX()+buffer,minZ=b.minZ()-buffer,maxZ=b.maxZ()+buffer;
        for(int i=Math.floorDiv(minX-MOUNTAIN_REACH,MOUNTAIN_CELL);i<=Math.floorDiv(maxX+MOUNTAIN_REACH,MOUNTAIN_CELL);i++)
            for(int j=Math.floorDiv(minZ-MOUNTAIN_REACH,MOUNTAIN_CELL);j<=Math.floorDiv(maxZ+MOUNTAIN_REACH,MOUNTAIN_CELL);j++){
                Plan raw=plan(ctx,i,j);
                if(raw==null)continue;
                int dx=Math.max(0,Math.max(minX-raw.x(),raw.x()-maxX));
                int dz=Math.max(0,Math.max(minZ-raw.z(),raw.z()-maxZ));
                if(Math.hypot(dx,dz)>MOUNTAIN_REACH||activeCenter(ctx,i,j)==null)continue;
                for(int x=minX;x<=maxX;x+=8)for(int z=minZ;z<=maxZ;z+=8){
                    if(mountainDistance(raw,x,z)<=raw.radius()+raw.apron()+8)return true;
                }
            }
        return false;
    }
    private static Holder<Biome> sample(FeaturePlaceContext<NoneFeatureConfiguration> ctx,RandomState state,int x,int y,int z){
        return ctx.chunkGenerator().getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x),QuartPos.fromBlock(y),QuartPos.fromBlock(z),state.sampler());
    }
    private static Holder<Biome> sample(Terrain ctx,RandomState state,int x,int y,int z){
        return ctx.chunkGenerator().getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x),QuartPos.fromBlock(y),QuartPos.fromBlock(z),state.sampler());
    }
    private static int height(Terrain ctx,RandomState state,int x,int z){
        return cachedHeight(ctx,state,x,z,false);
    }
    private static int height(FeaturePlaceContext<NoneFeatureConfiguration> ctx,RandomState state,int x,int z){
        return cachedHeight(ctx,state,x,z,false);
    }
    private static int cachedHeight(FeaturePlaceContext<NoneFeatureConfiguration> ctx,RandomState state,int x,int z,boolean floor){
        return cachedHeight(terrain(ctx),state,x,z,floor);
    }
    private static int cachedHeight(Terrain ctx,RandomState state,int x,int z,boolean floor){
        var map=floor?cache(state).floorProbes:cache(state).surfaceProbes;
        // Exact generator sampling, independent of which neighboring chunks
        // have already generated. Bound memory without discarding local probes.
        long id=key(x,z);Integer existing=map.get(id);
        if(existing!=null)return existing;
        if(map.size()>65536){
            synchronized(map){
                if(map.size()>65536){
                    map.keySet().removeIf(k->Math.abs((long)(int)(k>>32)-x)>3072||Math.abs((long)k.intValue()-z)>3072);
                    // In a dense area evict a bounded batch, not the whole cache.
                    if(map.size()>60000){
                        int n=8192;
                        for(Long k:map.keySet()){map.remove(k);if(--n==0)break;}
                    }
                }
            }
        }
        var type=floor?Heightmap.Types.OCEAN_FLOOR_WG:Heightmap.Types.WORLD_SURFACE_WG;
        return map.computeIfAbsent(id,k->ctx.chunkGenerator().getBaseHeight(x,z,type,ctx.level(),state)-1);
    }
    private static boolean mountainBiome(Holder<Biome> b){return b.is(NorthernBiomes.NORDIC_MOUNTAINS);}
    private static boolean lakeBiome(Holder<Biome> b,boolean frozen){return b.is(frozen?NorthernBiomes.GLACIAL_LAKES:NorthernBiomes.NORDIC_LAKE);}
    private static boolean cold(Holder<Biome> b){
        return NorthernBiomes.frosted(b)||b.is(Biomes.SNOWY_PLAINS)||b.is(Biomes.SNOWY_TAIGA)||b.is(Biomes.FROZEN_RIVER)
                ||b.is(Biomes.GROVE)||b.is(Biomes.SNOWY_SLOPES)||b.is(Biomes.SNOWY_BEACH)||b.is(Biomes.ICE_SPIKES)||b.is(Biomes.FROZEN_PEAKS);
    }
    private static boolean river(Holder<Biome> b){return b.is(Biomes.RIVER)||b.is(Biomes.FROZEN_RIVER);}
    private static boolean ocean(Holder<Biome> b){
        return b.is(net.minecraft.tags.BiomeTags.IS_OCEAN)||b.is(net.minecraft.tags.BiomeTags.IS_DEEP_OCEAN);
    }
    private record MountainSite(int x,int z,int climate){}
    private static Plan findMountainPlan(Terrain ctx,RandomState state,int cellX,int cellZ){
        int originX=cellX*MOUNTAIN_CELL,originZ=cellZ*MOUNTAIN_CELL,sea=ctx.chunkGenerator().getSeaLevel();
        var random=new Random(ctx.level().getSeed()^key(cellX,cellZ)^0xa87ce8d1L);
        List<MountainSite> sites=new ArrayList<>();
        // Climate checks do not build a vertical noise column. Rank candidates
        // using cold inland coverage before probing any actual terrain height.
        for(int dx=24;dx<=MOUNTAIN_CELL-24;dx+=40)for(int dz=24;dz<=MOUNTAIN_CELL-24;dz+=40){
            int x=originX+dx,z=originZ+dz;
            if(!mountainBiome(sample(ctx,state,x,112,z))&&!mountainBiome(sample(ctx,state,x,84,z))
                    &&!mountainBiome(sample(ctx,state,x,144,z)))continue;
            int score=0,land=0;
            for(int[] d:RING){
                double length=Math.hypot(d[0],d[1]);
                int sx=x+(int)Math.round(d[0]*MOUNTAIN_RADIUS*.78/length),sz=z+(int)Math.round(d[1]*MOUNTAIN_RADIUS*.78/length);
                var b=sample(ctx,state,sx,sea+32,sz);
                if(!ocean(b))land++;
                if(mountainBiome(b))score+=9;
                else if(cold(b))score+=3;
            }
            if(land>=6)sites.add(new MountainSite(x,z,score+land*2));
        }
        Collections.shuffle(sites,random);
        sites.sort(java.util.Comparator.comparingInt(MountainSite::climate).reversed());
        // Tectonic's getBaseHeight constructs a very expensive NoiseChunk.
        // Never exhaustively try hundreds of sites; prioritize geographically
        // distinct candidates and accept the first truly suitable terrain.
        List<MountainSite> tried=new ArrayList<>();
        int centers=0,rimSets=0;
        for(MountainSite site:sites){
            if(centers>=10||rimSets>=3)break;
            int x=site.x(),z=site.z();
            boolean clustered=false;
            for(MountainSite a:tried)if(Math.hypot(x-a.x(),z-a.z())<112){clustered=true;break;}
            if(clustered)continue;
            tried.add(site);centers++;
            int center=height(ctx,state,x,z);
            if(center<sea-2||!mountainBiome(sample(ctx,state,x,center,z)))continue;
            int radius=MOUNTAIN_RADIUS,apron=MOUNTAIN_APRON;
            int min=center,max=center,eligible=1;
            List<Integer> rims=new ArrayList<>();
            rimSets++;
            for(int[] d:RING){
                double length=Math.hypot(d[0],d[1]);
                int sx=x+(int)Math.round(d[0]*radius*.78/length),sz=z+(int)Math.round(d[1]*radius*.78/length);
                int y=height(ctx,state,sx,sz);rims.add(y);min=Math.min(min,y);max=Math.max(max,y);
                var b=sample(ctx,state,sx,y,sz);
                if(!ocean(b))eligible++;
                if(max-min>155||min<sea-9)break;
            }
            if(rims.size()!=8||eligible<6||max-min>155||min<sea-9)continue;
            Collections.sort(rims);
            int base=Math.max(sea+2,(rims.get(3)+rims.get(4))/2);
            int rise=Math.min(188,Math.max(158,center-base+82));
            rise=Math.min(rise,ctx.level().getMaxBuildHeight()-base-34);
            if(rise<100||base+rise+8>=ctx.level().getMaxBuildHeight())continue;
            return new Plan(x,z,radius,apron,base,rise,false,false,null,Map.of(),AlpineLayout.Layout.EMPTY);
        }
        return null;
    }
    private static Plan detailMountain(FeaturePlaceContext<NoneFeatureConfiguration> ctx,RandomState state,Plan best){
        long started=System.nanoTime();
        {
            Tarn tarn=chooseTarn(best);
            Plan withTarn=new Plan(best.x(),best.z(),best.radius(),best.apron(),best.y(),best.rise(),false,false,tarn,Map.of(),AlpineLayout.Layout.EMPTY);
            Plan watershed=new Plan(best.x(),best.z(),best.radius(),best.apron(),best.y(),best.rise(),false,false,tarn,chooseStream(ctx,state,withTarn),AlpineLayout.Layout.EMPTY);
            AlpineLayout.Layout layout=AlpineLayout.plan(ctx.level().getSeed(),watershed.x(),watershed.z(),watershed.radius(),new AlpineLayout.Terrain(){
                @Override public double height(int x,int z){return mountainSurface(watershed,x,z,mountainDistance(watershed,x,z));}
                @Override public double offset(int x,int z){return trailOffset(watershed,x,z,mountainDistance(watershed,x,z));}
                @Override public boolean shelf(int x,int z){return onShelf(watershed,x,z,mountainDistance(watershed,x,z));}
                @Override public double boundary(int x,int z){
                    double d=mountainDistance(watershed,x,z);
                    double margin=Math.min(d-watershed.radius()*.13,watershed.radius()*.94-d);
                    if(watershed.tarn()!=null)margin=Math.min(margin,tarnDistance(watershed,x,z)-watershed.tarn().radius()-12);
                    return smooth(clamp((margin-1)/19));
                }
                @Override public boolean safeLand(int x,int z,int margin){
                    double d=mountainDistance(watershed,x,z);
                    if(d<watershed.radius()*.13+margin||d>watershed.radius()*.94-margin||inTarn(watershed,x,z,margin+12))return false;
                    if(watershed.stream().containsKey(key(x,z)))return false;
                    if(margin>1)for(int[] v:RING)if(watershed.stream().containsKey(key(x+v[0]*margin,z+v[1]*margin)))return false;
                    return true;
                }
            });
            best=new Plan(watershed.x(),watershed.z(),watershed.radius(),watershed.apron(),watershed.y(),watershed.rise(),false,false,tarn,watershed.stream(),layout);
            com.mojang.logging.LogUtils.getLogger().info("Northern large mountain plan center {},{},{} diameter {}, branches {}, ice caves {}, details {} ms",best.x(),best.y(),best.z(),2*best.radius()+1,layout.branches(),layout.caveCount(),(System.nanoTime()-started)/1_000_000);
        }
        return best;
    }
    private record LakeSite(int x,int z,int radius,int climateScore){}
    private static boolean compatibleLakeShore(Holder<Biome> b,boolean frozen){
        if(ocean(b)||mountainBiome(b)||b.is(Biomes.BEACH)||b.is(Biomes.SNOWY_BEACH)||b.is(Biomes.STONY_SHORE))return false;
        if(river(b))return frozen||!b.is(Biomes.FROZEN_RIVER);
        return frozen?cold(b):!cold(b);
    }
    /** Find a broad lake in the actual biome, including biome patches on the edge
     * of a planning cell. A narrower valley can have a medium basin instead of
     * silently skipping the whole biome. Only one candidate of each climate
     * per cell is retained, and adjacent plans are de-duplicated. */
    private static Plan findLakePlan(FeaturePlaceContext<NoneFeatureConfiguration> ctx,RandomState state,int cx,int cz,boolean frozen){
        int ox=cx*CELL,oz=cz*CELL,sea=ctx.chunkGenerator().getSeaLevel();
        List<LakeSite> sites=new ArrayList<>();
        for(int x=ox+4;x<ox+CELL;x+=12)for(int z=oz+4;z<oz+CELL;z+=12){
            if(!lakeBiome(sample(ctx,state,x,sea+10,z),frozen)&&!lakeBiome(sample(ctx,state,x,sea+30,z),frozen))continue;
            int matching=0,compatible=0;
            // Rate climate before expensive terrain height calls. Smaller fallback
            // radii are used only if a full basin will not fit.
            for(int radius:new int[]{76,60,46,32}){
                matching=0;compatible=0;
                for(int[] d:RING){
                    double len=Math.hypot(d[0],d[1]);
                    int sx=x+(int)Math.round(d[0]*radius/len),sz=z+(int)Math.round(d[1]*radius/len);
                    var b=sample(ctx,state,sx,sea+10,sz);
                    if(lakeBiome(b,frozen))matching++;
                    if(compatibleLakeShore(b,frozen))compatible++;
                }
                if(compatible>=7&&matching>=(radius>=60?4:2)){
                    sites.add(new LakeSite(x,z,radius,radius*3+matching*13+compatible*4));
                }
            }
        }
        if(sites.isEmpty())return null;
        var random=new Random(ctx.level().getSeed()^key(cx,cz)^(frozen?0x27b2c9e6L:0xa36c5b31L));
        Collections.shuffle(sites,random);
        sites.sort(java.util.Comparator.comparingInt(LakeSite::climateScore).reversed());
        List<Plan> nearbyMountains=new ArrayList<>();
        for(int i=Math.floorDiv(ox-MOUNTAIN_REACH-LAKE_REACH,MOUNTAIN_CELL);i<=Math.floorDiv(ox+CELL+MOUNTAIN_REACH+LAKE_REACH,MOUNTAIN_CELL);i++)
            for(int k=Math.floorDiv(oz-MOUNTAIN_REACH-LAKE_REACH,MOUNTAIN_CELL);k<=Math.floorDiv(oz+CELL+MOUNTAIN_REACH+LAKE_REACH,MOUNTAIN_CELL);k++){
                Plan raw=plan(terrain(ctx),i,k);
                if(raw==null||Math.hypot(Math.max(0,Math.abs(ox+CELL/2-raw.x())-CELL/2),Math.max(0,Math.abs(oz+CELL/2-raw.z())-CELL/2))>MOUNTAIN_REACH+LAKE_REACH)continue;
                Plan m=activeMountain(ctx,i,k);if(m!=null)nearbyMountains.add(m);
            }
        Plan best=null;int bestScore=Integer.MIN_VALUE;
        Map<Integer,Integer> checkedByRadius=new HashMap<>();
        Map<Integer,Integer> basinChecks=new HashMap<>();
        for(LakeSite site:sites){
            int x=site.x(),z=site.z(),radius=site.radius(),apron=radius>=60?24:16;
            if(checkedByRadius.getOrDefault(radius,0)>=(best==null?5:1))continue;
            // Do not carve across an active mountain core or its watershed.
            // Unlike the old all-or-nothing exclusion, a compatible outer
            // foothill may contain a lake.
            boolean overlap=false;
            for(Plan m:nearbyMountains){
                if(Math.hypot(x-m.x(),z-m.z())>MOUNTAIN_REACH+LAKE_REACH)continue;
                if(mountainDistance(m,x,z)<m.radius()+radius+apron*.65){overlap=true;break;}
                // Test the footprint, not just eight rim points; a stream can
                // run through the middle without touching a sampled rim point.
                if(m.stream().isEmpty())continue;
                int reach=(int)Math.ceil((radius+apron)*1.35);
                for(int dx=-reach;dx<=reach&&!overlap;dx+=3)for(int dz=-reach;dz<=reach;dz+=3){
                    if(m.stream().containsKey(key(x+dx,z+dz))
                            &&basinDistance(x,z,radius,x+dx,z+dz)<=radius+apron+3){overlap=true;break;}
                }
                if(overlap)break;
            }
            if(overlap)continue;
            // Reserve a separate terrain-probe budget for each radius so
            // rejected giant sites cannot consume every smaller fallback.
            checkedByRadius.merge(radius,1,Integer::sum);
            int center=height(ctx,state,x,z),min=center,max=center,match=1;
            if(center<sea-2||!lakeBiome(sample(ctx,state,x,center,z),frozen))continue;
            for(int[] d:RING){
                double len=Math.hypot(d[0],d[1]);
                int a=x+(int)Math.round(d[0]*radius/len),b=z+(int)Math.round(d[1]*radius/len);
                int y=height(ctx,state,a,b);min=Math.min(min,y);max=Math.max(max,y);
                if(lakeBiome(sample(ctx,state,a,y,b),frozen))match++;
            }
            int relief=max-min;
            if(relief>Math.max(23,radius/2)||min<sea-4)continue;
            int score=site.climateScore()+match*5-relief*3;
            if(score<=bestScore)continue;
            if(basinChecks.getOrDefault(radius,0)>=2)continue;
            basinChecks.merge(radius,1,Integer::sum);
            int water=lakeLevel(ctx,state,x,z,radius,Math.min(min-1,center-1),frozen);
            if(water==Integer.MIN_VALUE)continue;
            bestScore=score;best=new Plan(x,z,radius,apron,water,0,true,frozen,null,Map.of(),AlpineLayout.Layout.EMPTY);
            if(radius>=60||relief<6&&match>=6)break;
        }
        if(best!=null)com.mojang.logging.LogUtils.getLogger().debug("Northern {} lake plan center {},{},{} diameter {}",frozen?"glacial":"nordic",best.x(),best.y(),best.z(),2*best.radius()+1);
        return best;
    }
    private static double basinDistance(int cx,int cz,int radius,int x,int z){
        double dx=x-cx,dz=z-cz,angle=Math.atan2(dz,dx);
        long salt=columnHash(cx,cz)&0xffffL;double phase=(salt%628)/100.0;
        double outline=1+.14*Math.cos(2*angle+phase)+.055*Math.cos(3*angle-phase)+.045*Math.sin(5*angle+phase);
        outline+=.07*noise(x,z,Math.max(7,radius/3),salt+129);
        return Math.hypot(dx,dz)/outline;
    }
    private static double lakeDistance(Plan p,int x,int z){return basinDistance(p.x(),p.z(),p.radius(),x,z);}
    private static int lakeLevel(FeaturePlaceContext<NoneFeatureConfiguration> ctx,RandomState state,int x,int z,int r,int initial,boolean frozen){
        int sea=ctx.chunkGenerator().getSeaLevel(),lowest=initial+1,edge=(int)Math.ceil(r*1.35);
        boolean connectedWater=false;int incompatible=0,samples=0;
        int grid=r>=60?12:8;
        for(int dx=-edge;dx<=edge;dx+=grid)for(int dz=-edge;dz<=edge;dz+=grid){
            int a=x+dx,b=z+dz;double d=basinDistance(x,z,r,a,b);
            if(d>r+5||d<r-9&&Math.floorMod(dx+edge,grid*2)!=0&&Math.floorMod(dz+edge,grid*2)!=0)continue;
            int y=height(ctx,state,a,b);var biome=sample(ctx,state,a,y,b);
            // Existing inland rivers and pools can join the basin at the
            // native waterline; ocean and coast remain forbidden.
            if(ocean(biome)||biome.is(Biomes.BEACH)||biome.is(Biomes.SNOWY_BEACH))return Integer.MIN_VALUE;
            samples++;
            if(!compatibleLakeShore(biome,frozen))incompatible++;
            if(y<=sea+1){
                int floor=cachedHeight(ctx,state,a,b,true);
                if(y>=sea-2&&floor<sea-1)connectedWater=true;
                if(y<sea-4)return Integer.MIN_VALUE;
            }
            if(d>=r-7)lowest=Math.min(lowest,y);
        }
        if(incompatible*10>samples)return Integer.MIN_VALUE;
        if(connectedWater)return lowest>=sea-3?sea-1:Integer.MIN_VALUE;
        int water=lowest-1;
        return water<sea-8?Integer.MIN_VALUE:water;
    }
    private static double lakeReach(Plan p){return (p.radius()+p.apron())*1.35;}
    private static boolean winsLake(Plan a,Plan b){
        if(a.radius()!=b.radius())return a.radius()>b.radius();
        long ha=columnHash(a.x(),a.z()),hb=columnHash(b.x(),b.z());
        if(ha!=hb)return ha>hb;
        if(a.x()!=b.x())return a.x()>b.x();
        if(a.z()!=b.z())return a.z()>b.z();
        return a.frozenLake()&&!b.frozenLake();
    }
    private static Plan activeLake(FeaturePlaceContext<NoneFeatureConfiguration> ctx,int cx,int cz,boolean frozen){
        Plan p=lakePlan(ctx,cx,cz,frozen);if(p==null)return null;
        for(int i=cx-1;i<=cx+1;i++)for(int j=cz-1;j<=cz+1;j++)for(boolean other:new boolean[]{true,false}){
            if(i==cx&&j==cz&&other==frozen)continue;
            Plan q=lakePlan(ctx,i,j,other);
            if(q!=null&&Math.hypot(q.x()-p.x(),q.z()-p.z())<lakeReach(p)+lakeReach(q)+8&&winsLake(q,p))return null;
        }
        return p;
    }
    private static List<Plan> lakesFor(FeaturePlaceContext<NoneFeatureConfiguration> ctx,int x,int z,int margin){
        List<Plan> result=new ArrayList<>();
        int reach=LAKE_REACH+margin;
        for(int i=Math.floorDiv(x-reach,CELL);i<=Math.floorDiv(x+15+reach,CELL);i++)
            for(int j=Math.floorDiv(z-reach,CELL);j<=Math.floorDiv(z+15+reach,CELL);j++)for(boolean frozen:new boolean[]{true,false}){
                // Filter before checking neighboring plan priority.
                Plan p=lakePlan(ctx,i,j,frozen);
                if(p==null||Math.hypot(Math.max(0,Math.abs(x+8-p.x())-8),Math.max(0,Math.abs(z+8-p.z())-8))>lakeReach(p)+margin)continue;
                if(activeLake(ctx,i,j,frozen)!=null)result.add(p);
            }
        return result;
    }
    private static Plan dominantLake(List<Plan> plans,int x,int z){
        Plan best=null;double score=Double.POSITIVE_INFINITY;
        for(Plan p:plans){
            double d=lakeDistance(p,x,z);
            if(d>p.radius()+p.apron()+32)continue;
            double v=d/p.radius();
            if(v<score){score=v;best=p;}
        }
        return best;
    }
    static boolean nearLargeLake(FeaturePlaceContext<NoneFeatureConfiguration> ctx,int x,int z,int margin){
        if(!ctx.level().getLevel().dimension().equals(Level.OVERWORLD))return false;
        return lakesFor(ctx,x,z,margin).stream().anyMatch(p->lakeDistance(p,x,z)<=p.radius()+p.apron()+margin);
    }
    private static boolean replaceableNatural(BlockState s){
        return s.isAir()||!s.getFluidState().isEmpty()||s.canBeReplaced()||s.is(BlockTags.DIRT)||s.is(BlockTags.BASE_STONE_OVERWORLD)
                ||foliage(s)||s.is(Blocks.MOSSY_COBBLESTONE)||s.is(Blocks.COBBLESTONE)||s.is(Blocks.MOSS_BLOCK)||s.is(Blocks.MOSS_CARPET)||s.is(Blocks.POINTED_DRIPSTONE)||s.is(Blocks.DRIPSTONE_BLOCK)||s.is(Blocks.GLOW_LICHEN)||s.is(Blocks.CALCITE)
                ||s.is(Blocks.SNOW_BLOCK)||s.is(Blocks.SNOW)||s.is(Blocks.STONE)||s.is(Blocks.GRAVEL)||s.is(Blocks.SAND)
                ||s.is(Blocks.CLAY)||s.is(Blocks.ICE)||s.is(Blocks.PACKED_ICE)||s.is(Blocks.BLUE_ICE)||s.is(Blocks.SANDSTONE)
                ||s.is(Blocks.ANDESITE)||s.is(Blocks.DIORITE)||s.is(Blocks.GRANITE)||s.is(Blocks.TUFF)
                ||s.is(BlockTags.COAL_ORES)||s.is(BlockTags.IRON_ORES)||s.is(BlockTags.COPPER_ORES)
                ||s.is(BlockTags.GOLD_ORES)||s.is(BlockTags.REDSTONE_ORES)||s.is(BlockTags.LAPIS_ORES)||s.is(BlockTags.DIAMOND_ORES)||s.is(BlockTags.EMERALD_ORES);
    }
    private static boolean foliage(BlockState s){
        return s.is(BlockTags.LEAVES)||s.is(BlockTags.LOGS)||s.getBlock() instanceof net.minecraft.world.level.block.BushBlock
                ||s.is(NorthernBiomes.GRASS.get())||s.is(NorthernBiomes.SHRUB.get())||s.is(Blocks.SNOW);
    }
    private static int highest(WorldGenLevel level,int x,int z){
        return Math.max(level.getHeight(Heightmap.Types.WORLD_SURFACE_WG,x,z),
                level.getHeight(Heightmap.Types.WORLD_SURFACE,x,z))-1;
    }
    // WG and final heightmaps are not always maintained at the same chunk status.
    // Read the actual states, not the heightmap estimate of a branch or plant.
    static BlockPos ground(WorldGenLevel level,int x,int z){
        return groundFrom(level,x,z,highest(level,x,z));
    }
    private static BlockPos groundFrom(WorldGenLevel level,int x,int z,int ceiling){
        int y=Math.min(level.getMaxBuildHeight()-1,ceiling);
        BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos(x,y,z);
        while(y>level.getMinBuildHeight()){
            pos.set(x,y,z);BlockState state=level.getBlockState(pos);
            if(!state.isAir()&&!foliage(state)&&(!state.canBeReplaced()||!state.getFluidState().isEmpty()))return pos.immutable();
            y--;
        }
        return new BlockPos(x,y,z);
    }
    private static int actualHighest(WorldGenLevel level,int x,int z,int ceiling){
        var chunk=level.getChunk(x>>4,z>>4);
        BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
        for(int y=Math.min(ceiling,level.getMaxBuildHeight()-1);y>level.getMinBuildHeight();y--){
            if(!chunk.getBlockState(pos.set(x,y,z)).isAir())return y;
        }
        return level.getMinBuildHeight();
    }
    private static BlockPos top(WorldGenLevel level,int x,int z){return ground(level,x,z);}
    static BlockPos plantingSurface(WorldGenLevel level,BlockPos p){return ground(level,p.getX(),p.getZ()).above();}
    static boolean sameChunk(BlockPos a,BlockPos b){return a.getX()>>4==b.getX()>>4&&a.getZ()>>4==b.getZ()>>4;}
    private static int solidAnchor(WorldGenLevel level,int x,int z,int start){
        BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
        int y=Math.max(level.getMinBuildHeight()+2,start),bottom=Math.max(level.getMinBuildHeight()+2,y-36);
        for(;y>bottom;y--){
            pos.set(x,y,z);BlockState b=level.getBlockState(pos);
            if(!b.isAir()&&!foliage(b)&&b.getFluidState().isEmpty()&&!b.canBeReplaced()&&b.isSolidRender(level,pos))break;
        }
        return y;
    }
    private static void refreshHeightmaps(WorldGenLevel level,int x,int z){
        var chunk=level.getChunk(x>>4,z>>4);
        // Explicitly rebuild BOTH WG and runtime maps from the finished column states.
        // Subsequent vanilla and mod vegetation must see the real new surface.
        EnumSet<Heightmap.Types> types=EnumSet.allOf(Heightmap.Types.class);
        for(Heightmap.Types type:types){
            var hm=chunk.getOrCreateHeightmapUnprimed(type);
            chunk.setHeightmap(type,new long[hm.getRawData().length]);
        }
        Heightmap.primeHeightmaps(chunk,types);
    }
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx){
        WorldGenLevel level=ctx.level();
        if(!level.getLevel().dimension().equals(Level.OVERWORLD))return false;
        int x0=ctx.origin().getX()&~15,z0=ctx.origin().getZ()&~15;
        List<Plan> lakes=lakesFor(ctx,x0,z0,0);
        List<Plan> mountains=mountainsFor(ctx,x0,z0);
        boolean changed=false;
        RandomState state=state(ctx);
        List<BoundingBox> protectedAreas=(!mountains.isEmpty()||!lakes.isEmpty()||level.getBiome(new BlockPos(x0+8,ctx.chunkGenerator().getSeaLevel()+5,z0+8)).is(NorthernBiomes.DEEP_FROZEN_TAIGA))
                ?AlpineStructureGuard.collect(level,x0,z0,ctx.chunkGenerator().getSeaLevel()):List.of();
        // The plains can intersect a chunk at any of its surface quart cells.
        boolean plainsHere=false;
        for(int i=2;i<16&&!plainsHere;i+=4)for(int k=2;k<16;k+=4)
            if(level.getBiome(ground(level,x0+i,z0+k).above()).is(NorthernBiomes.NORDIC_FROZEN_PLAINS)){plainsHere=true;break;}
        if(plainsHere&&protectedAreas.isEmpty())protectedAreas=AlpineStructureGuard.collect(level,x0,z0,ctx.chunkGenerator().getSeaLevel());
        List<BlockPos> plainsEdges=plainsHere?plainsBoundary(ctx,state,x0,z0):List.of();
        // Freeze the original physical scan ceiling before raising any column.
        // Old heightmap estimates sometimes stop below a tall original column.
        int ceiling=level.getChunk(x0>>4,z0>>4).getHighestSectionPosition()+15;
        for(int x=x0;x<x0+16;x++)for(int z=z0;z<z0+16;z++){
            double protection=AlpineStructureGuard.weight(protectedAreas,x,z);
            if(protection<.001)continue;
            Plan lake=dominantLake(lakes,x,z);
            double dl=lake==null?Double.MAX_VALUE:lakeDistance(lake,x,z);
            Plan mountain=dominantMountain(mountains,x,z);
            double dm=mountain==null?Double.MAX_VALUE:mountainDistance(mountain,x,z);
            if(lake!=null&&dl<=lake.radius()+lake.apron()&&(mountain==null||!mountain.stream().containsKey(key(x,z)))){
                if(protection>=.999&&shapeLake(level,lake,x,z,dl,ceiling))changed=true;
            }else if(mountain!=null&&(dm<=mountain.radius()+mountain.apron()||mountain.stream().containsKey(key(x,z)))){
                if(shapeMountain(level,mountain,x,z,dm,ceiling,protection)){
                    changed=true;
                    if(protection>=.999)carveAlpineCave(level,mountain,x,z);
                }
            }else if(plainsHere&&shapeFrozenPlains(ctx,state,x,z,plainsEdges,protection))changed=true;
            else if(protection>=.999&&shapeDeepFlat(ctx,state,x,z))changed=true;
        }
        // Rebuild heightmaps before using the actual surface to bound the ore lenses.
        if(changed)refreshHeightmaps(level,x0,z0);
        if(!mountains.isEmpty()){
            for(Plan m:mountains){
                final Plan massif=m;
                if(AlpineOreVeins.place(level,ctx.level().getSeed()^key(m.x(),m.z()),x0,z0,
                        m.y()-16,Math.min(level.getMaxBuildHeight()-12,m.y()+m.rise()+30),protectedAreas,new AlpineOreVeins.Ground(){
                    @Override public boolean inside(int x,int z){return dominantMountain(mountains,x,z)==massif&&mountainDistance(massif,x,z)<massif.radius()*.95&&!inTarn(massif,x,z,3);}
                    @Override public int height(int x,int z){return ground(level,x,z).getY();}
                }))changed=true;
            }
        }
        // Never place tree crowns during the raw terrain pass or across an
        // unshaped neighboring chunk. Biome vegetation follows the raised ground.
        // F3, weather, biome-filtered vegetation and natural spawning use the
        // actual stored chunk biome palette, not the old climate projection.
        boolean biomesChanged=labelLandforms(ctx,state,x0,z0,mountains,lakes,protectedAreas);
        return changed||biomesChanged;
    }

    private record SurfaceBiome(Holder<Biome> replacement,int minQuart,boolean dryLake){}
    /**
     * Bake the planned surface biome into each generated chunk's 4x4 quart
     * columns. Preserve the existing underground biome palette and every
     * unrelated column; never change the dimension's noise generator.
     * Raw biome-source sampling remains untouched for deterministic planning.
     */
    private static boolean labelLandforms(FeaturePlaceContext<NoneFeatureConfiguration> ctx,RandomState state,int x0,int z0,List<Plan> mountains,List<Plan> lakes,List<BoundingBox> protectedAreas){
        WorldGenLevel level=ctx.level();
        var chunk=level.getChunk(x0>>4,z0>>4);
        var registry=level.registryAccess().registryOrThrow(Registries.BIOME);
        var alpine=registry.getHolderOrThrow(NorthernBiomes.NORDIC_MOUNTAINS);
        var glacial=registry.getHolderOrThrow(NorthernBiomes.GLACIAL_LAKES);
        var warmLake=registry.getHolderOrThrow(NorthernBiomes.NORDIC_LAKE);
        var frostForest=registry.getHolderOrThrow(NorthernBiomes.FROSTED_NORDIC_TAIGA);
        var warmForest=registry.getHolderOrThrow(NorthernBiomes.NORDIC_TAIGA);
        SurfaceBiome[][] labels=new SurfaceBiome[4][4];
        int sea=ctx.chunkGenerator().getSeaLevel();
        boolean any=false;
        for(int i=0;i<4;i++)for(int j=0;j<4;j++){
            int x=x0+i*4+2,z=z0+j*4+2;
            if(AlpineStructureGuard.weight(protectedAreas,x,z)<.95)continue;
            int y=ground(level,x,z).getY();
            Plan m=dominantMountain(mountains,x,z),l=dominantLake(lakes,x,z);
            boolean actualLake=l!=null&&lakeDistance(l,x,z)<=l.radius()+1
                    &&Math.abs(y-l.y())<=2&&waterOrIce(level.getBlockState(new BlockPos(x,y,z)));
            Holder<Biome> desired=null;
            int floor=Math.max(sea-10,y-12);
            if(m!=null&&(mountainDistance(m,x,z)<=m.radius()+m.apron()*.6
                    ||m.stream().containsKey(key(x,z)))&&!actualLake){
                desired=alpine;
                // The massif may be high above the original valley; label the
                // complete new surface and air above it, without touching caves.
                floor=Math.max(sea-12,Math.min(m.y()-10,y-8));
            }else if(actualLake){
                desired=l.frozenLake()?glacial:warmLake;
                floor=Math.max(sea-12,y-18);
            }
            Holder<Biome> before=chunk.getNoiseBiome(QuartPos.fromBlock(x),QuartPos.fromBlock(y),QuartPos.fromBlock(z));
            boolean dry=desired==null&&(before.is(NorthernBiomes.GLACIAL_LAKES)||before.is(NorthernBiomes.NORDIC_LAKE));
            if(desired!=null||dry){
                labels[i][j]=new SurfaceBiome(desired,QuartPos.fromBlock(floor),dry);
                any=true;
            }
        }
        if(!any)return false;
        // Snapshot the original quart palette before reconstructing sections.
        // This keeps unrelated underground and adjacent biome samples intact.
        int minQ=QuartPos.fromBlock(chunk.getMinBuildHeight());
        int maxQ=QuartPos.fromBlock(chunk.getMaxBuildHeight()-1);
        int qx0=QuartPos.fromBlock(x0),qz0=QuartPos.fromBlock(z0);
        List<Holder<Biome>> original=new ArrayList<>((maxQ-minQ+1)*16);
        for(int qy=minQ;qy<=maxQ;qy++)for(int i=0;i<4;i++)for(int j=0;j<4;j++)
            original.add(chunk.getNoiseBiome(qx0+i,qy,qz0+j));
        chunk.fillBiomesFromNoise((qx,qy,qz,sampler)->{
            int q=Math.max(minQ,Math.min(maxQ,qy));
            Holder<Biome> old=original.get((q-minQ)*16+(qx&3)*4+(qz&3));
            SurfaceBiome label=labels[qx&3][qz&3];
            if(label==null||qy<label.minQuart())return old;
            if(label.replacement()!=null)return label.replacement();
            if(label.dryLake()){
                if(old.is(NorthernBiomes.GLACIAL_LAKES))return frostForest;
                if(old.is(NorthernBiomes.NORDIC_LAKE))return warmForest;
            }
            return old;
        },state.sampler());
        chunk.setUnsaved(true);
        return true;
    }
    private static boolean waterOrIce(BlockState s){
        return s.is(Blocks.WATER)||s.is(Blocks.ICE)||s.is(Blocks.PACKED_ICE)||s.is(Blocks.BLUE_ICE);
    }
    /** The independent bare/giant forest features must not plant inside an alpine massif. */
    static boolean withinMountain(FeaturePlaceContext<NoneFeatureConfiguration> ctx,int x,int z){
        if(!ctx.level().getLevel().dimension().equals(Level.OVERWORLD))return false;
        Plan p=dominantMountain(mountainsFor(ctx,x&~15,z&~15),x,z);
        return p!=null&&mountainDistance(p,x,z)<=p.radius()+p.apron()*.6;
    }
    private static List<Plan> mountainsFor(FeaturePlaceContext<NoneFeatureConfiguration> ctx,int x0,int z0){
        List<Plan> result=new ArrayList<>();
        for(int i=Math.floorDiv(x0-MOUNTAIN_REACH,MOUNTAIN_CELL);i<=Math.floorDiv(x0+15+MOUNTAIN_REACH,MOUNTAIN_CELL);i++)
            for(int k=Math.floorDiv(z0-MOUNTAIN_REACH,MOUNTAIN_CELL);k<=Math.floorDiv(z0+15+MOUNTAIN_REACH,MOUNTAIN_CELL);k++){
                Plan raw=plan(terrain(ctx),i,k);
                if(raw==null||Math.hypot(Math.max(0,Math.abs(x0+8-raw.x())-8),Math.max(0,Math.abs(z0+8-raw.z())-8))>MOUNTAIN_REACH)continue;
                Plan p=activeMountain(ctx,i,k);if(p!=null)result.add(p);
            }
        return result;
    }
    private static Plan dominantMountain(List<Plan> mountains,int x,int z){
        Plan best=null;double bestHeight=Double.NEGATIVE_INFINITY;
        for(Plan m:mountains){
            double d=mountainDistance(m,x,z);
            if(d>m.radius()+m.apron()&&!m.stream().containsKey(key(x,z)))continue;
            if(mountains.size()==1)return m;
            double h=mountainHeight(m,x,z,d)-Math.max(0,d-m.radius())*1.4;
            if(m.stream().containsKey(key(x,z)))h+=2;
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
        List<Plan> lakes=lakesFor(ctx,x0,z0,24);
        if(mountains.isEmpty()&&lakes.isEmpty())return false;
        List<BoundingBox> protectedAreas=AlpineStructureGuard.collect(level,x0,z0,ctx.chunkGenerator().getSeaLevel());
        boolean changed=false;BlockPos wolfSite=null;
        // A world-aligned ten-block lattice prevents crowded trees at chunk
        // borders. Keep groves, but allow a little air between tree crowns.
        final int pitch=10;
        for(int gx=Math.floorDiv(x0-2,pitch);gx<=Math.floorDiv(x0+15,pitch);gx++)
            for(int gz=Math.floorDiv(z0-2,pitch);gz<=Math.floorDiv(z0+15,pitch);gz++){
            long h=columnHash(gx*pitch,gz*pitch);
            int x=gx*pitch+(int)(h%3),z=gz*pitch+(int)((h>>>12)%3);
            if(x<x0||x>=x0+16||z<z0||z>=z0+16||AlpineStructureGuard.weight(protectedAreas,x,z)<.999)continue;
            Plan m=dominantMountain(mountains,x,z);
            Plan lake=dominantLake(lakes,x,z);
            if(m==null){
                if(lake!=null){
                    double ld=lakeDistance(lake,x,z);
                    BlockPos base=top(level,x,z).above();
                    if(ld>lake.radius()+6&&ld<lake.radius()+24&&noise(x,z,38,0x5102L)>-.25
                            &&h%100<32&&base.getY()>lake.y()+1)
                        if(new NordicTreeFeature(0).place(new FeaturePlaceContext<>(Optional.empty(),level,ctx.chunkGenerator(),ctx.random(),base,NoneFeatureConfiguration.INSTANCE)))changed=true;
                }
                continue;
            }
            double d=mountainDistance(m,x,z),t=1-d/m.radius();
            boolean summit=t>=.71;
            if(t<.055||inTarn(m,x,z,4)||m.stream().containsKey(key(x,z))||openAlpineSite(m,x,z,3))continue;
            BlockPos b=top(level,x,z).above();
            if(Math.abs(b.getY()-1-mountainSurface(m,x,z,d))>3||!level.ensureCanWrite(b))continue;
            var ground=level.getBlockState(b.below());
            if(!ground.is(Blocks.SNOW_BLOCK)&&!ground.is(BlockTags.DIRT))continue;
            int relief=0;
            for(var dir:net.minecraft.core.Direction.Plane.HORIZONTAL){
                BlockPos near=top(level,x+dir.getStepX()*2,z+dir.getStepZ()*2);
                relief=Math.max(relief,Math.abs(near.getY()-(b.getY()-1)));
            }
            if(relief>(summit?3:2))continue;
            boolean bench=onShelf(m,x,z,d);
            double grove=noise(x,z,54,0x829eL)*.65+noise(x,z,25,0x49acL)*.35;
            if(bench&&wolfSite==null)wolfSite=b;
            // Deliberately leave some spacious bare benches for bases and paths.
            double odds=bench?(grove>-.30?.96:.29):(t<.48&&grove>.12?.47:.14);
            // Give the tarn a broad, walkable forest bench, with little irregular
            // open glades rather than a perfectly bare concentric ring.
            if(inTarn(m,x,z,36)){
                double glade=noise(x,z,24,0x732fL)+.35*noise(x,z,12,0x623eL);
                odds=glade<-.1?.06:.62;
            }
            if(summit)odds=grove>-.32?.41:.12;
            var ledge=m.layout().trail(x,z);
            if(ledge!=null&&ledge.clearing()&&ledge.weight()>.88)odds=.97;
            if((h%1000)/1000.0>=odds)continue;
            // Small Nordic Taiga spruce and intermediate Grand spruces only.
            // Alternate eligible medium sites so two broad crowns do not collide.
            int size=!summit&&(Math.floorMod(gx+gz,2)==0||h%10<3)?1:0;
            if(new NordicTreeFeature(size,true).place(new FeaturePlaceContext<>(Optional.empty(),level,ctx.chunkGenerator(),ctx.random(),b,NoneFeatureConfiguration.INSTANCE)))changed=true;
        }
        if(columnHash(x0,z0)%83==0&&fallenTree(ctx,mountains,protectedAreas,x0,z0))changed=true;
        for(int x=x0;x<x0+16;x++)for(int z=z0;z<z0+16;z++){
            int drift=driftHeight(x,z);
            if((drift==0&&columnHash(x,z)%100>=64)||AlpineStructureGuard.weight(protectedAreas,x,z)<.999)continue;
            BlockPos b=top(level,x,z).above();
            if(!level.getBlockState(b.below()).is(Blocks.SNOW_BLOCK)||!level.isEmptyBlock(b)||!level.ensureCanWrite(b))continue;
            Plan m=dominantMountain(mountains,x,z);
            if(m==null||mountainDistance(m,x,z)>m.radius()||inTarn(m,x,z,1)||m.stream().containsKey(key(x,z)))continue;
            double dist=mountainDistance(m,x,z);
            if(drift>0&&dist>m.radius()*.20&&dist<m.radius()*.91&&onShelf(m,x,z,dist)
                    &&spiralPhase(m,x,z,dist)<.18&&!openAlpineSite(m,x,z,2)&&!inTarn(m,x,z,8)
                    &&b.getY()+drift<level.getMaxBuildHeight()&&level.isEmptyBlock(b.above())&&level.isEmptyBlock(b.above(2))){
                for(int n=0;n<drift;n++)level.setBlock(b.above(n),Blocks.SNOW_BLOCK.defaultBlockState(),2);
                changed=true;
                continue;
            }
            if(dist>m.radius()*.39 && onShelf(m,x,z,dist)&&!openAlpineSite(m,x,z,2)
                    && columnHash(Math.floorDiv(x,4),Math.floorDiv(z,4))%180==1 && columnHash(x,z+77)%3==0){
                NordicCrop crop=switch((int)(columnHash(Math.floorDiv(x,4),Math.floorDiv(z,4)+137)%3)){
                    case 0->NorthernBiomes.POTATO_CROP.get();case 1->NorthernBiomes.CARROT_CROP.get();default->NorthernBiomes.ONION_CROP.get();};
                level.setBlock(b.below(),Blocks.DIRT.defaultBlockState(),2);
                level.setBlock(b,crop.defaultBlockState().setValue(net.minecraft.world.level.block.CropBlock.AGE,7),2);
                changed=true;continue;
            }
            if(columnHash(x+187,z-53)%100<14 && dist>m.radius()*.25 && onShelf(m,x,z,dist)
                    && !openAlpineSite(m,x,z,0)&&!mainTrail(m,x,z,dist,1)&&!m.layout().path(x,z)){
                level.setBlock(b,NorthernBiomes.GRASS.get().stateFor(level,b),2);
                changed=true;
                continue;
            }
            // Snow stays shallow on the climbable branch paths.
            int layers=openAlpineSite(m,x,z,0)?1:noise(x,z,22,0x5221L)>.45?2:1;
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
    // Distance along the radial profile, in blocks, from the spiral shelf center.
    // A jittered centre well inside each cell leaves snow-free gaps between drifts.
    private static int driftHeight(int x,int z){
        long h=columnHash(Math.floorDiv(x,32),Math.floorDiv(z,32));
        if(h%100>=38)return 0;
        double dx=Math.floorMod(x,32)-11-(h>>>8)%10;
        double dz=Math.floorMod(z,32)-11-(h>>>16)%10;
        double along=(h&1)==0?dx:dz,across=(h&1)==0?dz:dx;
        double d=along*along/81+across*across/25;
        return d>=1?0:(int)Math.ceil((1-d)*(2+(h>>>24)%2));
    }
    private static double trailOffset(Plan m,int x,int z,double d){
        return (spiralPhase(m,x,z,d)-.87)*m.radius()/2.05+53
                +1.6*noise(x,z,39,0x4583L)+.6*noise(x,z,15,0x73L);
    }
    private static boolean mainTrail(Plan m,int x,int z,double d,int margin){
        return d>m.radius()*.17 && d<m.radius()*.93
                && Math.abs(trailOffset(m,x,z,d))<3.15*smooth(clamp((d-m.radius()*.17)/10))+margin;
    }
    private static boolean openAlpineSite(Plan m,int x,int z,int margin){
        if(m==null)return false;
        if(margin>0&&(mainTrail(m,x,z,mountainDistance(m,x,z),margin)||m.layout().path(x,z)||m.layout().post(x,z)))return true;
        AlpineLayout.Trail a=m.layout().trail(x,z);
        if(a!=null&&a.open()||m.layout().cave(x,z)!=null)return true;
        if(margin>0)for(int[] d:RING){
            int xx=x+d[0]*margin,zz=z+d[1]*margin;
            AlpineLayout.Trail t=m.layout().trail(xx,zz);
            if(t!=null&&t.open()||m.layout().cave(xx,zz)!=null||m.layout().path(xx,zz)||m.layout().post(xx,zz))return true;
        }
        return false;
    }
    private static boolean fallenTree(FeaturePlaceContext<NoneFeatureConfiguration> ctx,List<Plan> mountains,List<BoundingBox> protectedAreas,int x0,int z0){
        WorldGenLevel level=ctx.level();long h=columnHash(x0,z0);
        Direction dir=Direction.Plane.HORIZONTAL.getRandomDirection(ctx.random());
        int x=x0+4+(int)((h>>>7)%8),z=z0+4+(int)((h>>>13)%8);
        Plan m=dominantMountain(mountains,x,z);
        if(m==null||!onShelf(m,x,z,mountainDistance(m,x,z))||openAlpineSite(m,x,z,5)||inTarn(m,x,z,8))return false;
        int n=5+(int)((h>>>20)%4);
        BlockPos first=ground(level,x,z).above();
        List<BlockPos> logs=new ArrayList<>();
        for(int i=0;i<n;i++){
            int xx=x+dir.getStepX()*i,zz=z+dir.getStepZ()*i;
            if(xx<x0||xx>=x0+16||zz<z0||zz>=z0+16||AlpineStructureGuard.weight(protectedAreas,xx,zz)<.999
                    ||openAlpineSite(m,xx,zz,2)||m.stream().containsKey(key(xx,zz)))return false;
            BlockPos pos=new BlockPos(xx,first.getY(),zz);
            BlockPos natural=ground(level,xx,zz).above();
            if(Math.abs(natural.getY()-first.getY())>1||!level.ensureCanWrite(pos))return false;
            BlockState ground=level.getBlockState(pos.below());
            if(!ground.is(Blocks.SNOW_BLOCK)&&!ground.is(BlockTags.DIRT))return false;
            BlockState old=level.getBlockState(pos);
            if(!old.isAir()&&!old.is(Blocks.SNOW)&&!old.canBeReplaced())return false;
            logs.add(pos);
        }
        BlockState wood=((h>>>26)%3==0?NorthernBiomes.LOG:NorthernBiomes.HOLLOW_LOG).get().defaultBlockState().setValue(RotatedPillarBlock.AXIS,dir.getAxis());
        for(BlockPos log:logs){
            level.setBlock(log,wood,2);
            if(columnHash(log.getX(),log.getZ())%4!=0&&level.isEmptyBlock(log.above())&&Blocks.SNOW.defaultBlockState().canSurvive(level,log.above()))
                level.setBlock(log.above(),Blocks.SNOW.defaultBlockState(),2);
        }
        return true;
    }
    // Final pass after decoration: no terrestrial plant is allowed to be
    // left unsupported by shaping, and disconnected leaf fragments are removed.
    static boolean cleanSurface(FeaturePlaceContext<NoneFeatureConfiguration> ctx){
        WorldGenLevel level=ctx.level();
        if(!level.getLevel().dimension().equals(Level.OVERWORLD))return false;
        int x0=ctx.origin().getX()&~15,z0=ctx.origin().getZ()&~15;
        List<Plan> lakes=lakesFor(ctx,x0,z0,0);
        List<Plan> mountains=mountainsFor(ctx,x0,z0);
        if(lakes.isEmpty()&&mountains.isEmpty())return false;
        List<BoundingBox> protectedAreas=AlpineStructureGuard.collect(level,x0,z0,ctx.chunkGenerator().getSeaLevel());
        boolean changed=false;
        int scanCeiling=level.getChunk(x0>>4,z0>>4).getHighestSectionPosition()+15;
        for(int x=x0;x<x0+16;x++)for(int z=z0;z<z0+16;z++){
            if(AlpineStructureGuard.weight(protectedAreas,x,z)<.999)continue;
            Plan m=dominantMountain(mountains,x,z);
            Plan lake=dominantLake(lakes,x,z);
            boolean onLake=lake!=null&&lakeDistance(lake,x,z)<=lake.radius()+lake.apron();
            if(m==null&&!onLake)continue;
            int physicalTop=actualHighest(level,x,z,scanCeiling);
            int base=groundFrom(level,x,z,physicalTop).getY();
            if(m!=null&&!onLake&&repairIsolatedMountainSpire(level,m,x,z,base,physicalTop)){
                changed=true;
                physicalTop=actualHighest(level,x,z,scanCeiling);
                base=groundFrom(level,x,z,physicalTop).getY();
            }
            int ceiling=Math.min(level.getMaxBuildHeight()-1,physicalTop+1);
            boolean path=false;
            if(m!=null&&!onLake&&!inTarn(m,x,z,2)&&!m.stream().containsKey(key(x,z))&&m.layout().cave(x,z)==null){
                double d=mountainDistance(m,x,z);
                boolean post=m.layout().post(x,z);
                if((post||m.layout().path(x,z)||mainTrail(m,x,z,d,0))&&supportedRoad(level,m,x,z,base,d)){
                    BlockPos cap=new BlockPos(x,base,z);
                    BlockState surface=level.getBlockState(cap);
                    BlockPos above=cap.above();
                    var cover=level.getBlockState(above);
                    if((surface.is(Blocks.SNOW_BLOCK)||surface.is(BlockTags.DIRT))
                            && (cover.isAir()||cover.is(Blocks.SNOW)||cover.getBlock() instanceof net.minecraft.world.level.block.BushBlock)){
                        if(!cover.isAir())level.setBlock(above,Blocks.AIR.defaultBlockState(),2);
                        if(post&&level.isEmptyBlock(above.above())&&level.isEmptyBlock(above.above(2))){
                            level.setBlock(above,Blocks.COBBLESTONE.defaultBlockState(),2);
                            level.setBlock(above.above(),Blocks.SPRUCE_FENCE.defaultBlockState(),2);
                            level.setBlock(above.above(2),Blocks.LANTERN.defaultBlockState(),2);
                        }else{
                            Direction.Axis axis=Math.abs(z-m.z())>Math.abs(x-m.x())?Direction.Axis.X:Direction.Axis.Z;
                            boolean tracked=columnHash(x+381,z-87)%100<48+noise(x,z,5,0x537aL)*18;
                            level.setBlock(cap,tracked?NorthernBiomes.TRACKED_SNOW.get().defaultBlockState()
                                    .setValue(RotatedPillarBlock.AXIS,axis):Blocks.SNOW_BLOCK.defaultBlockState(),2);
                        }
                        path=true;changed=true;
                    }
                }
            }
            if(!path&&m!=null&&mountainDistance(m,x,z)<m.radius()*.40){
                BlockPos cap=new BlockPos(x,base,z);BlockState top=level.getBlockState(cap);
                if(top.is(Blocks.GRANITE)||top.is(Blocks.DIORITE)||top.is(Blocks.ANDESITE)||top.is(Blocks.TUFF)||top.is(Blocks.GRAVEL)||top.is(Blocks.STONE)){
                    double n=noise(x,z,26,0x183aL);
                    level.setBlock(cap,(n>.45?Blocks.BLUE_ICE:n>-.25?Blocks.PACKED_ICE:Blocks.ICE).defaultBlockState(),2);changed=true;
                }
            }
            for(int y=base+1;y<=ceiling;y++){
                BlockPos pos=new BlockPos(x,y,z);BlockState state=level.getBlockState(pos);
                if(state.isAir())continue;
                boolean remove=state.getBlock() instanceof net.minecraft.world.level.block.BushBlock&&!state.canSurvive(level,pos)
                        ||state.is(Blocks.SNOW)&&!state.canSurvive(level,pos);
                if(state.is(BlockTags.LEAVES)&&(y<=base+5||onLake||inTarn(m,x,z,0))){
                    // Persistent shrubs must connect to real soil; tree leaves
                    // must have a connected log within the vanilla six-block radius.
                    remove=!supportedLeaves(level,pos);
                }
                if(remove){level.setBlock(pos,Blocks.AIR.defaultBlockState(),2);changed=true;}
            }
            // Coat exposed needles on the snowy mountain even when the
            // original vanilla climate did not schedule snowfall decoration.
            if(m!=null&&mountainDistance(m,x,z)<=m.radius()&&columnHash(x,z)%100<68){
                int y=actualHighest(level,x,z,scanCeiling);
                BlockPos crown=new BlockPos(x,y,z);
                BlockPos above=crown.above();
                if(level.getBlockState(crown).is(BlockTags.LEAVES)&&level.isEmptyBlock(above)
                        &&level.ensureCanWrite(above)&&Blocks.SNOW.defaultBlockState().canSurvive(level,above)){
                    level.setBlock(above,Blocks.SNOW.defaultBlockState(),2);changed=true;
                }
            }
        }
        if(changed)refreshHeightmaps(level,x0,z0);
        return changed;
    }
    // Last-resort repair of a narrow, stranded natural column. Require a
    // large height error and low neighboring ground; real ridges and all
    // non-natural/structure blocks remain untouched.
    // Check the final surface, including terrain clipped by structure protection.
    private static boolean supportedRoad(WorldGenLevel level,Plan m,int x,int z,int y,double d){
        if(Math.abs(y-mountainSurface(m,x,z,d))>2.5)return false;
        BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
        for(int depth=1;depth<=3;depth++)
            if(!level.getBlockState(pos.set(x,y-depth,z)).isSolidRender(level,pos))return false;
        if(d<m.radius()*.32 || m.layout().path(x,z)){
            for(Direction dir:Direction.Plane.HORIZONTAL){
                int a=x+dir.getStepX()*2,b=z+dir.getStepZ()*2;
                if(mountainSurface(m,a,b,mountainDistance(m,a,b))<y-4)return false;
            }
        }
        return true;
    }
    private static boolean repairIsolatedMountainSpire(WorldGenLevel level,Plan m,int x,int z,int actual,int clear){
        double d=mountainDistance(m,x,z);
        if(d>m.radius()||inTarn(m,x,z,2)||m.stream().containsKey(key(x,z))||m.layout().cave(x,z)!=null)return false;
        int target=(int)Math.round(mountainSurface(m,x,z,d));
        if(actual-target<9)return false;
        BlockPos p=new BlockPos(x,actual,z);
        BlockState cap=level.getBlockState(p);
        if(!(cap.is(BlockTags.DIRT)||cap.is(BlockTags.BASE_STONE_OVERWORLD)||cap.is(Blocks.SNOW_BLOCK)||waterOrIce(cap)))return false;
        int neighbors=0;
        for(var dir:net.minecraft.core.Direction.Plane.HORIZONTAL){
            int a=x+dir.getStepX()*2,b=z+dir.getStepZ()*2;
            int near=ground(level,a,b).getY();
            if(near<=actual-7&&Math.abs(near-target)<=6)neighbors++;
        }
        if(neighbors<3||!safeColumn(level,x,z,target-3,clear))return false;
        clearAbove(level,x,z,clear,target);
        // Do not refill the deep column; only restore a natural snowy cap.
        for(int y=target-3;y<target;y++)set(level,x,y,z,Blocks.DIRT.defaultBlockState());
        set(level,x,target,z,Blocks.SNOW_BLOCK.defaultBlockState());
        return true;
    }
    private static boolean supportedLeaves(WorldGenLevel level,BlockPos origin){
        java.util.ArrayDeque<BlockPos> queue=new java.util.ArrayDeque<>();
        java.util.HashSet<BlockPos> seen=new java.util.HashSet<>();
        queue.add(origin);seen.add(origin);
        while(!queue.isEmpty()){
            BlockPos p=queue.removeFirst();int dist=p.distManhattan(origin);
            BlockState b=level.getBlockState(p.below());
            if(b.is(BlockTags.DIRT)||b.is(Blocks.SNOW_BLOCK)||b.is(BlockTags.LOGS))return true;
            if(dist>=6)continue;
            for(var dir:net.minecraft.core.Direction.values()){
                BlockPos n=p.relative(dir);if(!seen.add(n)||!level.hasChunk(n.getX()>>4,n.getZ()>>4))continue;
                BlockState s=level.getBlockState(n);
                if(s.is(BlockTags.LOGS))return true;
                if(s.is(BlockTags.LEAVES))queue.add(n);
            }
        }
        return false;
    }
    private static boolean safeColumn(WorldGenLevel level,int x,int z,int from,int to){
        if(from<level.getMinBuildHeight()+1||to>=level.getMaxBuildHeight()-1)return false;
        for(int y=from;y<=to;y++){BlockPos p=new BlockPos(x,y,z);if(!level.ensureCanWrite(p)||!replaceableNatural(level.getBlockState(p)))return false;}
        return true;
    }
    private static void set(WorldGenLevel level,int x,int y,int z,BlockState s){level.setBlock(new BlockPos(x,y,z),s,2);}
    /**
     * Called only in the raw new-chunk terrain pass. A modded ore or stone
     * below the surface must not veto an entire column, leaving a tall pole.
     * Preserve block entities and unbreakable blocks in the actual cut zone.
     */
    private static boolean safeTerrainCut(WorldGenLevel level,int x,int z,int anchor,int clear,int target){
        if(anchor<level.getMinBuildHeight()+1||Math.max(clear,target)>=level.getMaxBuildHeight()-1
                ||!level.ensureCanWrite(new BlockPos(x,target,z)))return false;
        BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
        for(int y=Math.max(anchor,target-3);y<=clear;y++){
            pos.set(x,y,z);
            BlockState b=level.getBlockState(pos);
            if(b.hasBlockEntity()||b.getDestroySpeed(level,pos)<0)return false;
        }
        return true;
    }
    private static int blend(int base,int actual,double t){return (int)Math.round(base+(actual-base)*Math.max(0,Math.min(1,t)));}
    private static boolean shapeLake(WorldGenLevel level,Plan p,int x,int z,double d,int ceiling){
        int clear=actualHighest(level,x,z,ceiling),actual=groundFrom(level,x,z,clear).getY(),water=p.y();
        if(d<=p.radius()){
            int depth=Math.max(2,Math.min(16,(int)Math.ceil(2+13*(1-Math.pow(d/p.radius(),1.5))+noise(x,z,18,0xace1L)*1.5)));
            int bed=water-depth;
            int anchor=solidAnchor(level,x,z,Math.min(actual,bed-2));
            if(!safeTerrainCut(level,x,z,anchor,clear,bed))return false;
            for(int y=clear;y>water;y--)set(level,x,y,z,Blocks.AIR.defaultBlockState());
            long detail=columnHash(x,z);
            BlockState sediment=(detail%7==0?Blocks.SAND:detail%3==0?Blocks.GRAVEL:Blocks.CLAY).defaultBlockState();
            for(int y=anchor;y<bed;y++)fillStone(level,x,y,z,Blocks.CLAY.defaultBlockState());
            set(level,x,bed,z,sediment);
            for(int y=bed+1;y<water;y++)set(level,x,y,z,Blocks.WATER.defaultBlockState());
            set(level,x,water,z,(p.frozenLake()?Blocks.ICE:Blocks.WATER).defaultBlockState());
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
        // Cut the bank down toward the lake. Only a narrow one-block shoreline
        // may be raised to seal a tiny unsampled depression, never a raised ring.
        BlockState existing=level.getBlockState(new BlockPos(x,actual,z));
        if(actual<=water+1&&(existing.is(Blocks.WATER)||existing.is(Blocks.ICE)))return false;
        int target=blend(water+1,actual,smooth(clamp((d-p.radius())/p.apron())));
        if(d>p.radius()+2)target=Math.min(actual,target);
        else target=Math.max(Math.min(actual+2,water+1),Math.min(actual,target));
        if(target==actual)return false;
        int from=Math.min(actual,target)-2;
        if(!safeTerrainCut(level,x,z,from,clear,target))return false;
        for(int y=clear;y>target;y--)set(level,x,y,z,Blocks.AIR.defaultBlockState());
        for(int y=Math.min(actual+1,target-1);y<target;y++)set(level,x,y,z,Blocks.DIRT.defaultBlockState());
        set(level,x,target,z,(p.frozenLake()?Blocks.SNOW_BLOCK:Blocks.GRASS_BLOCK).defaultBlockState());return true;
    }
    private static int deepGridHeight(FeaturePlaceContext<NoneFeatureConfiguration> ctx,RandomState state,int x,int z){
        Cache c=cache(state);
        if(c.deepHeight.size()>16384)c.deepHeight.clear();
        return c.deepHeight.computeIfAbsent(key(x,z),k->{
            int sea=ctx.chunkGenerator().getSeaLevel();
            int[] h=new int[9];int i=0;
            for(int dx=-64;dx<=64;dx+=64)for(int dz=-64;dz<=64;dz+=64)
                h[i++]=Math.max(sea+2,height(ctx,state,x+dx,z+dz));
            java.util.Arrays.sort(h);
            // A stable regional median avoids hills and ravines determining
            // the whole plain. Prevent extremely high plateaux in the lowland.
            return Math.max(sea+2,Math.min(sea+32,(h[3]+h[4]+h[5])/3));
        });
    }
    private static boolean deepAt(FeaturePlaceContext<NoneFeatureConfiguration> ctx,RandomState state,int x,int y,int z){
        return sample(ctx,state,x,y,z).is(NorthernBiomes.DEEP_FROZEN_TAIGA);
    }
    private static boolean shapeDeepFlat(FeaturePlaceContext<NoneFeatureConfiguration> ctx,RandomState state,int x,int z){
        WorldGenLevel level=ctx.level();
        BlockPos top=ground(level,x,z);
        int actual=top.getY(),sea=ctx.chunkGenerator().getSeaLevel();
        if(!level.getBiome(top.above()).is(NorthernBiomes.DEEP_FROZEN_TAIGA)||actual<sea-2)return false;
        BlockState surface=level.getBlockState(top);
        boolean wet=surface.is(Blocks.WATER)||surface.is(Blocks.ICE)||surface.is(Blocks.PACKED_ICE)||surface.is(Blocks.BLUE_ICE);
        if(!wet&&!replaceableNatural(surface))return false;
        // Never dam a real river or a deep natural body of water.
        if(wet){
            int bed=actual;
            BlockPos.MutableBlockPos probe=new BlockPos.MutableBlockPos(x,actual,z);
            while(bed>actual-12&&bed>level.getMinBuildHeight()){
                var b=level.getBlockState(probe.set(x,bed,z));
                if(!waterOrIce(b)&&!b.getFluidState().is(net.minecraft.tags.FluidTags.WATER))break;
                bed--;
            }
            if(actual-bed>10)return false;
            for(int[] d:RING)if(river(sample(ctx,state,x+d[0]*8,actual,z+d[1]*8)))return false;
        }
        int gx=Math.floorDiv(x,96)*96,gz=Math.floorDiv(z,96)*96;
        double tx=smooth(Math.floorMod(x,96)/96.0),tz=smooth(Math.floorMod(z,96)/96.0);
        double h=mix(mix(deepGridHeight(ctx,state,gx,gz),deepGridHeight(ctx,state,gx+96,gz),tx),
                mix(deepGridHeight(ctx,state,gx,gz+96),deepGridHeight(ctx,state,gx+96,gz+96),tx),tz);
        // Keep original terrain at other-biome boundaries, then transition to
        // a nearly level snowy field over the next 24 blocks.
        int edge=24;
        for(int radius:new int[]{4,12,24}){
            boolean all=true;
            for(int[] d:RING){
                int a=x+d[0]*radius,b=z+d[1]*radius;
                if(!deepAt(ctx,state,a,actual,b)){all=false;break;}
            }
            if(!all){edge=radius;break;}
        }
        if(wet&&edge==4)return false;
        double strength=edge==4?.12:edge==12?.58:1.0;
        int target=(int)Math.round(mix(actual,h+noise(x,z,56,0x7812L)*.85,strength));
        if(wet&&edge>=12)target=Math.max(target,sea+1);
        if(target==actual&&!wet)return false;
        int clear=highest(level,x,z),from=solidAnchor(level,x,z,Math.min(actual,target)-3);
        if(!safeColumn(level,x,z,from,Math.max(clear,target)))return false;
        clearAbove(level,x,z,clear,target);
        // Replace the exposed shallow water / low hummocks, retain original
        // stone deeper under the new snow-and-dirt cap.
        for(int y=from;y<target;y++){
            if(y<target-3)fillStone(level,x,y,z,Blocks.STONE.defaultBlockState());
            else set(level,x,y,z,Blocks.DIRT.defaultBlockState());
        }
        set(level,x,target,z,Blocks.SNOW_BLOCK.defaultBlockState());
        return true;
    }

    // Sample a fixed global lattice around the chunk. A column's nearest
    // non-plains point is the same regardless of chunk generation order.
    private static List<BlockPos> plainsBoundary(FeaturePlaceContext<NoneFeatureConfiguration> ctx,RandomState state,int x0,int z0){
        List<BlockPos> edges=new ArrayList<>();
        int y=ctx.chunkGenerator().getSeaLevel()+32;
        for(int x=x0-48;x<=x0+64;x+=8)for(int z=z0-48;z<=z0+64;z+=8)
            if(!sample(ctx,state,x,y,z).is(NorthernBiomes.NORDIC_FROZEN_PLAINS))
                edges.add(new BlockPos(x,0,z));
        return edges;
    }
    private static boolean shapeFrozenPlains(FeaturePlaceContext<NoneFeatureConfiguration> ctx,RandomState state,int x,int z,List<BlockPos> edges,double protection){
        WorldGenLevel level=ctx.level();
        BlockPos top=ground(level,x,z);
        if(!level.getBiome(top.above()).is(NorthernBiomes.NORDIC_FROZEN_PLAINS))return false;
        int actual=top.getY(),sea=ctx.chunkGenerator().getSeaLevel();
        if(actual<sea-2)return false;
        BlockState surface=level.getBlockState(top);
        boolean wet=waterOrIce(surface)||!surface.getFluidState().isEmpty();
        if(!replaceableNatural(surface))return false;
        if(wet){
            int bed=actual;
            while(bed>actual-9){
                BlockState b=level.getBlockState(new BlockPos(x,bed,z));
                if(!waterOrIce(b)&&b.getFluidState().isEmpty())break;
                bed--;
            }
            if(actual-bed>8)return false;
            for(int[] d:RING)if(river(sample(ctx,state,x+d[0]*12,actual,z+d[1]*12))||ocean(sample(ctx,state,x+d[0]*12,actual,z+d[1]*12)))return false;
        }
        double edgeSquared=48*48;
        for(BlockPos b:edges){
            double dx=x-b.getX(),dz=z-b.getZ();
            edgeSquared=Math.min(edgeSquared,dx*dx+dz*dz);
        }
        double edge=Math.sqrt(edgeSquared);
        double strength=smooth(clamp((edge-10)/38))*protection;
        if(strength<.001||wet&&strength<.75)return false;
        int gx=Math.floorDiv(x,96)*96,gz=Math.floorDiv(z,96)*96;
        double tx=smooth(Math.floorMod(x,96)/96.0),tz=smooth(Math.floorMod(z,96)/96.0);
        double h=mix(mix(deepGridHeight(ctx,state,gx,gz),deepGridHeight(ctx,state,gx+96,gz),tx),
                mix(deepGridHeight(ctx,state,gx,gz+96),deepGridHeight(ctx,state,gx+96,gz+96),tx),tz);
        int target=(int)Math.round(mix(actual,h+noise(x,z,96,0x7812L)*.55,strength));
        if(wet)target=Math.max(target,sea+1);
        int clear=highest(level,x,z),from=solidAnchor(level,x,z,Math.min(actual,target)-5);
        BlockPos support=new BlockPos(x,from,z);
        if(!level.getBlockState(support).isSolidRender(level,support))return false;
        if(!safeColumn(level,x,z,from,Math.max(clear,target)))return false;
        // Build a supported soil cap, even over shallow holes and cave mouths.
        // Leave deeper geology, ores, and genuine waterways alone.
        clearAbove(level,x,z,clear,target);
        for(int y=from;y<target;y++){
            if(y<target-3)fillStone(level,x,y,z,Blocks.STONE.defaultBlockState());
            else set(level,x,y,z,Blocks.DIRT.defaultBlockState());
        }
        set(level,x,target,z,Blocks.SNOW_BLOCK.defaultBlockState());
        return true;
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
    // One broad rising spiral with broad shelves. The phase is periodic across
    // atan2's seam: the shelf never jumps by a full storey at the seam.
    private static double spiralPhase(Plan p,int x,int z,double d){
        double t=1-d/p.radius();
        double angle=Math.atan2(z-p.z(),x-p.x())/(Math.PI*2);
        double phase=2.05*t-angle+(columnHash(p.x(),p.z())%1000)/1000.0;
        return phase-Math.floor(phase);
    }
    private static double terraceCurve(double q){
        if(q<.085)return .43*q/.085;
        if(q<.905)return .43;
        return .43+.57*(q-.905)/.095;
    }
    private static double benchWeight(double q){
        return smooth(clamp((q-.07)/.04))*smooth(clamp((.92-q)/.04));
    }
    private static boolean onShelf(Plan p,int x,int z,double d){
        double t=1-d/p.radius(),q=spiralPhase(p,x,z,d);
        var trail=p.layout().trail(x,z);
        return (trail!=null&&trail.weight()>.70)||t>.065&&t<.86&&q>.10&&q<.905;
    }
    private static double crest(Plan p,int x,int z,double t){
        double phase=(columnHash(p.x(),p.z())%628)/100.0;
        double best=0;
        for(int i=0;i<3;i++){
            double a=phase+i*2.12;
            double offset=p.radius()*(i==0?.12:i==1?.22:.18);
            double dx=x-p.x()-Math.cos(a)*offset,dz=z-p.z()-Math.sin(a)*offset;
            double along=dx*Math.cos(a)+dz*Math.sin(a),across=-dx*Math.sin(a)+dz*Math.cos(a);
            double length=p.radius()*.23,width=p.radius()*(i==1?.105:.115);
            double ridge=(i==0?30:i==1?34:27)*Math.exp(-along*along/(length*length)-across*across/(width*width));
            best=Math.max(best,ridge);
        }
        return best*smooth(clamp((t-.53)/.30));
    }
    private static double mountainHeight(Plan p,int x,int z,double d){
        double t=clamp(1-d/p.radius()),q=spiralPhase(p,x,z,d);
        double fade=smooth(clamp(t/.08))*smooth(clamp((1-t)/.17));
        double profile=t+fade*(terraceCurve(q)-q)/2.05;
        double bench=benchWeight(q)*fade;
        double rough=noise(x,z,100,0x72d9L)*9+noise(x,z,36,0x268bL)*4.3;
        double fine=noise(x,z,14,0x7f31L);
        double edge=smooth(clamp(t*10));
        return p.y()+p.rise()*profile+edge*(rough*(1-.94*bench)+fine*(1.15-1.02*bench))
                +crest(p,x,z,t)*(1-.83*bench);
    }
    private static double tarnDistance(Plan p,int x,int z){
        return p.tarn()==null?Double.MAX_VALUE:basinDistance(p.tarn().x(),p.tarn().z(),p.tarn().radius(),x,z);
    }
    private static boolean inTarn(Plan p,int x,int z,int margin){
        return p!=null&&p.tarn()!=null&&tarnDistance(p,x,z)<=p.tarn().radius()+margin;
    }
    // Fit a lake on an existing broad lower/middle shelf, never at the summit.
    // Water is below the lowest sampled bank so there is no raised circular rim.
    private static Tarn chooseTarn(Plan p){
        Tarn best=null;double bestScore=Double.POSITIVE_INFINITY;
        int radius=26;
        for(int i=0;i<48;i++){
            double a=i*Math.PI/24;
            for(double t=.21;t<=.53;t+=.025){
                int x=p.x()+(int)Math.round(Math.cos(a)*p.radius()*(1-t));
                int z=p.z()+(int)Math.round(Math.sin(a)*p.radius()*(1-t));
                double d=mountainDistance(p,x,z),q=spiralPhase(p,x,z,d);
                if(!onShelf(p,x,z,d)||q<.25||q>.73)continue;
                double center=mountainHeight(p,x,z,d),min=center,max=center;
                for(int j=0;j<24;j++){
                    double a2=j*Math.PI/12;
                    int sx=x+(int)Math.round(Math.cos(a2)*(radius+12));
                    int sz=z+(int)Math.round(Math.sin(a2)*(radius+12));
                    double cy=mountainHeight(p,sx,sz,mountainDistance(p,sx,sz));
                    min=Math.min(min,cy);max=Math.max(max,cy);
                }
                double score=max-min+Math.abs(q-.48)*4;
                if(max-min<=15&&score<bestScore&&min>p.y()+23){
                    bestScore=score;best=new Tarn(x,z,(int)Math.floor(min)-2,radius);
                }
            }
        }
        if(best!=null)com.mojang.logging.LogUtils.getLogger().debug("Northern alpine tarn center {},{},{} radius {}",best.x(),best.water(),best.z(),best.radius());
        return best;
    }
    /** The lake bench has a wide, slightly rolling shore.  Only the collar
     * blends into the old spiral; its flat middle is traversable on foot. */
    private static double mountainSurface(Plan p,int x,int z,double d){
        double natural=mountainHeight(p,x,z,d);
        double td=tarnDistance(p,x,z);
        if(p.tarn()!=null&&td<=p.tarn().radius()+36){
            double edge=td-p.tarn().radius();
            double shelf=p.tarn().water()+2+smooth(clamp(edge/8))*2.0
                    +noise(x,z,19,0x7151L)*1.25;
            if(edge<3)shelf=p.tarn().water()+1;
            natural=mix(shelf,natural,smooth(clamp((edge-15)/21)));
        }
        return AlpineLayout.surface(p.layout(),natural,x,z);
    }
    /** Find a genuine vanilla river near the lower slope. Only choose a
     * connected outlet if the native biome AND bed actually contain water. */
    private static Outlet chooseOutlet(FeaturePlaceContext<NoneFeatureConfiguration> ctx,RandomState state,Plan p){
        Tarn lake=p.tarn();
        double angle=Math.atan2(lake.z()-p.z(),lake.x()-p.x());
        int sea=ctx.chunkGenerator().getSeaLevel()-1;
        record RiverSite(int x,int z,double score){}
        List<RiverSite> rivers=new ArrayList<>();
        for(int ai=-9;ai<=9;ai++){
            double a=angle+ai*.13;
            for(int r=(int)(p.radius()*.86);r<=MOUNTAIN_REACH-24;r+=16){
                int x=p.x()+(int)Math.round(Math.cos(a)*r),z=p.z()+(int)Math.round(Math.sin(a)*r);
                double d=mountainDistance(p,x,z);
                if(d<p.radius()+p.apron()-5||d>p.radius()+p.apron()+135)continue;
                var b=sample(ctx,state,x,sea,z);
                if(!b.is(Biomes.RIVER)&&!b.is(Biomes.FROZEN_RIVER))continue;
                rivers.add(new RiverSite(x,z,Math.hypot(x-lake.x(),z-lake.z())+Math.abs(ai)*12));
            }
        }
        rivers.sort(java.util.Comparator.comparingDouble(RiverSite::score));
        int attempts=0;
        for(RiverSite site:rivers){
            if(attempts++>=8)break;
            int x=site.x(),z=site.z(),surface=height(ctx,state,x,z);
            if(surface<sea-1||surface>sea+2)continue;
            if(cachedHeight(ctx,state,x,z,true)>=sea-1)continue;
            return new Outlet(x,z,sea,true);
        }
        // A non-river massif receives a broad meltwater pool at the foot.
        int x=lake.x(),z=lake.z();
        for(int r=10;r<MOUNTAIN_REACH-20;r+=4){
            x=p.x()+(int)Math.round(Math.cos(angle)*r);
            z=p.z()+(int)Math.round(Math.sin(angle)*r);
            if(mountainDistance(p,x,z)>=p.radius()-7)break;
        }
        int y=Math.min(lake.water()-6,(int)Math.floor(mountainHeight(p,x,z,mountainDistance(p,x,z)))-3);
        return new Outlet(x,z,y,false);
    }
    private static int channelTerrain(FeaturePlaceContext<NoneFeatureConfiguration> ctx,RandomState state,Plan p,int x,int z,Map<Long,Integer> memo){
        double d=mountainDistance(p,x,z);
        if(d<=p.radius())return (int)Math.round(mountainSurface(p,x,z,d));
        // Base-height calls are relatively expensive. Interpolate on a 24
        // block grid along the lower channel only.
        int grid=24,a=Math.floorDiv(x,grid)*grid,b=Math.floorDiv(z,grid)*grid;
        int n00=memo.computeIfAbsent(key(a,b),k->height(ctx,state,a,b));
        int n10=memo.computeIfAbsent(key(a+grid,b),k->height(ctx,state,a+grid,b));
        int n01=memo.computeIfAbsent(key(a,b+grid),k->height(ctx,state,a,b+grid));
        int n11=memo.computeIfAbsent(key(a+grid,b+grid),k->height(ctx,state,a+grid,b+grid));
        double t=(x-a)/(double)grid,u=(z-b)/(double)grid;
        int ground=(int)Math.round(mix(mix(n00,n10,t),mix(n01,n11,t),u));
        return blend(p.y(),ground,smooth(clamp((d-p.radius())/p.apron())));
    }
    private static List<StreamNode> leg(FeaturePlaceContext<NoneFeatureConfiguration> ctx,RandomState state,Plan p,
            int ax,int az,int bx,int bz,int initial,int end,double amplitude,double phase,boolean entering,
            boolean river,Map<Long,Integer> terrain){
        double len=Math.max(1,Math.hypot(bx-ax,bz-az)),ux=(bx-ax)/len,uz=(bz-az)/len;
        int n=(int)Math.ceil(len*1.5),previous=initial;
        List<StreamNode> nodes=new ArrayList<>();
        for(int i=0;i<=n;i++){
            double t=i/(double)n;
            double wave=Math.sin(t*Math.PI)*(Math.sin(t*5*Math.PI+phase)*amplitude+
                    Math.sin(t*9*Math.PI+phase)*amplitude*.25);
            int x=(int)Math.round(mix(ax,bx,t)-uz*wave),z=(int)Math.round(mix(az,bz,t)+ux*wave);
            if(!nodes.isEmpty()&&nodes.get(nodes.size()-1).x()==x&&nodes.get(nodes.size()-1).z()==z)continue;
            int natural=channelTerrain(ctx,state,p,x,z,terrain);
            boolean inside=tarnDistance(p,x,z)<=p.tarn().radius()+2;
            int water=inside?p.tarn().water():Math.max(end,Math.min(previous,natural-2));
            if(!entering&&i==0)water=initial;
            if(!entering&&t>.90)water=Math.max(end,Math.min(water,(int)Math.ceil(mix(water,end,(t-.90)/.10))));
            if(i==n)water=end;
            water=Math.min(previous,water);
            nodes.add(new StreamNode(x,z,water));previous=water;
        }
        return nodes;
    }
    // A continuous, roughly 8–12 block wide glacial channel from the summit, through
    // the tarn, and down to a real river or a terminal foothill meltwater pool.
    private static Map<Long,StreamCell> chooseStream(FeaturePlaceContext<NoneFeatureConfiguration> ctx,RandomState state,Plan p){
        if(p.tarn()==null)return Map.of();
        Tarn lake=p.tarn();double vx=lake.x()-p.x(),vz=lake.z()-p.z(),len=Math.hypot(vx,vz);
        if(len<65)return Map.of();
        double ux=vx/len,uz=vz/len;
        Outlet outlet=chooseOutlet(ctx,state,p);
        Map<Long,Integer> terrain=new HashMap<>();
        List<StreamNode> best=null;double bestScore=Double.POSITIVE_INFINITY;
        for(int trial=0;trial<5;trial++){
            double start=32+trial*7;
            int sx=p.x()+(int)Math.round(ux*start-uz*(trial-2)*6),sz=p.z()+(int)Math.round(uz*start+ux*(trial-2)*6);
            int source=(int)Math.floor(mountainSurface(p,sx,sz,mountainDistance(p,sx,sz)))-2;
            if(source<lake.water()+20)continue;
            List<StreamNode> nodes=leg(ctx,state,p,sx,sz,lake.x(),lake.z(),source,lake.water(),10+trial*2,trial*.7,true,false,terrain);
            nodes.addAll(leg(ctx,state,p,lake.x(),lake.z(),outlet.x(),outlet.z(),lake.water(),outlet.water(),12+trial*2,trial*.9,false,outlet.river(),terrain));
            double score=0;
            for(StreamNode node:nodes){
                if(tarnDistance(p,node.x(),node.z())<=lake.radius()+8)continue;
                int natural=channelTerrain(ctx,state,p,node.x(),node.z(),terrain);
                score+=Math.max(0,node.water()+1-natural)*4+Math.max(0,natural-node.water()-10)*.6;
            }
            if(score<bestScore){best=nodes;bestScore=score;}
        }
        if(best==null)return Map.of();
        Map<Long,StreamCell> cells=new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
        for(int i=0;i<best.size();i++){
            StreamNode node=best.get(i);
            boolean terminal=!outlet.river()&&i>best.size()-18;
            double width=terminal?8.5:4.7+1.15*Math.sin(i*.065);
            int extent=(int)Math.ceil(width+6);
            for(int dx=-extent;dx<=extent;dx++)for(int dz=-extent;dz<=extent;dz++){
                double dist=Math.hypot(dx,dz);
                if(dist>width+5.0)continue;
                int x=node.x()+dx,z=node.z()+dz;
                boolean channel=dist<=width;
                int bank=node.water()+1+(int)Math.round(3*smooth(clamp((dist-width)/5)));
                long k=key(x,z);StreamCell old=cells.get(k);
                if(old==null||channel&&!old.channel()||channel==old.channel()&&dist<old.distance())
                    cells.put(k,new StreamCell(node.water(),node.water()-(terminal?4:3),bank,channel,dist,false));
            }
        }
        Map<Long,StreamCell> fixed=new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>(cells);
        for(var entry:cells.entrySet()){
            int x=(int)(entry.getKey()>>32),z=entry.getKey().intValue();StreamCell a=entry.getValue();
            int bank=a.bank(),bed=a.bed();boolean drop=false;
            for(var dir:net.minecraft.core.Direction.Plane.HORIZONTAL){
                StreamCell b=cells.get(key(x+dir.getStepX(),z+dir.getStepZ()));
                if(b==null||!b.channel())continue;
                if(a.channel()){bed=Math.min(bed,b.water()-1);if(b.water()!=a.water())drop=true;}
                else bank=Math.max(bank,b.water()+1);
            }
            fixed.put(entry.getKey(),new StreamCell(a.water(),bed,bank,a.channel(),a.distance(),drop));
        }
        StreamNode src=best.get(0);
        com.mojang.logging.LogUtils.getLogger().debug("Northern alpine stream source {},{},{} -> tarn {},{},{} cells {}",src.x(),src.water(),src.z(),lake.x(),lake.water(),lake.z(),fixed.size());
        com.mojang.logging.LogUtils.getLogger().debug("Northern alpine outlet {},{},{} river={} pathSteps={} source={},{}",outlet.x(),outlet.water(),outlet.z(),outlet.river(),best.size(),src.x(),src.z());
        return java.util.Collections.unmodifiableMap(fixed);
    }
    private static void clearAbove(WorldGenLevel level,int x,int z,int clear,int target){
        for(int y=clear;y>target;y--)set(level,x,y,z,Blocks.AIR.defaultBlockState());
    }
    private static boolean shapeTarn(WorldGenLevel level,Plan p,int x,int z,double d,int actual,int clear){
        Tarn lake=p.tarn();int water=lake.water();
        int bed=water-(int)Math.round(2+6*(1-d/lake.radius()));
        int anchor=solidAnchor(level,x,z,Math.min(Math.min(actual,bed-2),p.y()-20));
        if(!safeTerrainCut(level,x,z,anchor,clear,bed))return false;
        clearAbove(level,x,z,clear,water);
        long detail=columnHash(x,z);
        for(int y=anchor;y<bed;y++)fillStone(level,x,y,z,Blocks.STONE.defaultBlockState());
        set(level,x,bed,z,(detail%3==0?Blocks.GRAVEL:Blocks.CLAY).defaultBlockState());
        for(int y=bed+1;y<water;y++)set(level,x,y,z,Blocks.WATER.defaultBlockState());
        StreamCell inlet=p.stream().get(key(x,z));
        set(level,x,water,z,(inlet!=null&&inlet.channel()?Blocks.WATER:Blocks.ICE).defaultBlockState());
        BlockPos plant=new BlockPos(x,bed+1,z);
        if(water-bed>=4&&detail%7==0&&Blocks.SEAGRASS.defaultBlockState().canSurvive(level,plant))
            level.setBlock(plant,Blocks.SEAGRASS.defaultBlockState(),2);
        if(water-bed>=5&&detail%299==0){
            var salmon=net.minecraft.world.entity.EntityType.SALMON.create(level.getLevel());
            if(salmon!=null){salmon.moveTo(x+.5,water-2,z+.5,0,0);level.addFreshEntity(salmon);}
        }
        return true;
    }
    private static void fillStone(WorldGenLevel level,int x,int y,int z,BlockState stone){
        BlockPos pos=new BlockPos(x,y,z);BlockState old=level.getBlockState(pos);
        if(old==stone||old.is(Blocks.STONE)||old.is(Blocks.DEEPSLATE)||old.is(Blocks.ANDESITE)
                ||old.is(Blocks.DIORITE)||old.is(Blocks.GRANITE)||old.is(Blocks.TUFF))return;
        if(old.isAir()){level.setBlock(pos,stone,2);return;}
        // Preserve the pre-existing solid stone/ore geology; fill the hollow above
        // and any isolated plants, snow or water trapped inside the new massif.
        if(old.hasBlockEntity()||old.getDestroySpeed(level,pos)<0
                ||(!replaceableNatural(old)&&old.getFluidState().isEmpty()&&old.isSolidRender(level,pos))
                ||old.is(BlockTags.BASE_STONE_OVERWORLD)||old.is(BlockTags.COAL_ORES)||old.is(BlockTags.IRON_ORES)
                ||old.is(BlockTags.COPPER_ORES)||old.is(BlockTags.GOLD_ORES)||old.is(BlockTags.REDSTONE_ORES)
                ||old.is(BlockTags.LAPIS_ORES)||old.is(BlockTags.DIAMOND_ORES)||old.is(BlockTags.EMERALD_ORES))return;
        set(level,x,y,z,stone);
    }
    private static int streamWater(StreamCell s){return s==null?Integer.MIN_VALUE:s.water();}
    private static boolean shapeMountain(WorldGenLevel level,Plan p,int x,int z,double d,int ceiling,double protection){
        int clear=actualHighest(level,x,z,ceiling),actual=groundFrom(level,x,z,clear).getY();
        double t=1-d/p.radius(),td=tarnDistance(p,x,z);
        if(p.tarn()!=null&&td<=p.tarn().radius()&&protection>=.999)return shapeTarn(level,p,x,z,td,actual,clear);
        int target=d<=p.radius()?(int)Math.round(mountainSurface(p,x,z,d)):
                blend(p.y(),actual,smooth(clamp((d-p.radius())/p.apron())));
        StreamCell stream=protection>=.999?p.stream().get(key(x,z)):null;
        if(stream!=null&&!stream.channel()){
            // Keep the outside edge blended into native terrain, but close
            // the lip beside water even on a steep waterfall.
            target=Math.max(stream.bank()-3,blend(stream.bank(),target,smooth(clamp((stream.distance()-5)/5))));
        }
        target=Math.min(level.getMaxBuildHeight()-12,target);
        if(protection<.999){
            target=(int)Math.round(mix(actual,target,protection));
            if(target==actual)return false;
        }
        boolean existingRiver=d>p.radius()&&actual<=streamWater(stream)+1
                &&(level.getBlockState(new BlockPos(x,actual,z)).is(Blocks.WATER)||level.getBlockState(new BlockPos(x,actual,z)).is(Blocks.ICE));
        if(existingRiver&&stream!=null&&Math.abs(actual-stream.water())<=1)return false;
        if(stream!=null&&stream.channel()){
            int water=stream.water(),bed=stream.bed();
            int anchor=solidAnchor(level,x,z,Math.min(Math.min(actual,bed-2),p.y()-20));
            if(!safeTerrainCut(level,x,z,anchor,clear,bed))return false;
            clearAbove(level,x,z,clear,water);
            for(int y=anchor;y<bed;y++)fillStone(level,x,y,z,Blocks.STONE.defaultBlockState());
            set(level,x,bed,z,(columnHash(x,z)%4==0?Blocks.GRAVEL:Blocks.STONE).defaultBlockState());
            // Freeze the full drop so lateral sources cannot flood the slope.
            for(int y=bed+1;y<water;y++)set(level,x,y,z,(stream.drop()?Blocks.PACKED_ICE:Blocks.WATER).defaultBlockState());
            set(level,x,water,z,(stream.drop()||columnHash(x,z)%19==0?Blocks.PACKED_ICE:Blocks.ICE).defaultBlockState());
            return true;
        }
        // A continuous rock core starts below the original base, not at a stale
        // heightmap or the height of a stray pillar. Preserve caves below it.
        int coreBase=p.y()-24;
        if(d>p.radius())coreBase=blend(coreBase,Math.min(actual,target)-3,smooth(clamp((d-p.radius())/p.apron())));
        if(protection<.999)coreBase=blend(Math.min(actual,target)-4,coreBase,protection);
        int anchor=solidAnchor(level,x,z,Math.min(Math.min(actual,target-4),coreBase));
        if(!safeTerrainCut(level,x,z,anchor,clear,target))return false;
        long salt=columnHash(p.x(),p.z())&0xffffL;
        double seam=noise(x,z,37,salt)+.40*noise(x,z,15,salt+544);
        double rock=noise(x,z,28,salt+44)+.42*noise(x,z,11,salt+62);
        boolean summit=t>=.65||target>=p.y()+p.rise()*.73;
        BlockState stone=summit?(seam>.47?Blocks.BLUE_ICE:seam>-.25?Blocks.PACKED_ICE:Blocks.ICE).defaultBlockState():
            seam>.53?Blocks.ANDESITE.defaultBlockState():seam<-.58?Blocks.TUFF.defaultBlockState():seam<-.28?Blocks.DIORITE.defaultBlockState():Blocks.STONE.defaultBlockState();
        boolean exposed=stream!=null||t>.08&&!onShelf(p,x,z,d)&&rock>(summit?.23:.68)&&!inTarn(p,x,z,29)&&!openAlpineSite(p,x,z,0);
        if(stream!=null)stone=(seam>.31?Blocks.BLUE_ICE:Blocks.PACKED_ICE).defaultBlockState();
        clearAbove(level,x,z,clear,target);
        // Keep the full geology checks at and below the physical surface.
        // Above it the column is known air. Avoid an extra block read and
        // repeated region lookup for each interior, opaque stone block.
        int firstAir=Math.max(anchor,clear+1);
        for(int y=anchor;y<Math.min(firstAir,target-3);y++)
            fillStone(level,x,y,z,y>=target-8&&exposed?stone:Blocks.STONE.defaultBlockState());
        if(firstAir<target-3){
            var chunk=level.getChunk(x>>4,z>>4);
            var cursor=new BlockPos.MutableBlockPos();
            for(int y=firstAir;y<target-3;y++){
                if(y>=target-8&&exposed) set(level,x,y,z,stone);
                else chunk.setBlockState(cursor.set(x,y,z),Blocks.STONE.defaultBlockState(),false);
            }
        }
        for(int y=target-3;y<target;y++)set(level,x,y,z,exposed?stone:Blocks.DIRT.defaultBlockState());
        set(level,x,target,z,exposed?(rock>.90&&!summit&&stream==null?Blocks.GRAVEL:stone.getBlock()).defaultBlockState():Blocks.SNOW_BLOCK.defaultBlockState());
        return true;
    }

    /** Carve side-entry caves into rock only after generating the massif.
     * Each chunk gets the same immutable cave plan and writes its own columns. */
    private static void carveAlpineCave(WorldGenLevel level,Plan m,int x,int z){
        AlpineLayout.Cave cave=m.layout().cave(x,z);
        if(cave==null||m.stream().containsKey(key(x,z)))return;
        int ceiling=level.getChunk(x>>4,z>>4).getHighestSectionPosition()+15;
        int ground=groundFrom(level,x,z,actualHighest(level,x,z,ceiling)).getY();
        int floor=cave.floor(),roof=cave.roof();
        // At the front, do not manufacture a roof or raise a floating entrance.
        if(ground<floor-1||floor<level.getMinBuildHeight()+2||roof>=level.getMaxBuildHeight()-2)return;
        int top=Math.min(ground,roof-1);
        BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
        for(int y=floor;y<=Math.min(ground,roof);y++){
            pos.set(x,y,z);
            BlockState b=level.getBlockState(pos);
            if(!level.ensureCanWrite(pos)||b.hasBlockEntity()||b.getDestroySpeed(level,pos)<0)return;
        }
        long h=columnHash(x,z);
        if(cave.prop()==4){
            carveMine(level,cave,x,z,ground);
            return;
        }
        if(cave.prop()==-1){
            for(int y=floor;y<=Math.min(ground,roof+2);y++)
                set(level,x,y,z,((h+y)%6==0?Blocks.BLUE_ICE:Blocks.PACKED_ICE).defaultBlockState());
            return;
        }
        if(ground>=floor){
            BlockState base=(h%7==0?Blocks.BLUE_ICE:h%4==0?Blocks.STONE:Blocks.PACKED_ICE).defaultBlockState();
            set(level,x,floor,z,base);
        }
        for(int y=floor+1;y<=top;y++)set(level,x,y,z,Blocks.CAVE_AIR.defaultBlockState());
        boolean covered=ground>=roof+1;
        if(covered){
            if(!cave.chamber()&&roof+1<=ground)set(level,x,roof+1,z,Blocks.PACKED_ICE.defaultBlockState());
            BlockState lining=(h%7==0?Blocks.BLUE_ICE:Blocks.PACKED_ICE).defaultBlockState();
            set(level,x,roof,z,lining);
            int room=roof-floor-1;
            if(cave.prop()!=0){
                BlockPos site=new BlockPos(x,floor+1,z);
                switch(cave.prop()){
                    case 1 -> {
                        level.setBlock(site,Blocks.CHEST.defaultBlockState(),2);
                        if(level.getBlockEntity(site) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest)
                            chest.setLootTable(NorthernBiomes.id("chests/glacial_cave"),level.getSeed()^key(x,z));
                    }
                    case 3 -> fossil(level,cave,x,z);
                }
                return;
            }
            if(cave.chamber()&&(h%100<21||cave.edge()&&h%100<35)){
                int length=Math.min(Math.max(1,room-3),1+(int)((h>>>11)%3));
                for(int i=0;i<length;i++){
                    int size=i==length-1?1:i==0?3:2;
                    set(level,x,roof-1-i,z,NorthernBiomes.ICE_ICICLE.get().defaultBlockState().setValue(AlpineIcicleBlock.HANGING,true).setValue(AlpineIcicleBlock.SIZE,size));
                }
            }else if(cave.chamber()&&room>=4&&h%100>=92){
                int length=1+(int)((h>>>9)%2);
                for(int i=0;i<length;i++)set(level,x,floor+1+i,z,NorthernBiomes.ICE_ICICLE.get().defaultBlockState().setValue(AlpineIcicleBlock.HANGING,false).setValue(AlpineIcicleBlock.SIZE,i==length-1?1:3));
            }
        }
    }

    private static void carveMine(WorldGenLevel level,AlpineLayout.Cave cell,int x,int z,int ground){
        int y=cell.floor(),f=cell.forward(),c=cell.cross(),side=Math.abs(c);
        BlockState log=NorthernBiomes.LOG.get().defaultBlockState();
        BlockState beam=log.setValue(RotatedPillarBlock.AXIS,cell.alongX()?Direction.Axis.Z:Direction.Axis.X);
        set(level,x,y,z,(f<0?NorthernBiomes.TRACKED_SNOW.get():Blocks.STONE).defaultBlockState());
        for(int k=y+1;k<cell.roof()&&k<=ground;k++)set(level,x,k,z,Blocks.CAVE_AIR.defaultBlockState());
        if(f==0||f==6||f==11){
            if(side==2)for(int j=1;j<=4;j++)set(level,x,y+j,z,log);
            set(level,x,y+5,z,beam);
        }
        if(c==0&&(f==0||f==6||f==11||f==18||f==23)){
            int top=f<12?y+5:cell.roof();
            if(f>=12)set(level,x,top,z,beam);
            for(int j=top-1;j>y+3;j--)set(level,x,j,z,Blocks.CHAIN.defaultBlockState());
            set(level,x,y+3,z,Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING,true));
        }
        if(f>=14&&side>=2){
            int distance=Math.abs(f-(c<0?17:21))+4-side;
            int stack=(c<0?4:3)-distance;
            for(int j=1;j<=stack;j++)
                set(level,x,y+j,z,(c<0?Blocks.IRON_ORE:distance==0||distance==1&&j==2?Blocks.DIAMOND_ORE:Blocks.GOLD_ORE).defaultBlockState());
        }
    }

    // Articulated spine, tail, arched ribs, limbs and a skull with eye sockets.
    private static void fossil(WorldGenLevel level,AlpineLayout.Cave cell,int x,int z){
        int a=cell.cross(),b=cell.forward(),side=Math.abs(b),y=cell.floor();
        Direction.Axis spine=cell.alongX()?Direction.Axis.Z:Direction.Axis.X;
        Direction.Axis rib=cell.alongX()?Direction.Axis.X:Direction.Axis.Z;
        for(int h=1;h<=5;h++){
            Direction.Axis axis=null;
            if(a<=4&&side==0&&h==(a< -5?1:2))axis=spine;
            if(a== -5&&side==0&&h==1)axis=Direction.Axis.Y;
            if(a>=-4&&a<=2&&a%2==0){
                if(side<=1&&h==2||side==2&&h==3)axis=rib;
                if(side==2&&(h==2||h==4))axis=Direction.Axis.Y;
                if(side==1&&h==4)axis=rib;
            }
            if((a== -4||a==2)&&side<=3&&h==1)axis=rib;
            if(side==3&&h==1&&(a== -5||a==3))axis=spine;
            if(a>=5&&a<=7&&side<=1&&(h==1||h==3&&a<7||h==2&&(a==5||side==0)))axis=spine;
            if(a==8&&side==0&&h==1)axis=spine;
            if(a==5&&side==1&&h==4)axis=Direction.Axis.Y;
            if(axis!=null)set(level,x,y+h,z,Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS,axis));
        }
    }

    static int locate(net.minecraft.commands.CommandSourceStack source,boolean cave){
        return locate(source,cave,false);
    }
    static int locate(net.minecraft.commands.CommandSourceStack source,boolean cave,boolean mine){
        var at=source.getPosition();
        AlpineLayout.Point nearest=null,destination=null;
        double best=Double.POSITIVE_INFINITY;
        for(var m:cache(source.getLevel().getChunkSource().randomState()).detailedMountain.values()){
            if(mine&&m.layout().mine()==null)continue;
            for(var p:mine?List.of(m.layout().mine()):cave?m.layout().mouths():m.layout().heads()){
                double distance=Math.hypot(at.x-p.x(),at.z-p.z());
                if(distance<best){
                    best=distance;nearest=p;
                    if(!mine&&!cave)destination=m.layout().destinations().get(m.layout().heads().indexOf(p));
                }
            }
        }
        if(nearest==null){
            source.sendFailure(net.minecraft.network.chat.Component.literal("No cached site. Explore a newly generated Nordic Mountain first."));
            return 0;
        }
        String tp="/tp @s "+(nearest.x()+0.5)+" "+(nearest.y()+1)+" "+(nearest.z()+0.5);
        String label=mine?"Planned mine entrance":"Planned ice cave";
        if(destination!=null){
            int rise=destination.y()-nearest.y();
            String type=rise<19?"Lookout":rise<26?"Settlement clearing":"High ridge";
            label=type+" ("+(rise>0?"+":"")+rise+") at "+destination.x()+" "+(destination.y()+1)+" "+destination.z()+" | Trailhead";
        }
        var msg=net.minecraft.network.chat.Component.literal(label+"  "+tp)
                .withStyle(s->s.withClickEvent(new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.SUGGEST_COMMAND,tp)));
        source.sendSuccess(()->msg,false);
        return 1;
    }
}
