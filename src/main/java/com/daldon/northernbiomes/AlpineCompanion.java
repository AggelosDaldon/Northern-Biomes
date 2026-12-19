package com.daldon.northernbiomes;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.EnumSet;

/** Additional Northern Biomes interactions with the separately installed reindeer. */
@Mod.EventBusSubscriber(modid=NorthernBiomes.ID)
public final class AlpineCompanion {
    private static final String STAY = "NorthernBiomesStay";
    private static boolean alpine(AbstractHorse horse){
        return AlpineSpawns.ALPINE_REINDEER.equals(ForgeRegistries.ENTITY_TYPES.getKey(horse.getType()));
    }
    @SubscribeEvent public static void onJoin(EntityJoinLevelEvent event){
        if(!event.getLevel().isClientSide() && event.getEntity() instanceof AbstractHorse horse && alpine(horse)
            && horse.goalSelector.getAvailableGoals().stream().noneMatch(g->g.getGoal() instanceof CompanionGoal)){
            horse.goalSelector.addGoal(1,new CompanionGoal(horse));
        }
    }
    @SubscribeEvent public static void onInteract(PlayerInteractEvent.EntityInteract event){
        if(!(event.getTarget() instanceof AbstractHorse horse) || !alpine(horse))return;
        Player player=event.getEntity();
        var stack=event.getItemStack();
        boolean own=player.getUUID().equals(horse.getOwnerUUID());
        boolean server=!event.getLevel().isClientSide;
        if(!horse.isTamed() && stack.is(NorthernBiomes.GRASS.get().asItem())){
            if(server){
                if(!player.getAbilities().instabuild) stack.shrink(1);
                if(horse.getRandom().nextInt(3)==0 && !ForgeEventFactory.onAnimalTame(horse,player)){
                    horse.setTamed(true);horse.setOwnerUUID(player.getUUID());horse.getNavigation().stop();
                    horse.setPersistenceRequired();horse.level().broadcastEntityEvent(horse,(byte)7);
                } else horse.level().broadcastEntityEvent(horse,(byte)6);
            }
            consume(event);
        } else if(own && stack.is(NorthernBiomes.GRASS.get().asItem()) && horse.getHealth()<horse.getMaxHealth()){
            if(server){if(!player.getAbilities().instabuild)stack.shrink(1);horse.heal(4);}
            consume(event);
        } else if(own && player.isShiftKeyDown() && stack.isEmpty() && !horse.isVehicle()){
            if(server){
                boolean stay=!horse.getPersistentData().getBoolean(STAY);
                horse.getPersistentData().putBoolean(STAY,stay);
                horse.getNavigation().stop();
                player.displayClientMessage(Component.translatable(stay?"message.northern_biomes.reindeer_stay":"message.northern_biomes.reindeer_follow"),true);
            }
            consume(event);
        } else if(own && !player.isShiftKeyDown() && stack.isEmpty() && server){
            horse.getPersistentData().putBoolean(STAY,false); // an owner mounting it releases stay
        }
    }
    private static void consume(PlayerInteractEvent.EntityInteract e){e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide));e.setCanceled(true);}
    private static final class CompanionGoal extends Goal{
        private final AbstractHorse horse;private int delay;
        CompanionGoal(AbstractHorse horse){this.horse=horse;setFlags(EnumSet.of(Flag.MOVE,Flag.JUMP));}
        private Player owner(){return horse.getOwnerUUID()==null?null:horse.level().getPlayerByUUID(horse.getOwnerUUID());}
        private boolean stay(){return horse.getPersistentData().getBoolean(STAY);}
        private boolean free(){return horse.isTamed()&&!horse.isVehicle()&&!horse.isInWater()&&horse.getTarget()==null;}
        @Override public boolean canUse(){Player p=owner();return free()&&(stay()||p!=null&&horse.distanceToSqr(p)>36&&horse.distanceToSqr(p)<1600);}
        @Override public boolean canContinueToUse(){Player p=owner();return free()&&(stay()||p!=null&&horse.distanceToSqr(p)>6.25&&horse.distanceToSqr(p)<1600);}
        @Override public void start(){delay=0;horse.getNavigation().stop();}
        @Override public void tick(){
            if(stay()){horse.getNavigation().stop();return;}
            Player p=owner();
            if(p!=null&&--delay<=0){delay=8;horse.getNavigation().moveTo(p,1.15D);}
        }
        @Override public void stop(){horse.getNavigation().stop();}
    }
}
