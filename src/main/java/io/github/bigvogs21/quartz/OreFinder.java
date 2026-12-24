package io.github.bigvogs21.quartz;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Finds the nearest usable quartz ore in the loaded chunks.
 *
 * <p>Baritone's own mining looks at a fixed number of ores, chunk by chunk, and only then drops the unusable ones.
 * One Nether chunk can hold more than that number, so it can miss exposed ore nearby.
 */
final class OreFinder {
    private static final int MAX_CHUNK_RADIUS = 32;
    /** Stop looking further out once this many usable ores are known to be the nearest. */
    private static final int ENOUGH = 16;
    private static final int MAX_RESULTS = 64;
    /** Servers may reveal hidden ore later on, so don't trust an old scan for long. */
    private static final long SCAN_LIFETIME_TICKS = 20 * 60;

    private record Scan(long gameTime, List<BlockPos> ores) {}

    private final Map<LevelChunk, Scan> scans = new WeakHashMap<>();
    private final boolean exposedOnly;

    OreFinder(boolean exposedOnly) {
        this.exposedOnly = exposedOnly;
    }

    /** Returns usable ore, nearest first, leaving out the given positions. */
    List<BlockPos> findNearest(ClientLevel level, BlockPos from, Set<BlockPos> excluded) {
        ChunkPos center = new ChunkPos(from);
        List<BlockPos> found = new ArrayList<>();
        for (int radius = 0; radius <= MAX_CHUNK_RADIUS; radius++) {
            boolean anyLoaded = false;
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) {
                        continue;
                    }
                    LevelChunk chunk = level.getChunkSource()
                            .getChunk(center.x + dx, center.z + dz, ChunkStatus.FULL, false);
                    if (chunk == null) {
                        continue;
                    }
                    anyLoaded = true;
                    for (BlockPos pos : oresIn(level, chunk, radius <= 1)) {
                        if (!excluded.contains(pos) && isUsable(level, pos)) {
                            found.add(pos);
                        }
                    }
                }
            }
            // Anything not looked at yet is at least this far away.
            double coveredSqr = (double) (radius * 16) * (radius * 16);
            if (!anyLoaded || found.stream().filter(pos -> pos.distSqr(from) <= coveredSqr).count() >= ENOUGH) {
                break;
            }
        }
        found.sort(Comparator.comparingDouble(pos -> pos.distSqr(from)));
        return found.size() > MAX_RESULTS ? new ArrayList<>(found.subList(0, MAX_RESULTS)) : found;
    }

    boolean isUsable(ClientLevel level, BlockPos pos) {
        return level.getBlockState(pos).is(Blocks.NETHER_QUARTZ_ORE)
                && !wouldReleaseLiquid(level, pos)
                && (!exposedOnly || hasOpenSide(level, pos));
    }

    private List<BlockPos> oresIn(ClientLevel level, LevelChunk chunk, boolean fresh) {
        long now = level.getGameTime();
        Scan scan = scans.get(chunk);
        if (scan == null || fresh || now - scan.gameTime > SCAN_LIFETIME_TICKS) {
            scan = new Scan(now, scan(chunk));
            scans.put(chunk, scan);
        }
        return scan.ores;
    }

    private static List<BlockPos> scan(LevelChunk chunk) {
        List<BlockPos> ores = new ArrayList<>();
        LevelChunkSection[] sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            if (section.hasOnlyAir() || !section.maybeHas(state -> state.is(Blocks.NETHER_QUARTZ_ORE))) {
                continue;
            }
            BlockPos corner = chunk.getPos().getBlockAt(0, chunk.getMinBuildHeight() + i * 16, 0);
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        if (section.getBlockState(x, y, z).is(Blocks.NETHER_QUARTZ_ORE)) {
                            ores.add(corner.offset(x, y, z));
                        }
                    }
                }
            }
        }
        return ores;
    }

    private static boolean hasOpenSide(ClientLevel level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            // An unloaded chunk reads as air.
            if (level.hasChunkAt(next) && level.getBlockState(next).isAir()) {
                return true;
            }
        }
        return false;
    }

    /** Matches the rule by which Baritone refuses to break a block, so that we don't pick ore it won't mine. */
    private static boolean wouldReleaseLiquid(ClientLevel level, BlockPos pos) {
        if (!level.getFluidState(pos.above()).isEmpty()) {
            return true;
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos next = pos.relative(side);
            BlockState state = level.getBlockState(next);
            if (state.getFluidState().isEmpty()) {
                continue;
            }
            // Liquid that is already falling keeps falling. Anything else would flow into the hole.
            boolean falling = state.getBlock() instanceof LiquidBlock
                    && state.getValue(LiquidBlock.LEVEL) != 0
                    && level.getBlockState(next.below()).getBlock() instanceof LiquidBlock;
            if (!falling) {
                return true;
            }
        }
        return false;
    }
}
