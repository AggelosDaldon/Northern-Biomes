package com.daldon.northernbiomes;

import com.mojang.serialization.Codec;
import java.util.*;
import net.minecraft.core.Holder;

import net.minecraft.world.entity.*;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.world.*;

import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;
import static com.daldon.northernbiomes.NorthernBiomes.*;

public record Wildlife() implements BiomeModifier {
    private static final Codec<Wildlife> CODEC=Codec.unit(new Wildlife());
    private static final Set<String> FOREST=Set.of("raccoon","boar","wild_boar","red_deer","deer","roe_deer","moose","elk","grizzly_bear","black_bear","brown_bear","bear","bald_eagle","golden_eagle","eagle","bison","squirrel","red_squirrel","owl","great_horned_owl","lynx","badger","hedgehog","turkey","woodpecker","songbird","red_fox","reindeer","caribou","snow_leopard","bighorn_sheep","ibex","mountain_goat","marmot","cougar","mountain_lion","wolverine","yak","arctic_fox","ptarmigan");
    private static final Set<String> HIGH=Set.of("snow_leopard","bighorn_sheep","ibex","mountain_goat","marmot","cougar","mountain_lion","wolverine","yak","ptarmigan");
    private static final Set<String> LARGE=Set.of("grizzly_bear","black_bear","brown_bear","bear","bald_eagle","golden_eagle","eagle","snow_leopard","lynx","cougar","mountain_lion","wolverine");
    private static final Set<String> FARMS=Set.of("cow","sheep","pig","chicken","goat","rabbit","wooly_cow","woolly_cow","wooly_sheep","woolly_sheep","flecked_sheep","horned_sheep","highland_cattle","water_buffalo","albino_cow","wooly_pig","woolly_pig");
    static void init(IEventBus bus){
        var modifiers=DeferredRegister.create(ForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS,ID);
        modifiers.register("wildlife",()->CODEC);
        modifiers.register(bus);
        MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST,Wildlife::snow);
        MinecraftForge.EVENT_BUS.addListener(Wildlife::preventMountainSpawns);
    }
    private static String animal(EntityType<?> type){
        var id=ForgeRegistries.ENTITY_TYPES.getKey(type);
        if(id==null||id.getNamespace().equals("minecraft")||type.getCategory()!=MobCategory.CREATURE)return "";
        String path=id.getPath().replaceFirst("^(overhauled_|livestock_|wildlife_)","");
        if(FOREST.contains(path))return path;
        return FARMS.contains(path)&&(id.getNamespace().contains("livestock")||id.getNamespace().equals("meadow"))?path:"";
    }
    // SpawnPlacementRegisterEvent cannot see late registrations by other mods.
    // Only supplement snow checks, respecting explicit decisions from spawn control mods.
    private static final Set<EntityType<?>> snowAnimals=java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static void snow(MobSpawnEvent.SpawnPlacementCheck e){
        if(!snowAnimals.contains(e.getEntityType())||e.getResult()!=net.minecraftforge.eventbus.api.Event.Result.DEFAULT)return;
        var reason=e.getSpawnType();
        if(reason!=MobSpawnType.NATURAL&&reason!=MobSpawnType.CHUNK_GENERATION)return;
        var level=e.getLevel();
        var pos=e.getPos();
        var ground=level.getBlockState(pos.below());
        if(!(ground.is(Blocks.SNOW_BLOCK)||ground.is(Blocks.SNOW)&&level.getBlockState(pos.below(2)).is(Blocks.SNOW_BLOCK)))return;
        if(!level.getBiome(pos).unwrapKey().map(k->k.location().getNamespace().equals(ID)).orElse(false))return;
        if(level.getFluidState(pos).isEmpty()&&level.getRawBrightness(pos,0)>8&&level.isEmptyBlock(pos.above()))
            e.setResult(net.minecraftforge.eventbus.api.Event.Result.ALLOW);
    }
    private static boolean donkey(EntityType<?> type){
        if(type==EntityType.DONKEY)return true;
        if(type.getCategory()!=MobCategory.CREATURE)return false;
        var id=ForgeRegistries.ENTITY_TYPES.getKey(type);
        return id!=null&&(id.getPath().equals("donkey")||id.getPath().endsWith("_donkey"));
    }
    private static void preventMountainSpawns(MobSpawnEvent.FinalizeSpawn e){
        var type=e.getEntity().getType();
        var reason=e.getSpawnType();
        if((reason==MobSpawnType.NATURAL||reason==MobSpawnType.CHUNK_GENERATION)&&donkey(type)){
            if(e.getLevel().getBiome(e.getEntity().blockPosition()).is(NORDIC_MOUNTAINS))
                e.setSpawnCancelled(true);
            return;
        }
        if(type.getCategory()!=MobCategory.MONSTER||e.getSpawnType()==MobSpawnType.COMMAND||e.getSpawnType()==MobSpawnType.SPAWN_EGG)return;
        var id=ForgeRegistries.ENTITY_TYPES.getKey(type);
        if(id!=null&&id.getNamespace().equals("minecraft")&&e.getLevel().getBiome(e.getEntity().blockPosition()).is(NORDIC_MOUNTAINS))
            e.setSpawnCancelled(true);
    }
    @Override public Codec<? extends BiomeModifier> codec(){return CODEC;}
    @Override public void modify(Holder<Biome> biome,Phase phase,ModifiableBiomeInfo.BiomeInfo.Builder builder){
        if(!biome.unwrapKey().map(k->k.location().getNamespace().equals(ID)).orElse(false))return;
        var spawns=builder.getMobSpawnSettings();
        if(phase==Phase.REMOVE&&biome.is(NORDIC_MOUNTAINS)){
            spawns.getSpawner(MobCategory.CREATURE).removeIf(s->donkey(s.type));
            spawns.getSpawner(MobCategory.MONSTER).removeIf(s->"minecraft".equals(ForgeRegistries.ENTITY_TYPES.getKey(s.type).getNamespace()));
        }
        if(phase!=Phase.ADD)return;
        var creatures=spawns.getSpawner(MobCategory.CREATURE);
        for(var type:ForgeRegistries.ENTITY_TYPES){
            String name=animal(type);
            if(name.isEmpty()||HIGH.contains(name)&&!biome.is(NORDIC_MOUNTAINS))continue;
            snowAnimals.add(type);
            if(creatures.stream().anyMatch(s->s.type==type))continue;
            boolean rare=LARGE.contains(name);
            spawns.addSpawn(MobCategory.CREATURE,new MobSpawnSettings.SpawnerData(type,rare?2:5,1,rare?1:3));
        }
    }
}
