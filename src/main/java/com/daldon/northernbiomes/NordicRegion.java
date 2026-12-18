package com.daldon.northernbiomes;

import com.mojang.datafixers.util.Pair;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.*;
import terrablender.api.Region;
import terrablender.api.RegionType;
import terrablender.api.VanillaParameterOverlayBuilder;
import java.util.function.Consumer;

/** Only claims cool, inland terrain with medium-high erosion rather than mountains or oceans. */
public final class NordicRegion extends Region {
    public NordicRegion() { super(NorthernBiomes.id("northern_overworld"), RegionType.OVERWORLD, 6); }
    @Override public void addBiomes(Registry<Biome> registry, Consumer<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> mapper) {
        VanillaParameterOverlayBuilder overlay = new VanillaParameterOverlayBuilder();
        for (float depth : new float[]{0.0F, 1.0F}) {
            overlay.add(Climate.parameters(
                Climate.Parameter.span(-0.45F, -0.15F), // cool
                Climate.Parameter.span(-0.1F, 1.0F), // moderate to damp
                Climate.Parameter.span(0.03F, 1.0F), // inland only
                Climate.Parameter.span(0.05F, 0.55F), // moderate-high erosion, flatter terrain
                Climate.Parameter.point(depth),
                Climate.Parameter.span(-0.55F, 0.55F), // avoid peaks
                0F), NorthernBiomes.NORDIC_TAIGA);
        }
        overlay.build().forEach(mapper);
    }
}
