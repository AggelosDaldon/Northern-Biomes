package com.daldon.northernbiomes;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Static ice stalactites/stalagmites, with three tapered, stackable segments. */
public final class AlpineIcicleBlock extends Block {
    public static final BooleanProperty HANGING=BooleanProperty.create("hanging");
    public static final IntegerProperty SIZE=IntegerProperty.create("size",1,3);
    private static final VoxelShape[][] SHAPES=new VoxelShape[2][4];
    static {
        for(int s=1;s<=3;s++)for(int h=0;h<2;h++){
            int lower=s==1?3:s==2?4:6;
            int upper=s==1?1:s==2?3:4;
            int middle=(lower+upper+1)/2;
            VoxelShape a=box(8-lower,h==0?0:10,8-lower,8+lower,h==0?6:16,8+lower);
            VoxelShape b=box(8-middle,h==0?6:5,8-middle,8+middle,h==0?11:10,8+middle);
            VoxelShape c=box(8-upper,h==0?11:0,8-upper,8+upper,h==0?16:5,8+upper);
            SHAPES[h][s]=Shapes.or(a,b,c);
        }
    }
    public AlpineIcicleBlock(BlockBehaviour.Properties props){
        super(props);
        registerDefaultState(stateDefinition.any().setValue(HANGING,true).setValue(SIZE,1));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){
        builder.add(HANGING,SIZE);
    }
    @Override public VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext ctx){
        return SHAPES[state.getValue(HANGING)?1:0][state.getValue(SIZE)];
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx){
        BlockState s=defaultBlockState().setValue(HANGING,ctx.getClickedFace()!=Direction.UP);
        if(s.canSurvive(ctx.getLevel(),ctx.getClickedPos()))return s;
        s=s.cycle(HANGING);
        return s.canSurvive(ctx.getLevel(),ctx.getClickedPos())?s:null;
    }
    @Override public net.minecraft.world.InteractionResult use(BlockState state,net.minecraft.world.level.Level level,BlockPos pos,
            net.minecraft.world.entity.player.Player player,net.minecraft.world.InteractionHand hand,net.minecraft.world.phys.BlockHitResult hit){
        if(!player.getItemInHand(hand).is(asItem())||player.isShiftKeyDown())return net.minecraft.world.InteractionResult.PASS;
        if(!level.isClientSide)level.setBlock(pos,state.cycle(SIZE),3);
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public boolean canSurvive(BlockState state,LevelReader level,BlockPos pos){
        Direction support=state.getValue(HANGING)?Direction.UP:Direction.DOWN;
        BlockPos at=pos.relative(support);
        BlockState b=level.getBlockState(at);
        return b.is(this)&&b.getValue(HANGING).equals(state.getValue(HANGING))
                ||b.isFaceSturdy(level,at,support.getOpposite());
    }
    @Override public BlockState updateShape(BlockState state,Direction direction,BlockState neighbor,LevelAccessor level,BlockPos pos,BlockPos neighborPos){
        if(direction==(state.getValue(HANGING)?Direction.UP:Direction.DOWN)&&!canSurvive(state,level,pos))return Blocks.AIR.defaultBlockState();
        return super.updateShape(state,direction,neighbor,level,pos,neighborPos);
    }
}
