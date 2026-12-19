package com.daldon.northernbiomes;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import java.util.EnumSet;
import java.util.Optional;
import java.util.UUID;

/** Server-owned terrestrial vehicle. A real leash holds the animal and the driver steers the sled. */
public final class NordicSled extends Entity {
    private static final EntityDataAccessor<Integer> BLANKET=SynchedEntityData.defineId(NordicSled.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> CHEST=SynchedEntityData.defineId(NordicSled.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> LANTERN=SynchedEntityData.defineId(NordicSled.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> LIT=SynchedEntityData.defineId(NordicSled.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Optional<UUID>> DEER=SynchedEntityData.defineId(NordicSled.class,EntityDataSerializers.OPTIONAL_UUID);
    private final SimpleContainer storage=new SimpleContainer(27){
        @Override public boolean stillValid(Player player){return NordicSled.this.isAlive()&&hasChest()&&player.distanceToSqr(NordicSled.this)<64;}
    };
    private int missingDeerTicks, interpolation;
    private double lerpX,lerpY,lerpZ;
    private float lerpYaw, wheelAngle, previousWheelAngle;
    public float wheelAngle(float partial){return Mth.lerp(partial,previousWheelAngle,wheelAngle);}
    private BlockPos lastLight;
    public NordicSled(EntityType<? extends NordicSled> type,Level level){super(type,level);setMaxUpStep(.65F);}
    @Override protected void defineSynchedData(){entityData.define(BLANKET,-1);entityData.define(CHEST,false);entityData.define(LANTERN,false);entityData.define(LIT,false);entityData.define(DEER,Optional.empty());}
    public boolean hasWheels(){return getType()==NorthernBiomes.CART_ENTITY.get();}
    public int blanketColor(){return entityData.get(BLANKET);}
    public boolean hasChest(){return entityData.get(CHEST);}
    public boolean hasLantern(){return entityData.get(LANTERN);}
    public boolean isLit(){return entityData.get(LIT);}
    public BlockPos lightPosition(){return BlockPos.containing(getX(),getY()+1.05,getZ());}
    public boolean hitched(){return entityData.get(DEER).isPresent();}
    private Mob deer(){
        if(!(level() instanceof ServerLevel sl))return null;
        return entityData.get(DEER).map(sl::getEntity).filter(Mob.class::isInstance).map(Mob.class::cast).orElse(null);
    }
    private static boolean isDeer(Mob mob){
        return mob instanceof ReindeerEntity||mob.getType()==AlpineSpawns.preferredType()&&mob.getType()!=NorthernBiomes.REINDEER.get();
    }
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket(){return NetworkHooks.getEntitySpawningPacket(this);}
    @Override public boolean isPickable(){return isAlive();}
    @Override public boolean isPushable(){return false;}
    @Override public boolean canCollideWith(Entity other){return other!=deer()&&!hasPassenger(other)&&super.canCollideWith(other);}
    @Override protected boolean canAddPassenger(Entity rider){return rider instanceof Player&&getPassengers().size()<1;}
    @Override public double getPassengersRidingOffset(){return hasWheels()?.73:.56;}
    @Override protected void positionRider(Entity passenger,Entity.MoveFunction move){
        if(!hasPassenger(passenger))return;
        Vec3 offset=new Vec3(0,0,-.24).yRot(-getYRot()*Mth.DEG_TO_RAD);
        move.accept(passenger,getX()+offset.x,getY()+getPassengersRidingOffset()+passenger.getMyRidingOffset(),getZ()+offset.z);
    }
    @Override public void lerpTo(double x,double y,double z,float yaw,float pitch,int steps,boolean teleport){
        if(teleport){setPos(x,y,z);setYRot(yaw);interpolation=0;return;}
        lerpX=x;lerpY=y;lerpZ=z;lerpYaw=yaw;interpolation=Math.max(1,steps);
    }
    @Override public void tick(){
        super.tick();
        if(level().isClientSide){
            double ox=getX(),oz=getZ();previousWheelAngle=wheelAngle;
            if(interpolation>0){setPos(getX()+(lerpX-getX())/interpolation,getY()+(lerpY-getY())/interpolation,getZ()+(lerpZ-getZ())/interpolation);setYRot(getYRot()+Mth.wrapDegrees(lerpYaw-getYRot())/interpolation);interpolation--;}
            wheelAngle+=(float)Math.sqrt((getX()-ox)*(getX()-ox)+(getZ()-oz)*(getZ()-oz))*3.6F;
            return;
        }
        Mob animal=deer();
        if(hitched()){
            if(animal==null){if(++missingDeerTicks>100)entityData.set(DEER,Optional.empty());}
            else if(!animal.isAlive()||animal.getLeashHolder()!=this){entityData.set(DEER,Optional.empty());animal=null;}
            else {missingDeerTicks=0;if(!animal.goalSelector.getAvailableGoals().stream().anyMatch(g->g.getGoal() instanceof HitchGoal))animal.goalSelector.addGoal(0,new HitchGoal(animal));}
        }
        double vertical=onGround()?0:Math.max(-.65,getDeltaMovement().y-.045);
        Vec3 drive=Vec3.ZERO;
        if(animal!=null && getFirstPassenger() instanceof Player rider && !animal.isInWater()){
            float forward=Mth.clamp(rider.zza,-.35F,1F);
            if(Math.abs(forward)>.01F||Math.abs(rider.xxa)>.01F){
                float turn=rider.xxa*3.4F;
                setYRot(getYRot()-turn);
                if(Math.abs(rider.xxa)<.05F&&Math.abs(forward)>.02F)setYRot(getYRot()+Mth.clamp(Mth.wrapDegrees(rider.getYRot()-getYRot()),-3F,3F));
            }
            BlockPos floor=blockPosition().below();var bs=level().getBlockState(floor);
            boolean snow=bs.is(BlockTags.SNOW)||level().getBlockState(blockPosition()).is(Blocks.SNOW);
            double speed=hasWheels()?(snow?.17:.31):(snow?.34:.145);
            if(bs.is(BlockTags.ICE))speed=hasWheels()?.17:.37;
            Vec3 target=front();
            // The sled waits until its reindeer has reached the harness position.
            if(animal.position().distanceToSqr(target)<2.1 && Math.abs(animal.getY()-getY())<1.6){
                drive=Vec3.directionFromRotation(0,getYRot()).scale(speed*forward);
            }
        }
        setDeltaMovement(drive.x,vertical,drive.z);
        move(MoverType.SELF,getDeltaMovement());
        if(drive.lengthSqr()>.01 && tickCount%9==0)playSound(hasWheels()?net.minecraft.sounds.SoundEvents.WOOD_STEP:net.minecraft.sounds.SoundEvents.SNOW_STEP,.23F,.85F+random.nextFloat()*.15F);
        if(animal!=null){
            Vec3 target=front();
            Vec3 delta=target.subtract(animal.position());
            if(delta.lengthSqr()>85){unhitch(animal,true);}
            else{
                animal.getNavigation().stop();
                Vec3 planar=new Vec3(delta.x,0,delta.z);
                if(planar.lengthSqr()>.0025){
                    Vec3 step=planar.scale(Math.min(1,.40/Math.max(.001,planar.length())));
                    animal.move(MoverType.SELF,step);
                }
                animal.setYRot(getYRot());animal.setYHeadRot(getYRot());animal.yBodyRot=getYRot();
                animal.setDeltaMovement(0,animal.getDeltaMovement().y,0);
            }
        }
        updateLight();
    }
    private Vec3 front(){return position().add(Vec3.directionFromRotation(0,getYRot()).scale(2.35));}
    private void updateLight(){
        if(!(level() instanceof ServerLevel sl))return;
        BlockPos target=hasLantern()&&isLit()?lightPosition():null;
        if(lastLight!=null&&!lastLight.equals(target)&&sl.hasChunkAt(lastLight)&&sl.getBlockState(lastLight).is(NorthernBiomes.SLED_LIGHT.get()))sl.removeBlock(lastLight,false);
        lastLight=null;
        if(target!=null&&sl.hasChunkAt(target)){
            if(sl.getBlockState(target).isAir()&&!sl.getBlockState(target).is(NorthernBiomes.SLED_LIGHT.get())){
                sl.setBlock(target,NorthernBiomes.SLED_LIGHT.get().defaultBlockState(),3);sl.scheduleTick(target,NorthernBiomes.SLED_LIGHT.get(),12);
            }
            if(sl.getBlockState(target).is(NorthernBiomes.SLED_LIGHT.get()))lastLight=target;
        }
    }
    private boolean attach(Player player){
        if(hitched())return false;
        Mob animal=level().getEntitiesOfClass(Mob.class,getBoundingBox().inflate(6),m->isDeer(m)&&m.isAlive()&&!m.isBaby()&&!m.isVehicle()&&m.getLeashHolder()==player)
          .stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if(animal==null)return false;
        if(animal instanceof ReindeerEntity deer){deer.setOrderedToSit(false);deer.setInSittingPose(false);}
        animal.getPersistentData().putBoolean("NorthernBiomesStay",false);
        animal.setLeashedTo(this,true);entityData.set(DEER,Optional.of(animal.getUUID()));missingDeerTicks=0;
        player.displayClientMessage(Component.translatable("message.northern_biomes.sled_hitched"),true);return true;
    }
    private void unhitch(Mob animal,boolean drop){
        if(animal!=null&&animal.getLeashHolder()==this)animal.dropLeash(true,drop);
        entityData.set(DEER,Optional.empty());
    }
    private static ItemStack carpet(int color){return new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("minecraft",DyeColor.byId(color).getName()+"_carpet")));}
    private static void give(Player player,ItemStack stack){if(!player.addItem(stack))player.drop(stack,false);}
    private static void consume(Player player,ItemStack stack){if(!player.getAbilities().instabuild)stack.shrink(1);}
    @Override public InteractionResult interactAt(Player p,Vec3 local,InteractionHand hand){
        Vec3 rel=local.yRot(getYRot()*Mth.DEG_TO_RAD);
        if(hasLantern()&&p.getItemInHand(hand).isEmpty()&&rel.y>.74&&rel.x>.44&&rel.z>.35){
            if(!level().isClientSide){
                if(p.isShiftKeyDown()){entityData.set(LANTERN,false);entityData.set(LIT,false);give(p,new ItemStack(Items.LANTERN));}
                else entityData.set(LIT,!isLit());
                updateLight();
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return InteractionResult.PASS;
    }
    @Override public InteractionResult interact(Player player,InteractionHand hand){
        ItemStack stack=player.getItemInHand(hand);
        boolean client=level().isClientSide;
        if(stack.is(Items.LEAD)&&player.isShiftKeyDown()&&hitched()){
            if(!client){unhitch(deer(),true);player.displayClientMessage(Component.translatable("message.northern_biomes.sled_unhitched"),true);}
            return InteractionResult.sidedSuccess(client);
        }
        if(!hitched()&&(stack.isEmpty()||stack.is(Items.LEAD))){
            if(client && stack.is(Items.LEAD))return InteractionResult.SUCCESS;
            if(!client && attach(player))return InteractionResult.CONSUME;
            if(stack.is(Items.LEAD)){if(!client)player.displayClientMessage(Component.translatable("message.northern_biomes.sled_need_deer"),true);return InteractionResult.sidedSuccess(client);}
        }
        if(stack.getItem() instanceof BlockItem block && block.getBlock() instanceof WoolCarpetBlock carpet){
            if(!client){int old=blanketColor();entityData.set(BLANKET,carpet.getColor().getId());consume(player,stack);if(old>=0&&!player.getAbilities().instabuild)give(player,carpet(old));}
            return InteractionResult.sidedSuccess(client);
        }
        if(stack.getItem() instanceof DyeItem dye&&blanketColor()>=0){
            if(!client){entityData.set(BLANKET,dye.getDyeColor().getId());consume(player,stack);}
            return InteractionResult.sidedSuccess(client);
        }
        if(stack.is(Items.CHEST)&&!hasChest()){
            if(!client){entityData.set(CHEST,true);consume(player,stack);}
            return InteractionResult.sidedSuccess(client);
        }
        if(stack.is(Items.LANTERN)&&!hasLantern()){
            if(!client){entityData.set(LANTERN,true);entityData.set(LIT,true);consume(player,stack);updateLight();}
            return InteractionResult.sidedSuccess(client);
        }
        if(player.isShiftKeyDown()&&stack.is(Items.SHEARS)&&blanketColor()>=0){
            if(!client){give(player,carpet(blanketColor()));entityData.set(BLANKET,-1);}
            return InteractionResult.sidedSuccess(client);
        }
        if(player.isShiftKeyDown()&&stack.getItem() instanceof AxeItem&&hasChest()){
            if(!client){if(storage.isEmpty()){entityData.set(CHEST,false);give(player,new ItemStack(Items.CHEST));}else player.displayClientMessage(Component.translatable("message.northern_biomes.sled_chest_full"),true);}
            return InteractionResult.sidedSuccess(client);
        }
        if(player.isShiftKeyDown()&&stack.isEmpty()){
            if(!client){if(hasChest())player.openMenu(new SimpleMenuProvider((id,inv,p)->ChestMenu.threeRows(id,inv,storage),Component.translatable("container.northern_biomes.sled")));else if(hasLantern()){entityData.set(LIT,!isLit());updateLight();}else if(hitched())unhitch(deer(),true);}
            return InteractionResult.sidedSuccess(client);
        }
        if(stack.isEmpty()){
            if(!client)player.startRiding(this);
            return InteractionResult.sidedSuccess(client);
        }
        return InteractionResult.PASS;
    }
    @Override public boolean hurt(DamageSource source,float amount){
        if(isInvulnerableTo(source))return false;
        if(!level().isClientSide&&isAlive()){
            unhitch(deer(),true);ejectPassengers();
            if(level().getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)){
                if(!(source.getEntity() instanceof Player p&&p.getAbilities().instabuild))spawnAtLocation(hasWheels()?NorthernBiomes.CART.get():NorthernBiomes.SLED.get());
                if(blanketColor()>=0)spawnAtLocation(carpet(blanketColor()));
                if(hasChest())spawnAtLocation(Items.CHEST);
                if(hasLantern())spawnAtLocation(Items.LANTERN);
                Containers.dropContents(level(),this,storage);storage.clearContent();
            }
            discard();
        }
        return true;
    }
    @Override public void remove(RemovalReason reason){
        if(!level().isClientSide&&reason.shouldDestroy()){
            unhitch(deer(),true);
            if(lastLight!=null && level().hasChunkAt(lastLight)&&level().getBlockState(lastLight).is(NorthernBiomes.SLED_LIGHT.get()))level().removeBlock(lastLight,false);
        }
        super.remove(reason);
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag){
        tag.putInt("Blanket",blanketColor());tag.putBoolean("Chest",hasChest());tag.putBoolean("Lantern",hasLantern());tag.putBoolean("Lit",isLit());
        entityData.get(DEER).ifPresent(u->tag.putUUID("Deer",u));tag.put("Storage",storage.createTag());
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag){
        entityData.set(BLANKET,tag.contains("Blanket")?Mth.clamp(tag.getInt("Blanket"),-1,15):-1);entityData.set(CHEST,tag.getBoolean("Chest"));
        entityData.set(LANTERN,tag.getBoolean("Lantern"));entityData.set(LIT,tag.getBoolean("Lit")&&hasLantern());
        entityData.set(DEER,tag.hasUUID("Deer")?Optional.of(tag.getUUID("Deer")):Optional.empty());storage.fromTag(tag.getList("Storage",10));
    }
    private static final class HitchGoal extends Goal{
        final Mob mob;
        HitchGoal(Mob mob){this.mob=mob;setFlags(EnumSet.of(Flag.MOVE,Flag.JUMP));}
        @Override public boolean canUse(){return mob.getLeashHolder() instanceof NordicSled s&&s.hitched();}
        @Override public boolean canContinueToUse(){return canUse();}
        @Override public void tick(){mob.getNavigation().stop();}
    }
}
