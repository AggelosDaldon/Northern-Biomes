package com.daldon.northernbiomes;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Builds circular, fully lined freshwater basins on natural land. Arctic lakes have
 * an ice lid above actual source water; milder lakes have open water. The footprint
 * is validated before any writing, and the trees are placed outside the waterline.
 */
public final class GlacialLakeFeature extends Feature<NoneFeatureConfiguration> {
    private record Column(BlockPos surface,double distance){}
    public GlacialLakeFeature(){super(NoneFeatureConfiguration.CODEC);}
    private static BlockPos top(WorldGenLevel level,int x,int z){
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,new BlockPos(x,0,z)).below();
    }
    private static boolean eligible(Holder<Biome> biome){
        return biome.is(NorthernBiomes.NORDIC_MEADOW)||biome.is(NorthernBiomes.NORDIC_TUNDRA)
                ||biome.is(NorthernBiomes.NORDIC_TAIGA)||biome.is(NorthernBiomes.GRAND_NORDIC_TAIGA)
                ||biome.is(NorthernBiomes.FROSTED_NORDIC_TAIGA)||biome.is(NorthernBiomes.GRAND_FROSTED_NORDIC_TAIGA)
                ||biome.is(NorthernBiomes.GLACIAL_LAKES);
    }
    private static boolean natural(BlockState s){
        return s.is(BlockTags.DIRT)||s.is(BlockTags.BASE_STONE_OVERWORLD)||s.is(Blocks.SNOW_BLOCK)||s.is(Blocks.STONE)||s.is(Blocks.GRAVEL)
                ||s.is(Blocks.SAND)||s.is(Blocks.CLAY)||s.is(Blocks.ANDESITE)||s.is(Blocks.DIORITE)
                ||s.is(Blocks.GRANITE)||s.is(Blocks.TUFF)||s.is(Blocks.SANDSTONE);
    }
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx){
        WorldGenLevel level=ctx.level();var random=ctx.random();
        int x0=ctx.origin().getX()&~15,z0=ctx.origin().getZ()&~15;
        // A regular minimum spacing, with jitter in the center and radius, stops
        // adjoining lakes from cutting into one another. Glacial Lakes has more of them.
        BlockPos at=top(level,x0+8,z0+8);
        Holder<Biome> biome=level.getBiome(at.above());
        if(!eligible(biome)||biome.is(NorthernBiomes.GLACIAL_LAKES)||LargeLandformFeature.nearLargeLake(ctx,x0+8,z0+8,22))return false;
        boolean frozen=NorthernBiomes.frosted(biome);
        if(frozen){
            // Keep the open tundra visually uninterrupted, including small biome
            // slivers and neighboring terrain close to its boundary.
            var sampler=level.getLevel().getChunkSource().randomState().sampler();
            var source=ctx.chunkGenerator().getBiomeSource();
            for(int dx=-24;dx<=24;dx+=12)for(int dz=-24;dz<=24;dz+=12){
                if(source.getNoiseBiome(net.minecraft.core.QuartPos.fromBlock(x0+8+dx),
                    net.minecraft.core.QuartPos.fromBlock(at.getY()),net.minecraft.core.QuartPos.fromBlock(z0+8+dz),sampler)
                    .is(NorthernBiomes.FROZEN_NORDIC_TUNDRA))return false;
            }
        }
        int spacing=frozen?5:3;
        long seed=level.getSeed();
        int chunkX=x0>>4,chunkZ=z0>>4;
        boolean grid=Math.floorMod(chunkX+(int)(seed&255),spacing)==0
                &&Math.floorMod(chunkZ+(int)((seed>>>8)&255),spacing)==0;
        if(!grid&&random.nextInt(frozen?40:12)!=0)return false;
        int radius=grid?11+random.nextInt(4):8;
        for(int attempt=0;attempt<(grid?4:2);attempt++){
            int cx=x0+6+random.nextInt(5),cz=z0+6+random.nextInt(5);
            for(int r=radius;r>=6;r-=2){
                if(basin(ctx,cx,cz,r,frozen))return true;
            }
        }
        return false;
    }
    private static boolean open(BlockState s){
        return s.getFluidState().isEmpty()&&(s.isAir()||s.is(Blocks.SNOW)||s.canBeReplaced());
    }
    private static boolean basin(FeaturePlaceContext<NoneFeatureConfiguration> ctx,int cx,int cz,int radius,boolean frozen){
        WorldGenLevel level=ctx.level();var random=ctx.random();
        List<Column> columns=new ArrayList<>();List<Integer> elevations=new ArrayList<>();
        int outer=radius+2,matching=0,wet=0;
        for(int dx=-outer;dx<=outer;dx++)for(int dz=-outer;dz<=outer;dz++){
            double distance=Math.sqrt(dx*dx+dz*dz);
            if(distance>outer+.05)continue;
            BlockPos p=top(level,cx+dx,cz+dz);
            BlockState ground=level.getBlockState(p);
            if(!level.ensureCanWrite(p)||(!natural(ground)&&!ground.is(Blocks.WATER))||!open(level.getBlockState(p.above())))return false;
            Holder<Biome> biome=level.getBiome(p.above());
            if(biome.is(NorthernBiomes.DEEP_FROZEN_TAIGA)||biome.is(NorthernBiomes.FROZEN_NORDIC_TUNDRA)||biome.is(NorthernBiomes.GLACIAL_LAKES)||biome.is(NorthernBiomes.NORDIC_MOUNTAINS))return false;
            if(eligible(biome)&&NorthernBiomes.frosted(biome)==frozen)matching++;
            if(ground.is(Blocks.WATER)){
                wet++;
                if(!natural(level.getBlockState(p.below(3)))&&!natural(level.getBlockState(p.below(2)))&&!natural(level.getBlockState(p.below())))return false;
            }
            columns.add(new Column(p,distance));if(distance<=radius)elevations.add(p.getY());
        }
        if(matching<columns.size()*.68||wet>columns.size()*.15)return false;
        elevations.sort(Comparator.naturalOrder());
        int water=elevations.get(elevations.size()/2)-1;
        int rimMin=columns.stream().filter(c->c.distance()>radius).mapToInt(c->c.surface().getY()).min().orElse(water+1);
        // Never build a raised bowl or artificial retaining wall: excavate below the lowest bank.
        water=Math.min(water,rimMin-1);
        if(water<level.getMinBuildHeight()+8||water+3>=level.getMaxBuildHeight())return false;
        // The circular shore is leveled with a two-block transition band. Do not
        // carve cliff faces, buildings, exposed caverns, other lakes or huge slopes.
        for(Column c:columns){
            int actual=c.surface().getY();int topY=target(c,water,radius);
            if(actual-water>(frozen?6:9)||water-actual>1||c.distance()>radius&&topY>actual)return false;
            int bottom=c.distance()<=radius?bed(c.distance(),radius,water)-1:Math.min(actual,water-3);
            for(int y=Math.min(actual,bottom);y<=Math.max(actual,topY);y++){
                BlockPos q=new BlockPos(c.surface().getX(),y,c.surface().getZ());
                BlockState state=level.getBlockState(q);
                // Minor air gaps and shallow puddles may be closed by the sealed bed;
                // never replace logs, containers, ores in structures, or other built blocks.
                if(!level.ensureCanWrite(q)||(y<=actual?(!natural(state)&&!state.isAir()&&!state.is(Blocks.WATER)):!open(state)))return false;
            }
        }
        for(Column c:columns){
            int x=c.surface().getX(),z=c.surface().getZ(),actual=c.surface().getY();
            int target=target(c,water,radius);
            if(!level.isEmptyBlock(c.surface().above())&&open(level.getBlockState(c.surface().above())))
                level.setBlock(c.surface().above(),Blocks.AIR.defaultBlockState(),2);
            for(int y=actual;y>target;y--)level.setBlock(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState(),2);
            if(c.distance()<=radius){
                int bed=bed(c.distance(),radius,water);
                // Entire bed is sealed; source water cannot enter caves or unfilled shores.
                for(int y=Math.min(actual+1,bed-1);y<=bed;y++)
                    level.setBlock(new BlockPos(x,y,z),(c.distance()>radius-2?Blocks.GRAVEL:Blocks.CLAY).defaultBlockState(),2);
                for(int y=bed+1;y<=water;y++)level.setBlock(new BlockPos(x,y,z),Blocks.WATER.defaultBlockState(),2);
                if(frozen){
                    var ice=c.distance()>radius-1.6?Blocks.PACKED_ICE:random.nextInt(18)==0?Blocks.BLUE_ICE:Blocks.ICE;
                    level.setBlock(new BlockPos(x,water,z),ice.defaultBlockState(),2);
                }
            }else{
                // Keep the entire adjacent shore above the waterline so a thawed lake stays contained.
                for(int y=Math.min(actual+1,water-2);y<target;y++)
                    level.setBlock(new BlockPos(x,y,z),Blocks.DIRT.defaultBlockState(),2);
                level.setBlock(new BlockPos(x,target,z),(frozen?Blocks.SNOW_BLOCK:Blocks.GRASS_BLOCK).defaultBlockState(),2);
            }
        }
        // Small frozen ponds should never be surrounded by an artificial ring
        // of trees. Only the large Glacier Lake and milder lakes retain shore trees.
        if(frozen){
            com.mojang.logging.LogUtils.getLogger().debug("Northern lake generated at {},{},{} with radius {}, frozen {}",cx,water,cz,radius,true);
            return true;
        }
        // A loose asymmetric ring of real Nordic Spruce, 7–10 attempts, not a perfect fence.
        var trees=new MixedNordicTreeFeature(false);
        int count=8+random.nextInt(3);double phase=random.nextDouble()*Math.PI*2;
        for(int i=0;i<count;i++){
            double angle=phase+Math.PI*2*i/count+(random.nextDouble()-.5)*.24;
            double distance=radius+2.25+random.nextDouble()*1.25;
            int x=cx+(int)Math.round(Math.cos(angle)*distance),z=cz+(int)Math.round(Math.sin(angle)*distance);
            BlockPos p=top(level,x,z).above();
            if(!level.ensureCanWrite(p)||!eligible(level.getBiome(p))||NorthernBiomes.frosted(level.getBiome(p))!=frozen)continue;
            trees.place(new FeaturePlaceContext<>(Optional.empty(),level,ctx.chunkGenerator(),random,p,NoneFeatureConfiguration.INSTANCE));
        }
        com.mojang.logging.LogUtils.getLogger().debug("Northern lake generated at {},{},{} with radius {}, frozen {}",cx,water,cz,radius,frozen);
        return true;
    }
    private static int target(Column c,int water,int radius){
        if(c.distance()<=radius)return water;
        // At the outer margin, gently blend into adjacent naturally sloped ground.
        if(c.distance()<=radius+1.05)return water+1;
        return c.surface().getY();
    }
    private static int bed(double distance,int radius,int water){
        return water-(distance>radius-1.4?1:distance>radius*.55?2:3);
    }
}
