package com.daldon.northernbiomes;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Seeds scattered herds on the actual forest floor rather than the often different sky biome. */
public final class NordicReindeerHerdFeature extends Feature<NoneFeatureConfiguration> {
    public NordicReindeerHerdFeature() { super(NoneFeatureConfiguration.CODEC); }
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        var level = ctx.level();
        var random = ctx.random();
        if (!level.getLevel().getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING) || random.nextInt(14) != 0) return false;
        int x0 = (ctx.origin().getX() >> 4) << 4, z0 = (ctx.origin().getZ() >> 4) << 4;
        int cx = 4 + random.nextInt(8), cz = 4 + random.nextInt(8);
        BlockPos center = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x0 + cx, 0, z0 + cz));
        if (!(level.getBiome(center).is(NorthernBiomes.NORDIC_TAIGA)||level.getBiome(center).is(NorthernBiomes.GRAND_NORDIC_TAIGA))) return false;
        int target = 3 + random.nextInt(4), spawned = 0;
        SpawnGroupData group = null;
        var occupied = new java.util.ArrayList<BlockPos>();
        for (int attempt = 0; attempt < 30 && spawned < target; attempt++) {
            int x = Math.max(2, Math.min(13, cx + random.nextInt(9) - 4));
            int z = Math.max(2, Math.min(13, cz + random.nextInt(9) - 4));
            BlockPos p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x0+x,0,z0+z));
            if (Math.abs(p.getY()-center.getY()) > 4 || !(level.getBiome(p).is(NorthernBiomes.NORDIC_TAIGA)||level.getBiome(p).is(NorthernBiomes.GRAND_NORDIC_TAIGA)) || !level.ensureCanWrite(p)) continue;
            if (occupied.stream().anyMatch(q -> q.distSqr(p) < 4.0)) continue;
            var floor = level.getBlockState(p.below());
            if (!floor.is(BlockTags.DIRT) && !floor.is(Blocks.SNOW_BLOCK)) continue;
            if (!level.getFluidState(p).isEmpty()) continue;
            var animal = AlpineSpawns.preferredType().create(level.getLevel());
            if (!(animal instanceof net.minecraft.world.entity.Mob deer)) continue;
            deer.moveTo(p.getX()+.5, p.getY(), p.getZ()+.5, random.nextFloat()*360F, 0F);
            if (!level.noCollision(deer) || !deer.checkSpawnObstruction(level)) continue;
            group = deer.finalizeSpawn(level,level.getCurrentDifficultyAt(p),MobSpawnType.CHUNK_GENERATION,group,null);
            if (level.addFreshEntity(deer)) {
                occupied.add(p.immutable());
                spawned++;
            }
        }
        return spawned > 0;
    }
}
