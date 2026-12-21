package net.ty.createcraftedbeginning.content.end.endwarpgate;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GateSurfaceCache {
    final Level level;

    private final Map<BlockPos, EndWarpGateBlockEntity> tiles = new HashMap<>();
    private final Map<BlockPos, Surface> surfaces = new HashMap<>();
    private final Set<BlockPos> dirty = new HashSet<>();

    GateSurfaceCache(Level level) {
        this.level = level;
    }

    void track(EndWarpGateBlockEntity gate) {
        BlockPos pos = gate.getBlockPos();
        EndWarpGateBlockEntity previous = tiles.put(pos, gate);
        if (previous == gate) {
            return;
        }

        if (previous == null) {
            dirty.add(pos);
            return;
        }

        invalidate(pos, previous.getBlockState().getValue(EndWarpGateBlock.AXIS));
    }

    void untrack(EndWarpGateBlockEntity gate) {
        BlockPos pos = gate.getBlockPos();
        if (!tiles.remove(pos, gate)) {
            return;
        }

        if (tiles.isEmpty()) {
            surfaces.clear();
            dirty.clear();
            return;
        }

        surfaces.remove(pos);
        invalidate(pos, gate.getBlockState().getValue(EndWarpGateBlock.AXIS));
    }

    boolean contains(EndWarpGateBlockEntity gate) {
        return tiles.get(gate.getBlockPos()) == gate;
    }

    void invalidate(BlockPos pos, Axis axis) {
        dirty.add(pos.immutable());
        dirty.add(pos.relative(axis, -1));
        dirty.add(pos.relative(axis, 1));
        dirty.add(pos.below());
        dirty.add(pos.above());
    }

    Collection<Surface> surfaces() {
        if (dirty.isEmpty()) {
            return surfaces.values();
        }

        Set<BlockPos> visited = new HashSet<>();
        for (BlockPos pos : dirty) {
            EndWarpGateBlockEntity gate = tiles.get(pos);
            if (gate == null || !visited.add(pos)) {
                continue;
            }

            Surface surface = collect(gate, visited);
            surfaces.put(pos, surface);
        }
        dirty.clear();
        return surfaces.values();
    }

    private Surface collect(EndWarpGateBlockEntity first, Set<BlockPos> visited) {
        Axis axis = first.getBlockState().getValue(EndWarpGateBlock.AXIS);
        BlockPos min = first.getBlockPos();
        BlockPos max = min;
        long openingUntil = 0;
        List<EndWarpGateBlockEntity> connected = new ArrayList<>();
        connected.add(first);
        for (int i = 0; i < connected.size(); i++) {
            EndWarpGateBlockEntity gate = connected.get(i);
            BlockPos pos = gate.getBlockPos();
            surfaces.remove(pos);
            min = BlockPos.min(min, pos);
            max = BlockPos.max(max, pos);
            EndWarpGateOpening opening = gate.getOpening();
            if (opening != null) {
                openingUntil = Math.max(openingUntil, opening.startTick() + EndWarpGateOpening.DURATION_TICKS);
            }
            visit(pos.relative(axis, -1), axis, visited, connected);
            visit(pos.relative(axis, 1), axis, visited, connected);
            visit(pos.below(), axis, visited, connected);
            visit(pos.above(), axis, visited, connected);
        }

        int width = max.get(axis) - min.get(axis) + 1;
        int height = max.getY() - min.getY() + 1;
        AABB bounds = EndWarpGateBlock.plane(axis).bounds().move(min).expandTowards(max.getX() - min.getX(), height - 1, max.getZ() - min.getZ());
        return new Surface(axis, min, width, height, bounds, List.copyOf(connected), openingUntil);
    }

    private void visit(BlockPos pos, Axis axis, Set<BlockPos> visited, List<EndWarpGateBlockEntity> connected) {
        EndWarpGateBlockEntity neighbor = tiles.get(pos);
        if (neighbor == null || neighbor.getBlockState().getValue(EndWarpGateBlock.AXIS) != axis || !visited.add(pos)) {
            return;
        }

        connected.add(neighbor);
    }

    record Surface(Axis axis, BlockPos origin, int width, int height, AABB bounds, List<EndWarpGateBlockEntity> tiles, long openingUntil) {
        boolean canMerge(long gameTime) {
            return gameTime >= openingUntil && tiles.size() == width * height;
        }
    }
}
