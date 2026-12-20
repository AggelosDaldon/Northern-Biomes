package com.daldon.northernbiomes;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.ToolActions;
import static com.daldon.northernbiomes.NorthernBiomes.*;

final class Timber {
    static void init(){
        ITEMS.register("timber_saw",()->new Item(new Item.Properties().stacksTo(1)){
            @Override public boolean hasCraftingRemainingItem(ItemStack stack){return true;}
            @Override public ItemStack getCraftingRemainingItem(ItemStack stack){return stack.copyWithCount(1);}
        });
        for(String wood:new String[]{"nordic_spruce","chestnut"}){
            block(wood+"_fine_wood",()->new RotatedPillarBlock(props(Blocks.SPRUCE_LOG)));
            var stripped=block("stripped_round_"+wood+"_log",()->new RotatedPillarBlock(props(Blocks.STRIPPED_SPRUCE_LOG).noOcclusion()));
            block("round_"+wood+"_log",()->new RotatedPillarBlock(props(Blocks.SPRUCE_LOG).noOcclusion()){
                @Override public BlockState getToolModifiedState(BlockState state,UseOnContext ctx,net.minecraftforge.common.ToolAction action,boolean simulate){
                    if(action==ToolActions.AXE_STRIP&&ctx.getItemInHand().canPerformAction(action))
                        return stripped.get().defaultBlockState().setValue(AXIS,state.getValue(AXIS));
                    return super.getToolModifiedState(state,ctx,action,simulate);
                }
            });
        }
    }
}
