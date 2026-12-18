package com.daldon.northernbiomes;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import java.util.*;

/** Tapered, asymmetric conifers; branch logs support every leaf within vanilla decay distance. */
public final class NordicTreeFeature extends Feature<NoneFeatureConfiguration> {
    private final boolean giant;
    public NordicTreeFeature(boolean giant) { super(NoneFeatureConfiguration.CODEC); this.giant = giant; }
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos origin = context.origin();
        int height = giant ? 20 + random.nextInt(16) : 11 + random.nextInt(6);
        int width = giant ? (random.nextInt(4) == 0 ? 3 : 2) : 1;
        if (origin.getY() + height + 3 >= level.getMaxBuildHeight() || origin.getY() <= level.getMinBuildHeight() + 2) return false;
        int center = width / 2;
        Map<BlockPos, Direction.Axis> logs = new LinkedHashMap<>();
        Set<BlockPos> foliage = new HashSet<>();
        // Root platform: accept only shallow, dirt-covered terrain.
        for (int x = 0; x < width; x++) for (int z = 0; z < width; z++) {
            BlockPos base = origin.offset(x, 0, z);
            if (!soil(level, base.below()) || !replaceable(level, base)) return false;
        }
        for (int y = 0; y < height; y++) {
            int w = y < height * .63 ? width : y < height * .83 ? Math.min(width, 2) : 1;
            int off = w == 1 ? center : 0;
            for (int x = 0; x < w; x++) for (int z = 0; z < w; z++)
                logs.put(origin.offset(off + x, y, off + z), Direction.Axis.Y);
        }
        // Roots rise a little above grass, never overwrite player blocks or stone.
        if (giant) for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos p = origin.offset(center, 0, center).relative(dir, width == 3 ? 2 : 1);
            for (int j = 0; j < 1 + random.nextInt(2); j++, p = p.relative(dir)) {
                if (replaceable(level, p) && soil(level, p.below())) logs.putIfAbsent(p, dir.getAxis());
            }
        }
        // Irregular branch whorls. Wider lower branches, progressively shorter crown.
        int start = giant ? 5 + random.nextInt(4) : 3;
        for (int y = start; y < height - 2; y += 2 + random.nextInt(2)) {
            double fraction = (double)(height - y) / (height - start);
            int maxLength = (int)Math.round((giant ? 5.2 : 3.2) * fraction + 1);
            int skip = random.nextInt(4);
            int directionIndex = 0;
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                if (directionIndex++ == skip && random.nextBoolean()) continue;
                int length = Math.max(1, maxLength - random.nextInt(3));
                BlockPos branch = origin.offset(center, y, center);
                for (int n = 1; n <= length; n++) {
                    BlockPos next = branch.relative(dir, n).above(n > length - 2 && length > 3 ? 1 : 0);
                    // Connect upward tips with an extra vertical block.
                    if (n == length - 1 && length > 3) logs.putIfAbsent(next.below(), dir.getAxis());
                    logs.putIfAbsent(next, dir.getAxis());
                    int radius = n == length ? 1 : 2;
                    for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++)
                        for (int dy = -1; dy <= 1; dy++) {
                            if (Math.abs(dx) + Math.abs(dz) + Math.abs(dy) > radius + 1) continue;
                            if (Math.abs(dx) + Math.abs(dz) == radius + 1 && random.nextInt(4) == 0) continue;
                            foliage.add(next.offset(dx, dy, dz));
                        }
                }
            }
        }
        for (int y = height - 4; y <= height + 1; y++) {
            int radius = y >= height ? 0 : (y >= height - 2 ? 1 : 2);
            for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++)
                if (Math.abs(x) + Math.abs(z) <= radius + 1) foliage.add(origin.offset(center + x, y, center + z));
        }
        // Validate the full trunk and branches before changing anything. Worldgen may only write within its region.
        for (BlockPos p : logs.keySet()) if (!level.ensureCanWrite(p) || !replaceable(level, p)) return false;
        foliage.removeAll(logs.keySet());
        foliage.removeIf(p -> !level.ensureCanWrite(p) || !replaceable(level, p));
        // Work out exact distance from support, so custom leaves decay normally after chopping.
        Map<BlockPos, Integer> distances = new HashMap<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        for (BlockPos p : logs.keySet()) { distances.put(p, 0); queue.add(p); }
        while (!queue.isEmpty()) {
            BlockPos p = queue.removeFirst(); int d = distances.get(p);
            if (d >= 6) continue;
            for (Direction dir : Direction.values()) {
                BlockPos neighbor = p.relative(dir);
                if (foliage.contains(neighbor) && !distances.containsKey(neighbor)) {
                    distances.put(neighbor, d + 1); queue.addLast(neighbor);
                }
            }
        }
        for (var entry : logs.entrySet()) level.setBlock(entry.getKey(), NorthernBiomes.LOG.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, entry.getValue()), 2);
        for (BlockPos p : foliage) {
            Integer d = distances.get(p);
            if (d != null) level.setBlock(p, NorthernBiomes.LEAVES.get().defaultBlockState().setValue(LeavesBlock.DISTANCE, d), 2);
        }
        return true;
    }
    private static boolean soil(WorldGenLevel level, BlockPos p) { return level.getBlockState(p).is(BlockTags.DIRT); }
    private static boolean replaceable(WorldGenLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.getFluidState().isEmpty() && (s.isAir() || s.is(BlockTags.LEAVES) || s.is(NorthernBiomes.SAPLING.get()) || s.canBeReplaced());
    }
}
