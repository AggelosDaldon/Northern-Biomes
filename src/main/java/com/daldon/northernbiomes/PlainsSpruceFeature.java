package com.daldon.northernbiomes;

import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Very occasional small spruce on the open frozen plains. */
public final class PlainsSpruceFeature extends Feature<NoneFeatureConfiguration>{
    private final NordicTreeFeature spruce=new NordicTreeFeature(0,true);
    public PlainsSpruceFeature(){super(NoneFeatureConfiguration.CODEC);}
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx){
        return ctx.level().getBiome(ctx.origin()).is(NorthernBiomes.NORDIC_FROZEN_PLAINS)
                &&!LargeLandformFeature.withinMountain(ctx,ctx.origin().getX(),ctx.origin().getZ())
                &&spruce.place(ctx);
    }
}
