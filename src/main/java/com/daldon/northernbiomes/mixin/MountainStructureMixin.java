package com.daldon.northernbiomes.mixin;

import com.daldon.northernbiomes.LargeLandformFeature;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Structure.class)
public abstract class MountainStructureMixin {
    // Forge 1.20.1 production SRG and development Mojmap names.
    @Inject(method={"m_226596_", "generate"}, at=@At("RETURN"), cancellable=true,
            remap=false, require=1)
    private void northern_biomes$checkSite(RegistryAccess registries, ChunkGenerator generator,
            BiomeSource source, RandomState state, StructureTemplateManager templates, long seed,
            ChunkPos chunk, int references, LevelHeightAccessor heights, Predicate<Holder<Biome>> valid,
            CallbackInfoReturnable<StructureStart> result) {
        StructureStart start=result.getReturnValue();
        if(start!=null && start.isValid() && LargeLandformFeature.conflictsWithMassif(start,generator,state,seed))
            result.setReturnValue(StructureStart.INVALID_START);
    }
}
