package com.daldon.northernbiomes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Upgrade loaded original deer only when their authentic Alpine entity is available.
 * A failed insertion leaves the old animal intact. */
@Mod.EventBusSubscriber(modid=NorthernBiomes.ID)
public final class AlpineMigration {
 @SubscribeEvent public static void onTick(LivingEvent.LivingTickEvent event){
    if(!(event.getEntity() instanceof ReindeerEntity old) || !(old.level() instanceof ServerLevel level)
        || old.tickCount%20!=10 || !old.isAlive() || old.isPassenger() || old.isVehicle()
        || AlpineSpawns.preferredType()==NorthernBiomes.REINDEER.get())return;
    if(old.isLeashed() && (old.getLeashHolder()==null || old.getLeashHolder() instanceof NordicSled))return;
    if(!(AlpineSpawns.preferredType().create(level) instanceof AbstractHorse replacement))return;
    replacement.moveTo(old.getX(),old.getY(),old.getZ(),old.getYRot(),old.getXRot());
    replacement.setAge(old.getAge());
    replacement.setCustomName(old.getCustomName());replacement.setCustomNameVisible(old.isCustomNameVisible());
    replacement.setTamed(old.isTame());replacement.setOwnerUUID(old.getOwnerUUID());
    if(old.isTame()||old.isPersistenceRequired())replacement.setPersistenceRequired();
    replacement.setHealth(Math.max(1,replacement.getMaxHealth()*old.getHealth()/old.getMaxHealth()));
    old.getTags().forEach(replacement::addTag);
    old.getActiveEffects().forEach(effect->replacement.addEffect(new MobEffectInstance(effect)));
    replacement.getPersistentData().merge(old.getPersistentData().copy());
    replacement.getPersistentData().putBoolean("NorthernBiomesStay",old.isOrderedToSit());
    var holder=old.getLeashHolder();
    if(level.addFreshEntity(replacement)){
      if(holder!=null){old.dropLeash(true,false);replacement.setLeashedTo(holder,true);}
      old.discard();
    }
 }
}
