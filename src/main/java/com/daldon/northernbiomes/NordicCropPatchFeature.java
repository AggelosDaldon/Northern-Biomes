package com.daldon.northernbiomes;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
public final class NordicCropPatchFeature extends Feature<NoneFeatureConfiguration> {
 public NordicCropPatchFeature(){super(NoneFeatureConfiguration.CODEC);}
 @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx){
  var level=ctx.level();var random=ctx.random();var origin=ctx.origin();
  NordicCrop crop=switch(random.nextInt(3)){case 0->NorthernBiomes.POTATO_CROP.get();case 1->NorthernBiomes.CARROT_CROP.get();default->NorthernBiomes.ONION_CROP.get();};
  boolean changed=false;
  for(int k=0;k<8;k++){
   BlockPos p=LargeLandformFeature.plantingSurface(level,origin.offset(random.nextInt(5)-2,0,random.nextInt(5)-2));
   if(!LargeLandformFeature.sameChunk(origin,p)||!level.ensureCanWrite(p)||!level.isEmptyBlock(p)||!level.getBlockState(p.below()).is(BlockTags.DIRT)||!(level.getBiome(p).is(NorthernBiomes.NORDIC_TAIGA)||level.getBiome(p).is(NorthernBiomes.GRAND_NORDIC_TAIGA)||level.getBiome(p).is(NorthernBiomes.NORDIC_MEADOW)))continue;
   level.setBlock(p,crop.defaultBlockState().setValue(CropBlock.AGE,7),2);changed=true;
  }
  return changed;
 }
}
