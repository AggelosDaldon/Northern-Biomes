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
    public static final net.minecraft.world.level.block.state.properties.BooleanProperty FROSTED=net.minecraft.world.level.block.state.properties.BooleanProperty.create("frosted");
    private final VoxelShape outline;
    NordicGroundPlant(Properties properties,boolean shrub){
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FROSTED,false));
        outline=shrub?Block.box(1,0,1,15,12,15):Block.box(2,0,2,14,13,14);
    }
    @Override protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block,BlockState> builder){builder.add(FROSTED);}
    public BlockState stateFor(BlockGetter level,BlockPos pos){return defaultBlockState().setValue(FROSTED,this==NorthernBiomes.GRASS.get()&&level.getBlockState(pos.below()).is(net.minecraft.world.level.block.Blocks.SNOW_BLOCK));}
    @Override public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext ctx){return stateFor(ctx.getLevel(),ctx.getClickedPos());}
    @Override public BlockState updateShape(BlockState state,net.minecraft.core.Direction dir,BlockState neighbor,net.minecraft.world.level.LevelAccessor level,BlockPos pos,BlockPos neighborPos){
        BlockState next=super.updateShape(state,dir,neighbor,level,pos,neighborPos);
        return next.is(this)&&dir==net.minecraft.core.Direction.DOWN?stateFor(level,pos):next;
    }
    @Override protected boolean mayPlaceOn(BlockState state,BlockGetter level,BlockPos pos){return state.is(net.minecraft.world.level.block.Blocks.SNOW_BLOCK) || super.mayPlaceOn(state,level,pos);}
    @Override public VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext ctx){
        Vec3 offset=state.getOffset(level,pos);return outline.move(offset.x,offset.y,offset.z);
    }
}
