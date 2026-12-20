package com.daldon.northernbiomes;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
/** Forest placement after the terrain pass, so trees grow on the actual benches. */
public final class MountainForestFeature extends Feature<NoneFeatureConfiguration>{
    public MountainForestFeature(){super(NoneFeatureConfiguration.CODEC);}
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx){return LargeLandformFeature.decorateMountain(ctx);}
}
