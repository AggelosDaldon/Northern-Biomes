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
        super(NorthernBiomes.id(arctic?"northern_arctic":"northern_overworld"),RegionType.OVERWORLD,arctic?12:18);
        this.arctic=arctic;
    }
    private static double midpoint(Climate.Parameter p){return (p.min()+p.max())/20000.0;}
    @Override public void addBiomes(Registry<Biome> registry, Consumer<Pair<Climate.ParameterPoint,ResourceKey<Biome>>> mapper){
        // Remap contiguous temperature/humidity bands instead of the many narrow vanilla
        // biome variants. Keep the original climate points, depth, waterways and ocean slots.
        for(var pair:new ModifiedVanillaOverworldBuilder().build()){
            var p=pair.getFirst(); var original=pair.getSecond();
            var biome=choose(p,original);
            addBiome(mapper,p,biome==null?original:biome);
        }
    }
    private ResourceKey<Biome> choose(Climate.ParameterPoint p,ResourceKey<Biome> original){
        if(p.continentalness().max()<=-1100 || original==Biomes.RIVER || original==Biomes.FROZEN_RIVER
                || original==Biomes.LUSH_CAVES || original==Biomes.DRIPSTONE_CAVES || original==Biomes.DEEP_DARK
                || original==Biomes.BEACH || original==Biomes.SNOWY_BEACH || original==Biomes.STONY_SHORE
                )
            return null;
        double t=midpoint(p.temperature()),h=midpoint(p.humidity());
        boolean flat=p.erosion().min()>=500;
        if(t<.2 && (original==Biomes.FROZEN_PEAKS||original==Biomes.JAGGED_PEAKS||original==Biomes.STONY_PEAKS
                ||original==Biomes.SNOWY_SLOPES||original==Biomes.GROVE||original==Biomes.WINDSWEPT_HILLS
                ||original==Biomes.WINDSWEPT_GRAVELLY_HILLS||original==Biomes.WINDSWEPT_FOREST))
            return NorthernBiomes.NORDIC_MOUNTAINS;
        if(t<-.15){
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
            if(h>=-.1)return arctic?NorthernBiomes.NORDIC_TUNDRA:NorthernBiomes.NORDIC_MEADOW;
            return flat||!arctic?NorthernBiomes.NORDIC_MEADOW:NorthernBiomes.NORDIC_TUNDRA;
        }
        if(t<.55&&(original==Biomes.PLAINS||original==Biomes.SUNFLOWER_PLAINS||original==Biomes.MEADOW
                ||original==Biomes.FOREST||original==Biomes.BIRCH_FOREST||original==Biomes.OLD_GROWTH_BIRCH_FOREST)){
            if(h>=.3)return NorthernBiomes.GRAND_NORDIC_TAIGA;
            if(h>=.1&&arctic)return NorthernBiomes.NORDIC_TAIGA;
            return NorthernBiomes.NORDIC_MEADOW;
        }
        return null;
    }
}
