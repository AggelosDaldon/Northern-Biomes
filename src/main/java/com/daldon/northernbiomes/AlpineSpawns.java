package com.daldon.northernbiomes;

import com.mojang.serialization.Codec;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.Biome;
import net.minecraftforge.common.world.BiomeModifier;
import net.minecraftforge.common.world.ModifiableBiomeInfo;
import net.minecraftforge.registries.ForgeRegistries;

/** The Alpine mod owns its entity and spawning configuration; keep the standalone deer as fallback. */
public enum AlpineSpawns implements BiomeModifier {
    INSTANCE;
    public static final ResourceLocation ALPINE_REINDEER = new ResourceLocation("alpinewhispers", "reindeer");
    public static EntityType<?> preferredType(){
        var type=ForgeRegistries.ENTITY_TYPES.containsKey(ALPINE_REINDEER)?ForgeRegistries.ENTITY_TYPES.getValue(ALPINE_REINDEER):null;
        return type!=null && type!=EntityType.PIG ? type : NorthernBiomes.REINDEER.get();
    }
    @Override public void modify(Holder<Biome> biome, Phase phase, ModifiableBiomeInfo.BiomeInfo.Builder builder){
        if(phase==Phase.REMOVE && preferredType()!=NorthernBiomes.REINDEER.get()
            && (biome.is(NorthernBiomes.NORDIC_TAIGA)||biome.is(NorthernBiomes.GRAND_NORDIC_TAIGA))){
            var entries=builder.getMobSpawnSettings().getSpawner(MobCategory.CREATURE);
            if(phase==Phase.REMOVE){
                entries.removeIf(entry->entry.type==NorthernBiomes.REINDEER.get());
                if(entries.stream().noneMatch(entry->entry.type==preferredType()))
                    builder.getMobSpawnSettings().addSpawn(MobCategory.CREATURE,new net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData(preferredType(),28,3,5));
            }
        }
    }
    @Override public Codec<? extends BiomeModifier> codec(){return NorthernBiomes.ALPINE_SPAWNS.get();}
}
