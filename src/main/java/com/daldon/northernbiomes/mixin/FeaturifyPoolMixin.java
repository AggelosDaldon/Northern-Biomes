package com.daldon.northernbiomes.mixin;

import com.daldon.northernbiomes.FeaturifyPool;
import com.mojang.datafixers.util.Pair;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="com.faboslav.featurify.common.worldgen.biome.BiomeParameterReplacer", remap=false)
public abstract class FeaturifyPoolMixin {
    @Inject(method="getEnabledEntries(Ljava/util/List;)Ljava/util/List;", at=@At("RETURN"),
            cancellable=true, require=0, remap=false)
    private static void northern_biomes$emptyPool(List<Pair<Climate.ParameterPoint,Holder<Biome>>> original,
            CallbackInfoReturnable<List<Pair<Climate.ParameterPoint,Holder<Biome>>>> cir) {
        if (!cir.getReturnValue().isEmpty()) return;
        var fallback=FeaturifyPool.forOverworld(original);
        if (!fallback.isEmpty()) cir.setReturnValue(fallback);
    }
}
