package com.daldon.northernbiomes;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
/** Clean residual vegetation after raw terrain and the vegetation step. */
public final class LandformCleanupFeature extends Feature<NoneFeatureConfiguration>{
    public LandformCleanupFeature(){super(NoneFeatureConfiguration.CODEC);}
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx){return LargeLandformFeature.cleanSurface(ctx);}
}
