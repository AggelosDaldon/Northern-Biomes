package com.daldon.northernbiomes;

import com.mojang.datafixers.util.Pair;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.*;
import terrablender.api.ModifiedVanillaOverworldBuilder;
import terrablender.api.Region;
import terrablender.api.RegionType;
import java.util.function.Consumer;

/** Broad adjacent northern climate bands, retaining the active generator's terrain and rivers. */
public final class NordicRegion extends Region {
    private final boolean arctic;
    public NordicRegion(boolean arctic){
        super(NorthernBiomes.id(arctic?"northern_arctic":"northern_overworld"),RegionType.OVERWORLD,arctic?22:16);
        this.arctic=arctic;
    }
    private static double midpoint(Climate.Parameter p){return (p.min()+p.max())/20000.0;}
    @Override public void addBiomes(Registry<Biome> registry, Consumer<Pair<Climate.ParameterPoint,ResourceKey<Biome>>> mapper){
        // Remap contiguous temperature/humidity bands instead of the many narrow vanilla
        // biome variants. Keep the original climate points, depth, waterways and ocean slots.
        for(var pair:new ModifiedVanillaOverworldBuilder().build()){
            var p=pair.getFirst(); var original=pair.getSecond();
            // TerraBlender uses vanilla climate points; split long continental
            // ranges rather than letting an inland biome's interval reach a beach.
            // Coast/near-inland [-.11,.12] remains a non-Nordic buffer.
            long inland=1200;
            if(p.continentalness().min()<inland&&p.continentalness().max()>inland){
                var shore=new Climate.ParameterPoint(p.temperature(),p.humidity(),new Climate.Parameter(p.continentalness().min(),inland),p.erosion(),p.depth(),p.weirdness(),p.offset());
                var interior=new Climate.ParameterPoint(p.temperature(),p.humidity(),new Climate.Parameter(inland+1,p.continentalness().max()),p.erosion(),p.depth(),p.weirdness(),p.offset());
                var coastal=choose(shore,original);var inner=choose(interior,original);
                addBiome(mapper,shore,coastal==null?original:coastal);
                addBiome(mapper,interior,inner==null?original:inner);
            }else{
                var biome=choose(p,original);
                addBiome(mapper,p,biome==null?original:biome);
            }
        }
    }
    private ResourceKey<Biome> choose(Climate.ParameterPoint p,ResourceKey<Biome> original){
        double t=midpoint(p.temperature()),h=midpoint(p.humidity());
        boolean flat=p.erosion().min()>=500;
        boolean chilly=t<-.15 || arctic&&t<.2;
        if(original==Biomes.LUSH_CAVES||original==Biomes.DRIPSTONE_CAVES||original==Biomes.DEEP_DARK)return null;
        if(original==Biomes.RIVER||original==Biomes.FROZEN_RIVER)return chilly?Biomes.FROZEN_RIVER:original;
        if(original==Biomes.BEACH||original==Biomes.SNOWY_BEACH||original==Biomes.STONY_SHORE){
            if(chilly)return Biomes.SNOWY_BEACH;
            return null;
        }
        if(p.continentalness().max()<=-1100){
            if(!chilly)return null;
            boolean deep=original==Biomes.DEEP_OCEAN||original==Biomes.DEEP_COLD_OCEAN||original==Biomes.DEEP_FROZEN_OCEAN||original==Biomes.DEEP_LUKEWARM_OCEAN;
            return deep?Biomes.DEEP_FROZEN_OCEAN:Biomes.FROZEN_OCEAN;
        }
        // Preserve the actual beach/ocean/river slots above, but use a broad
        // natural cold-land buffer before any custom taiga/tundra begins.
        if(p.continentalness().max()<=1200){
            if(chilly)return Biomes.SNOWY_PLAINS;
            if(t<.55)return Biomes.TAIGA;
            return null;
        }
        if(chilly && (original==Biomes.FROZEN_PEAKS||original==Biomes.JAGGED_PEAKS||original==Biomes.STONY_PEAKS
                ||original==Biomes.SNOWY_SLOPES||original==Biomes.GROVE||original==Biomes.WINDSWEPT_HILLS
                ||original==Biomes.WINDSWEPT_GRAVELLY_HILLS||original==Biomes.WINDSWEPT_FOREST))
            return NorthernBiomes.NORDIC_MOUNTAINS;
        if(chilly){
            // Preserve a broad Snowy Plains matrix in the coldest dry/flat slots.
            // Unlike replacing every snowy plains point, this leaves natural open connectors.
            if(h<-.35 || (p.erosion().min()>=5500&&h<.3))return Biomes.SNOWY_PLAINS;
            if(h>=.3)return NorthernBiomes.GRAND_FROSTED_NORDIC_TAIGA;
            if(h>=.1)return flat&&arctic?NorthernBiomes.GLACIAL_LAKES:NorthernBiomes.FROSTED_NORDIC_TAIGA;
            if(h>=-.1)return flat?NorthernBiomes.DEEP_FROZEN_TAIGA:NorthernBiomes.FROSTED_NORDIC_TAIGA;
            if(h>=-.35&&flat&&arctic)return NorthernBiomes.GLACIAL_LAKES;
            return NorthernBiomes.FROZEN_NORDIC_TUNDRA;
        }
        if(t<.2){
            if(h>=.3)return NorthernBiomes.GRAND_NORDIC_TAIGA;
            if(h>=.1)return NorthernBiomes.NORDIC_TAIGA;
            if(h>=-.1)return flat?NorthernBiomes.NORDIC_MEADOW:NorthernBiomes.NORDIC_TUNDRA;
            return h<-.35||!flat?NorthernBiomes.NORDIC_TUNDRA:NorthernBiomes.NORDIC_MEADOW;
        }
        if(t<.55){
            if(h>=.3)return NorthernBiomes.GRAND_NORDIC_TAIGA;
            if(h>=.1)return NorthernBiomes.NORDIC_TAIGA;
            return NorthernBiomes.NORDIC_MEADOW;
        }
        return null;
    }
}
