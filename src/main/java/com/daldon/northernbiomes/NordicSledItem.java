package com.daldon.northernbiomes;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;
/** A real, placeable vehicle item with collision checks. */
public final class NordicSledItem extends Item {
 private final boolean wheels;
 public NordicSledItem(boolean wheels){super(new Properties().stacksTo(1));this.wheels=wheels;}
 @Override public InteractionResult useOn(UseOnContext ctx){
   if(ctx.getClickedFace()!=Direction.UP)return InteractionResult.PASS;
   var level=ctx.getLevel();var p=ctx.getClickedPos().above();
   if(level.isClientSide)return InteractionResult.SUCCESS;
   NordicSled sled=(wheels?NorthernBiomes.CART_ENTITY.get():NorthernBiomes.SLED_ENTITY.get()).create(level);
   if(sled==null)return InteractionResult.FAIL;
   float yaw=ctx.getPlayer()==null?0:ctx.getPlayer().getYRot();
   sled.moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,yaw,0);
   if(!level.noCollision(sled)||!level.addFreshEntity(sled))return InteractionResult.FAIL;
   if(ctx.getPlayer()==null||!ctx.getPlayer().getAbilities().instabuild)ctx.getItemInHand().shrink(1);
   return InteractionResult.CONSUME;
 }
}
