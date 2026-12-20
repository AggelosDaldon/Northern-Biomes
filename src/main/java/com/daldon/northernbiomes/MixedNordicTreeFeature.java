package com.daldon.northernbiomes;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
/** Only naturally placed trees use this selector; saplings always grow their own species. */
public final class MixedNordicTreeFeature extends Feature<NoneFeatureConfiguration>{
    private final boolean giant;
    public MixedNordicTreeFeature(boolean giant){super(NoneFeatureConfiguration.CODEC);this.giant=giant;}
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx){
        var biome=ctx.level().getBiome(ctx.origin());
        if(biome.is(NorthernBiomes.NORDIC_MOUNTAINS)||LargeLandformFeature.withinMountain(ctx,ctx.origin().getX(),ctx.origin().getZ()))return false;
        // Chestnuts are rare in normal taigas; alpine forests remain predominantly coniferous.
        if(!NorthernBiomes.barren(biome)&&!biome.is(NorthernBiomes.NORDIC_MOUNTAINS)
                &&ctx.random().nextInt(giant?22:34)==0&&new ChestnutTreeFeature(giant).place(ctx))return true;
        if(giant&&ctx.random().nextInt(5)<2&&new NordicTreeFeature(1).place(ctx))return true;
        return new NordicTreeFeature(giant).place(ctx);
    }
}
