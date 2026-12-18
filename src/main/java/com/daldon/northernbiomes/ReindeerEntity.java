package com.daldon.northernbiomes;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import java.util.EnumSet;

/** A wild, passive herd animal. Babies, breeding, movement and coat variation persist on servers. */
public final class ReindeerEntity extends Animal {
    private static final EntityDataAccessor<Integer> COAT=SynchedEntityData.defineId(ReindeerEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> GRAZING=SynchedEntityData.defineId(ReindeerEntity.class,EntityDataSerializers.BOOLEAN);
    private static final Ingredient FOOD=Ingredient.of(Items.SWEET_BERRIES,Items.WHEAT);
    private float oldGrazeProgress,grazeProgress;
    public ReindeerEntity(EntityType<? extends Animal> type, Level level){super(type,level);}
    public static AttributeSupplier.Builder attributes(){return Animal.createMobAttributes().add(Attributes.MAX_HEALTH,24.0).add(Attributes.MOVEMENT_SPEED,.29).add(Attributes.FOLLOW_RANGE,24.0);}
    @Override protected void defineSynchedData(){super.defineSynchedData();entityData.define(COAT,0);entityData.define(GRAZING,false);}
    public int getCoat(){return entityData.get(COAT);}
    private void setCoat(int v){entityData.set(COAT,Math.floorMod(v,2));}
    public float getGrazeProgress(float partial){return oldGrazeProgress+(grazeProgress-oldGrazeProgress)*partial;}
    @Override public void tick(){super.tick();if(level().isClientSide){oldGrazeProgress=grazeProgress;grazeProgress=Math.max(0,Math.min(1,grazeProgress+(entityData.get(GRAZING)?.10F:-.12F)));}}
    @Override protected void registerGoals(){
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(1,new PanicGoal(this,1.55));
        goalSelector.addGoal(2,new AvoidEntityGoal<>(this,Wolf.class,9.0F,1.25,1.7));
        goalSelector.addGoal(3,new BreedGoal(this,1.0));
        goalSelector.addGoal(4,new TemptGoal(this,1.05,FOOD,false));
        goalSelector.addGoal(5,new FollowParentGoal(this,1.12));
        goalSelector.addGoal(6,new HerdGoal(this));
        goalSelector.addGoal(7,new GrazeGoal(this));
        goalSelector.addGoal(8,new WaterAvoidingRandomStrollGoal(this,.85));
        goalSelector.addGoal(9,new LookAtPlayerGoal(this,Player.class,7));
        goalSelector.addGoal(10,new RandomLookAroundGoal(this));
    }
    public static boolean checkReindeerSpawn(EntityType<ReindeerEntity> type, LevelAccessor level, MobSpawnType reason, BlockPos pos,RandomSource random){
        BlockState floor=level.getBlockState(pos.below());
        return (floor.is(BlockTags.DIRT)||floor.is(net.minecraft.world.level.block.Blocks.SNOW_BLOCK)) && Animal.isBrightEnoughToSpawn(level,pos);
    }
    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor level,DifficultyInstance difficulty,MobSpawnType reason,SpawnGroupData data,CompoundTag tag){
        setCoat(getRandom().nextInt(2));
        return super.finalizeSpawn(level,difficulty,reason,data==null?new AgeableMob.AgeableMobGroupData(.14F):data,tag);
    }
    @Override public boolean isFood(ItemStack stack){return FOOD.test(stack);}
    @Override public ReindeerEntity getBreedOffspring(ServerLevel level,AgeableMob other){
        ReindeerEntity baby=NorthernBiomes.REINDEER.get().create(level);
        if(baby!=null)baby.setCoat(other instanceof ReindeerEntity partner && getRandom().nextBoolean()?partner.getCoat():getCoat());
        return baby;
    }
    @Override public void addAdditionalSaveData(CompoundTag tag){super.addAdditionalSaveData(tag);tag.putInt("Coat",getCoat());}
    @Override public void readAdditionalSaveData(CompoundTag tag){super.readAdditionalSaveData(tag);setCoat(tag.getInt("Coat"));}
    @Override protected SoundEvent getAmbientSound(){return NorthernBiomes.REINDEER_AMBIENT.get();}
    @Override protected SoundEvent getHurtSound(DamageSource source){return NorthernBiomes.REINDEER_HURT.get();}
    @Override protected SoundEvent getDeathSound(){return NorthernBiomes.REINDEER_DEATH.get();}
    @Override public int getMaxSpawnClusterSize(){return 6;}
    @Override public int getAmbientSoundInterval(){return 200;}
    @Override protected void playStepSound(BlockPos pos,BlockState state){playSound(SoundEvents.GRASS_STEP,.15F,.86F+getRandom().nextFloat()*.22F);}

    /** Keeps scattered herd members within shouting distance without a permanent leader or extra entities. */
    private static final class HerdGoal extends Goal{
        private final ReindeerEntity mob;private ReindeerEntity companion;private int repath;
        HerdGoal(ReindeerEntity mob){this.mob=mob;setFlags(EnumSet.of(Flag.MOVE));}
        @Override public boolean canUse(){
            if(mob.isBaby()||mob.getRandom().nextInt(45)!=0)return false;
            companion=null;double best=18*18;
            for(ReindeerEntity other:mob.level().getEntitiesOfClass(ReindeerEntity.class,mob.getBoundingBox().inflate(18,5,18),e->e!=mob&&!e.isBaby()&&e.isAlive())){
                double d=mob.distanceToSqr(other);
                if(d<best){best=d;companion=other;}
            }
            return companion!=null&&best>7*7;
        }
        @Override public boolean canContinueToUse(){return companion!=null&&companion.isAlive()&&mob.distanceToSqr(companion)>5*5&&mob.distanceToSqr(companion)<22*22;}
        @Override public void start(){repath=0;}
        @Override public void tick(){if(--repath<=0){repath=12;mob.getNavigation().moveTo(companion,1.02);}}
        @Override public void stop(){companion=null;mob.getNavigation().stop();}
    }
    /** A non-destructive grazing idle; the head animation runs on all watching clients. */
    private static final class GrazeGoal extends Goal{
        private final ReindeerEntity mob;private int ticks;
        GrazeGoal(ReindeerEntity mob){this.mob=mob;setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
        @Override public boolean canUse(){return !mob.isBaby() && !mob.isInWater() && mob.onGround() && mob.getRandom().nextInt(170)==0 && mob.level().getBlockState(mob.blockPosition().below()).is(BlockTags.DIRT);}
        @Override public void start(){mob.getNavigation().stop();ticks=35+mob.getRandom().nextInt(30);mob.entityData.set(GRAZING,true);}
        @Override public boolean canContinueToUse(){return ticks>0 && mob.onGround();}
        @Override public void tick(){ticks--;}
        @Override public void stop(){mob.entityData.set(GRAZING,false);}
    }
}
