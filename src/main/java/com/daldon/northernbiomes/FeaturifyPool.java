package com.daldon.northernbiomes;

import com.mojang.datafixers.util.Pair;
import com.mojang.logging.LogUtils;
import java.util.*;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import static com.daldon.northernbiomes.NorthernBiomes.*;

/** Only used when Featurify has no unchanged climate points for automatic replacement.
 * No global registry references or config edits. Re-read the active filter on reload.
 */
public final class FeaturifyPool {
    private FeaturifyPool() {}
    private static final String COMMON="com.faboslav.featurify.common.";
    private static final List<ResourceKey<Biome>> NORDIC=List.of(
            NORDIC_TAIGA, GRAND_NORDIC_TAIGA, FROSTED_NORDIC_TAIGA, GRAND_FROSTED_NORDIC_TAIGA,
            NORDIC_MEADOW, FROSTED_NORDIC_MEADOW, NORDIC_TUNDRA, FROZEN_NORDIC_TUNDRA,
            DEEP_FROZEN_TAIGA, NORDIC_MOUNTAINS, NORDIC_LAKE, GLACIAL_LAKES, NORDIC_FROZEN_PLAINS);

    // Climate centers only for enabled Nordic biomes with no vanilla entries.
    // The user's explicit mappings, when present, take precedence.
    private static Climate.ParameterPoint center(ResourceKey<Biome> key) {
        if(key==NORDIC_FROZEN_PLAINS) return Climate.parameters(-.75f,-.65f,.4f,.65f,0,0,0);
        if(key==NORDIC_MOUNTAINS) return Climate.parameters(-.7f,.2f,.65f,-.85f,0,.8f,0);
        if(key==GLACIAL_LAKES || key==NORDIC_LAKE)
            return Climate.parameters(key==GLACIAL_LAKES?-.85f:.25f,.6f,.3f,.9f,0,0,0);
        boolean cold=key==FROSTED_NORDIC_TAIGA || key==GRAND_FROSTED_NORDIC_TAIGA
                || key==FROSTED_NORDIC_MEADOW || key==FROZEN_NORDIC_TUNDRA;
        boolean meadow=key==NORDIC_MEADOW || key==FROSTED_NORDIC_MEADOW;
        boolean grand=key==GRAND_NORDIC_TAIGA || key==GRAND_FROSTED_NORDIC_TAIGA;
        boolean tundra=key==NORDIC_TUNDRA || key==FROZEN_NORDIC_TUNDRA;
        return Climate.parameters(key==DEEP_FROZEN_TAIGA?-1f:cold?-.65f:.2f,
                grand?.85f:meadow?-.2f:tundra?-.8f:.3f,.4f,meadow?.4f:0,0,0,0);
    }

    public static List<Pair<Climate.ParameterPoint,Holder<Biome>>> forOverworld(
            List<Pair<Climate.ParameterPoint,Holder<Biome>>> entries) {
        Set<ResourceKey<Biome>> sources=new LinkedHashSet<>();
        for(var e:entries) e.getSecond().unwrapKey().ifPresent(sources::add);
        if(!sources.contains(Biomes.PLAINS) || !sources.contains(Biomes.OCEAN)) return List.of();
        try {
            var filter=Class.forName(COMMON+"worldgen.biome.compat.FeaturifyBiomeFilter")
                    .getMethod("getReplacementBiomeKey",ResourceKey.class);
            Object registry=Class.forName(COMMON+"registry.RegistryManagerProvider")
                    .getMethod("getBiomeRegistry").invoke(null);
            if(!(registry instanceof HolderLookup<?>)) return List.of();
            @SuppressWarnings("unchecked") HolderLookup<Biome> lookup=(HolderLookup<Biome>)registry;
            Map<ResourceKey<Biome>,Holder<Biome>> enabled=new LinkedHashMap<>();
            for(var key:NORDIC) {
                if(key.equals(filter.invoke(null,key))) lookup.get(key).ifPresent(h->enabled.put(key,h));
            }
            if(enabled.isEmpty()) return List.of();
            Set<ResourceKey<Biome>> requested=new LinkedHashSet<>();
            for(var key:sources) {
                Object replacement=filter.invoke(null,key);
                if(replacement!=null && !key.equals(replacement) && enabled.containsKey(replacement))
                    requested.add(enabled.get(replacement).unwrapKey().orElseThrow());
            }
            List<Pair<Climate.ParameterPoint,Holder<Biome>>> result=new ArrayList<>();
            for(var key:requested.isEmpty()?enabled.keySet():requested)
                result.add(Pair.of(center(key),enabled.get(key)));
            LogUtils.getLogger().warn("Northern Biomes: Featurify Overworld automatic pool was empty. Using {} enabled Nordic targets",result.size());
            return result;
        } catch(ReflectiveOperationException | LinkageError ex) {
            LogUtils.getLogger().warn("Northern Biomes could not read Featurify biome settings",ex);
            return List.of();
        }
    }
}
