package com.daldon.northernbiomes;

import com.mojang.datafixers.util.Pair;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.*;
import terrablender.api.Region;
import terrablender.api.RegionType;
import java.util.function.Consumer;

/** Two alternative northern climate palettes. Neither replaces terrain/noise settings. */
public final class NordicRegion extends Region {
    private final boolean arctic;
    public NordicRegion(boolean arctic){
        super(NorthernBiomes.id(arctic?"northern_arctic":"northern_overworld"),RegionType.OVERWORLD,arctic?4:6);
        this.arctic=arctic;
    }
    @Override public void addBiomes(Registry<Biome> registry, Consumer<Pair<Climate.ParameterPoint,ResourceKey<Biome>>> mapper){
        addModifiedVanillaOverworldBiomes(mapper,builder -> {
            builder.replaceBiome(Biomes.TAIGA,arctic?NorthernBiomes.NORDIC_TUNDRA:NorthernBiomes.NORDIC_TAIGA);
            builder.replaceBiome(Biomes.OLD_GROWTH_PINE_TAIGA,NorthernBiomes.GRAND_NORDIC_TAIGA);
            builder.replaceBiome(Biomes.OLD_GROWTH_SPRUCE_TAIGA,NorthernBiomes.GRAND_NORDIC_TAIGA);
            builder.replaceBiome(Biomes.SNOWY_TAIGA,arctic?NorthernBiomes.DEEP_FROZEN_TAIGA:NorthernBiomes.FROSTED_NORDIC_TAIGA);
            builder.replaceBiome(Biomes.SNOWY_PLAINS,arctic?NorthernBiomes.FROZEN_NORDIC_TUNDRA:NorthernBiomes.GRAND_FROSTED_NORDIC_TAIGA);
            builder.replaceBiome(Biomes.MEADOW,NorthernBiomes.NORDIC_MEADOW);
            builder.replaceBiome(Biomes.ICE_SPIKES,NorthernBiomes.GLACIAL_LAKES);
            builder.replaceBiome(Biomes.FROZEN_RIVER,NorthernBiomes.GLACIAL_LAKES);
            if(arctic)builder.replaceBiome(Biomes.PLAINS,NorthernBiomes.NORDIC_MEADOW);
        });
    }
}
