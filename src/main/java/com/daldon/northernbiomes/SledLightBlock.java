package com.daldon.northernbiomes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
/** A short-lived invisible light block used only in empty space near a lit sled. */
public final class SledLightBlock extends Block {
    public SledLightBlock(Properties props){super(props);}
    @Override public RenderShape getRenderShape(BlockState state){return RenderShape.INVISIBLE;}
    @Override public void tick(BlockState state,ServerLevel world,BlockPos pos,RandomSource random){
        if(world.getEntitiesOfClass(NordicSled.class,new AABB(pos).inflate(2),s->s.hasLantern()&&s.isLit()&&pos.equals(s.lightPosition())).isEmpty())world.removeBlock(pos,false);
        else world.scheduleTick(pos,this,12);
    }
}
