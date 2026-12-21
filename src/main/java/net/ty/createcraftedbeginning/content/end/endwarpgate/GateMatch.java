package net.ty.createcraftedbeginning.content.end.endwarpgate;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record GateMatch(@Nullable Gate gate, boolean conflict) {
    static final int SCALE = 8;
    static final int RADIUS = 16;
    private static final int END_RADIUS = SCALE * RADIUS;

    static GateMatch find(ServerLevel level, Gate source) {
        GateStore store = GateStore.get(level);
        BlockPos center = projected(source);
        int radius = RADIUS;
        if (level.dimension() == Level.END) {
            radius = END_RADIUS;
        }

        Set<Gate> nearby = new HashSet<>();
        ChunkPos min = new ChunkPos(center.offset(-radius, 0, -radius));
        ChunkPos max = new ChunkPos(center.offset(radius, 0, radius));
        ChunkPos.rangeClosed(min, max).forEach(pos -> nearby.addAll(store.in(level, pos)));
        Comparator<Gate> ranking = Comparator.<Gate>comparingLong(candidate -> distance(source, candidate)).thenComparing(candidate -> candidate.axis() != source.axis()).thenComparingInt(candidate -> Math.abs(source.origin().getY() - candidate.origin().getY()));
        Gate best = null;
        boolean conflict = false;
        for (Gate candidate : nearby) {
            if (candidate.width() != source.width() || candidate.height() != source.height() || store.partner(candidate) != null || !withinRange(source, candidate.anchor())) {
                continue;
            }

            int order = -1;
            if (best != null) {
                order = ranking.compare(candidate, best);
            }

            if (order > 0 || !GateFrames.intact(level, candidate)) {
                continue;
            }

            GateFrames.refresh(level, candidate);
            if (!GateFrames.clear(level, candidate)) {
                continue;
            }

            conflict = order == 0;
            best = candidate;
        }
        return new GateMatch(best, conflict);
    }

    static BlockPos projected(Gate source) {
        BlockPos pos = source.anchor();
        if (source.dimension() == Level.OVERWORLD) {
            return new BlockPos(pos.getX() * SCALE, pos.getY(), pos.getZ() * SCALE);
        }

        return new BlockPos(Math.floorDiv(pos.getX(), SCALE), pos.getY(), Math.floorDiv(pos.getZ(), SCALE));
    }

    static boolean withinRange(Gate source, BlockPos target) {
        BlockPos pos = source.anchor();
        return Math.abs(error(source, pos.getX(), target.getX())) <= END_RADIUS && Math.abs(error(source, pos.getZ(), target.getZ())) <= END_RADIUS;
    }

    private static long distance(Gate source, Gate target) {
        BlockPos from = source.anchor();
        BlockPos to = target.anchor();
        long x = error(source, from.getX(), to.getX());
        long z = error(source, from.getZ(), to.getZ());
        return x * x + z * z;
    }

    private static long error(Gate source, long from, long to) {
        if (source.dimension() == Level.OVERWORLD) {
            return to - SCALE * from;
        }

        return from - SCALE * to;
    }
}
