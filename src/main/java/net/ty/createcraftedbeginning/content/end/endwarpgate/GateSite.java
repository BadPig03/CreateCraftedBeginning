package net.ty.createcraftedbeginning.content.end.endwarpgate;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record GateSite(Gate gate, boolean platform) {
    private static final int PLATFORM_DEPTH = 3;
    private static final int END_MIN = 48;
    private static final int END_MAX = 96;
    private static final int OVERWORLD_MIN = 70;
    private static final int OVERWORLD_MAX = 310;
    private static final BoundingBox END_PLATFORM = BoundingBox.fromCorners(ServerLevel.END_SPAWN_POINT.offset(-2, -2, -2), ServerLevel.END_SPAWN_POINT.offset(2, 1, 2));

    static @Nullable GateSite find(ServerLevel level, Gate source) {
        BlockPos center = GateMatch.projected(source);
        if (!inside(level, center.atY(level.getMinBuildHeight()))) {
            return null;
        }

        GateSite ground = ground(level, source, center);
        if (ground != null) {
            return ground;
        }

        int min = Math.max(OVERWORLD_MIN, level.getMinBuildHeight() + 1);
        int max = Math.min(OVERWORLD_MAX, level.getMaxBuildHeight() - 1 - source.height());
        if (level.dimension() == Level.END) {
            min = Math.max(END_MIN, level.getMinBuildHeight() + 1);
            max = Math.min(END_MAX, level.getMaxBuildHeight() - 1 - source.height());
        }

        if (max < min) {
            return null;
        }

        int preferred = Mth.clamp(center.getY(), min, max);
        for (int delta = 0; delta <= max - min; delta++) {
            if (preferred + delta <= max) {
                GateSite above = at(level, source, center.atY(preferred + delta), true);
                if (above.fits(level)) {
                    return above;
                }
            }

            if (delta == 0 || preferred - delta < min) {
                continue;
            }

            GateSite below = at(level, source, center.atY(preferred - delta), true);
            if (below.fits(level)) {
                return below;
            }
        }
        return null;
    }

    private static @Nullable GateSite ground(ServerLevel level, Gate source, BlockPos center) {
        int radius = GateMatch.RADIUS;
        BlockPos anchor = source.anchor();
        double x = (double) anchor.getX() / GateMatch.SCALE;
        double z = (double) anchor.getZ() / GateMatch.SCALE;
        if (level.dimension() == Level.END) {
            radius = 0;
            x = center.getX();
            z = center.getZ();
        }

        GateSite best = null;
        double nearest = Double.POSITIVE_INFINITY;
        int bottom = level.getMinBuildHeight() + 2;
        int highest = level.getMaxBuildHeight() - source.height() - 1;
        Long2ObjectOpenHashMap<LevelChunk> chunks = new Long2ObjectOpenHashMap<>();
        MutableBlockPos cursor = new MutableBlockPos();
        for (BlockPos column : BlockPos.spiralAround(center, radius, Direction.EAST, Direction.SOUTH)) {
            double dx = column.getX() - x;
            double dz = column.getZ() - z;
            double horizontal = dx * dx + dz * dz;
            if (horizontal >= nearest || !GateMatch.withinRange(source, column) || !inside(level, column.atY(level.getMinBuildHeight()))) {
                continue;
            }

            LevelChunk chunk = chunks.computeIfAbsent(ChunkPos.asLong(column), key -> level.getChunkAt(column));
            int top = Math.min(chunk.getHeight(Types.WORLD_SURFACE, column.getX(), column.getZ()) + 2, highest);
            cursor.set(column);
            for (int y = top; y >= bottom; y--) {
                double dy = y - center.getY();
                double distance = horizontal + dy * dy;
                if (distance >= nearest || !chunk.getBlockState(cursor.setY(y - 1)).isAir() || !supported(level, cursor.setY(y - 2))) {
                    continue;
                }

                GateSite candidate = at(level, source, column.atY(y), false);
                if (!candidate.fits(level)) {
                    continue;
                }

                nearest = distance;
                best = candidate;
            }
        }
        return best;
    }

    private static GateSite at(ServerLevel level, Gate source, BlockPos anchor, boolean platform) {
        BlockPos origin = anchor.relative(source.along(), -((source.width() - 1) / 2));
        return new GateSite(new Gate(level.dimension(), origin, source.axis(), source.width(), source.height()), platform);
    }

    private static boolean supported(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getFluidState().isEmpty() && !state.hasBlockEntity() && state.isFaceSturdy(level, pos, Direction.UP);
    }

    private static boolean inside(ServerLevel level, BlockPos pos) {
        return level.isInWorldBounds(pos) && level.getWorldBorder().isWithinBounds(pos);
    }

    private static boolean unobstructed(ServerLevel level, BlockPos first, BlockPos last) {
        return level.isUnobstructed(null, Shapes.create(AABB.encapsulatingFullBlocks(first, last)));
    }

    void forEachStone(Consumer<BlockPos> place) {
        if (!platform) {
            return;
        }

        Direction normal = gate.along().getClockWise();
        for (int u = -1; u <= gate.width(); u++) {
            BlockPos base = gate.at(u, -1);
            for (int depth = 1; depth <= PLATFORM_DEPTH; depth++) {
                place.accept(base.relative(normal, depth));
                place.accept(base.relative(normal, -depth));
            }
        }
    }

    private boolean fits(ServerLevel level) {
        Direction normal = gate.along().getClockWise();
        int depth = 1;
        if (platform) {
            depth = PLATFORM_DEPTH;
        }

        BlockPos left = gate.at(-1, 0);
        BlockPos right = gate.at(gate.width(), 0);
        int height = gate.height();
        BlockPos first = left.below().relative(normal, -depth);
        BlockPos last = right.above(height).relative(normal, depth);
        if (!inside(level, first) || !inside(level, last)) {
            return false;
        }

        if (level.dimension() == Level.END && END_PLATFORM.intersects(BoundingBox.fromCorners(first, last))) {
            return false;
        }

        for (BlockPos pos : BlockPos.betweenClosed(first, last)) {
            if (!level.getBlockState(pos).isAir() || !platform && pos.getY() == first.getY() && !supported(level, pos.below())) {
                return false;
            }
        }

        int extension = platform ? PLATFORM_DEPTH : 0;
        return unobstructed(level, left.below().relative(normal, -extension), right.below().relative(normal, extension)) && unobstructed(level, left.above(height), right.above(height)) && unobstructed(level, left, left.above(height - 1)) && unobstructed(level, right, right.above(height - 1));
    }
}
