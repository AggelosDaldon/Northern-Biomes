package com.daldon.northernbiomes;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Hardy crops may survive on natural dirt as well as farmed soil. */
public final class NordicCrop extends CropBlock {
    private final Supplier<? extends ItemLike> seed;
    public NordicCrop(Properties props,Supplier<? extends ItemLike> seed){super(props);this.seed=seed;}
    @Override protected ItemLike getBaseSeedId(){return seed.get();}
    @Override protected boolean mayPlaceOn(BlockState state,BlockGetter level,BlockPos pos){return state.is(BlockTags.DIRT)||super.mayPlaceOn(state,level,pos);}
}
