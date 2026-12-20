package com.daldon.northernbiomes;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
/** Only naturally placed trees use this selector; saplings always grow their own species. */
public final class MixedNordicTreeFeature extends Feature<NoneFeatureConfiguration>{
    private final boolean giant;
    public MixedNordicTreeFeature(boolean giant){super(NoneFeatureConfiguration.CODEC);this.giant=giant;}
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx){
        if(!NorthernBiomes.barren(ctx.level().getBiome(ctx.origin()))&&ctx.random().nextInt(11)==0&&new ChestnutTreeFeature().place(ctx))return true;
        return new NordicTreeFeature(giant).place(ctx);
    }
}
