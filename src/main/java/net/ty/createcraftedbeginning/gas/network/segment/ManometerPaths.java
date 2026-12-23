package net.ty.createcraftedbeginning.gas.network.segment;

import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AirtightPipeConnections;
import net.ty.createcraftedbeginning.gas.network.GasNetworkChunks;
import net.ty.createcraftedbeginning.gas.network.segment.PipePageStorage.Run;
import net.ty.createcraftedbeginning.gas.network.segment.StraightPipeInflow.PipeEnd;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class ManometerPaths {
    private final ServerLevel level;
    private final PipePageIndex index;
    private final Set<PipePageRuntime> prepared;
    private final Map<Run, Path> byRun = new IdentityHashMap<>();
    private final Map<PipePageRuntime, Set<Path>> byPage = new IdentityHashMap<>();

    ManometerPaths(ServerLevel level, PipePageIndex index, Set<PipePageRuntime> prepared) {
        this.level = level;
        this.index = index;
        this.prepared = prepared;
    }

    private static @Nullable Direction bendExit(BlockState state, Direction entry) {
        Direction exit = null;
        for (Direction face : Iterate.directions) {
            if (face == entry || !AirtightPipeConnections.isOpen(state, face)) {
                continue;
            }

            if (exit != null) {
                return null;
            }

            exit = face;
        }

        return exit;
    }

    @Nullable Ends resolve(PipePageRuntime page, Run run) {
        Path known = byRun.get(run);
        if (known != null) {
            return known.ends;
        }

        Path path = new Path();
        path.pages.add(page);
        path.runs.add(run);
        Direction axis = page.storage.direction;
        PipeEnd first = trace(path, page, run, axis);
        if (first != null) {
            PipeEnd second = trace(path, page, run, axis.getOpposite());
            if (second != null) {
                path.ends = new Ends(first, second);
            }
        }

        for (Run member : path.runs) {
            byRun.put(member, path);
        }
        for (PipePageRuntime member : path.pages) {
            byPage.computeIfAbsent(member, ignored -> new HashSet<>()).add(path);
        }

        return path.ends;
    }

    void invalidate(PipePageRuntime page) {
        Set<Path> affected = byPage.remove(page);
        if (affected == null) {
            return;
        }

        for (Path path : affected) {
            for (Run run : path.runs) {
                byRun.remove(run);
            }
            for (PipePageRuntime member : path.pages) {
                if (member == page) {
                    continue;
                }

                Set<Path> others = byPage.get(member);
                others.remove(path);
                if (others.isEmpty()) {
                    byPage.remove(member);
                }
            }
        }
    }

    private @Nullable PipeEnd trace(Path path, PipePageRuntime page, Run run, Direction face) {
        while (true) {
            PipePageStorage storage = page.storage;
            int offset = face == storage.direction ? run.last() : run.first();
            BlockPos cell = storage.origin.relative(storage.direction, offset);
            BlockPos next = cell.relative(face);
            if (!GasNetworkChunks.isLoaded(level, next) || !PipePageConnections.isPipeFaceReady(level, cell, face)) {
                return new PipeEnd(cell, face);
            }

            PipePageRuntime peer = index.findPageAt(next);
            if (peer == null) {
                return new PipeEnd(cell, face);
            }

            path.pages.add(peer);
            Direction entry = face.getOpposite();
            if (peer.storage.valve() || !prepared.contains(peer) || !peer.accessible() || !PipePageConnections.isPipeFaceReady(level, next, entry)) {
                return new PipeEnd(cell, face);
            }

            PipePageStorage neighbor = peer.storage;
            Run adjacent = neighbor.run(neighbor.index(next));
            if (adjacent == null) {
                return new PipeEnd(cell, face);
            }

            if (neighbor.junction()) {
                Direction exit = bendExit(level.getBlockState(next), entry);
                if (exit == null) {
                    return new PipeEnd(cell, face);
                }

                face = exit;
            }

            if (!path.runs.add(adjacent)) {
                return null;
            }

            page = peer;
            run = adjacent;
        }
    }

    record Ends(PipeEnd first, PipeEnd second) {
    }

    private static final class Path {
        private final Set<Run> runs = new HashSet<>();
        private final Set<PipePageRuntime> pages = new HashSet<>();
        private @Nullable Ends ends;
    }
}
