package com.daldon.northernbiomes;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Decoration that can be replanted on normal forest soil. */
public final class NordicGroundPlant extends BushBlock {
    private final VoxelShape outline;
    NordicGroundPlant(Properties properties,boolean shrub){
        super(properties);
        outline=shrub?Block.box(1,0,1,15,12,15):Block.box(2,0,2,14,13,14);
    }
    @Override protected boolean mayPlaceOn(BlockState state,BlockGetter level,BlockPos pos){return state.is(net.minecraft.world.level.block.Blocks.SNOW_BLOCK) || super.mayPlaceOn(state,level,pos);}
    @Override public VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext ctx){
        Vec3 offset=state.getOffset(level,pos);return outline.move(offset.x,offset.y,offset.z);
    }
}
