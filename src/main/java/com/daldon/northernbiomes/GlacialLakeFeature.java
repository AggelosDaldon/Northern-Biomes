package com.daldon.northernbiomes;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
/** Kept as a no-op for registry/datapack/save compatibility. Lakes are planned separately. */
public final class GlacialLakeFeature extends Feature<NoneFeatureConfiguration>{
    public GlacialLakeFeature(){super(NoneFeatureConfiguration.CODEC);}
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx){return false;}
}
