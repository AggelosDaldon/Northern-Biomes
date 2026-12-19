package com.daldon.northernbiomes;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.*;
import terrablender.api.Region;
import terrablender.api.RegionType;
import java.util.function.Consumer;
/** A standard TerraBlender overworld region that only substitutes existing taiga climate slots.
 * Terrain/height/noise settings remain owned by Minecraft or Tectonic. */
public final class NordicRegion extends Region {
    public NordicRegion(){super(NorthernBiomes.id("northern_overworld"),RegionType.OVERWORLD,6);}
    @Override public void addBiomes(Registry<Biome> registry, Consumer<Pair<Climate.ParameterPoint,ResourceKey<Biome>>> mapper){
        addModifiedVanillaOverworldBiomes(mapper,builder -> {
            builder.replaceBiome(Biomes.TAIGA,NorthernBiomes.NORDIC_TAIGA);
            builder.replaceBiome(Biomes.OLD_GROWTH_PINE_TAIGA,NorthernBiomes.GRAND_NORDIC_TAIGA);
            builder.replaceBiome(Biomes.OLD_GROWTH_SPRUCE_TAIGA,NorthernBiomes.GRAND_NORDIC_TAIGA);
            builder.replaceBiome(Biomes.SNOWY_TAIGA,NorthernBiomes.FROSTED_NORDIC_TAIGA);
            builder.replaceBiome(Biomes.SNOWY_PLAINS,NorthernBiomes.GRAND_FROSTED_NORDIC_TAIGA);
        });
    }
}
