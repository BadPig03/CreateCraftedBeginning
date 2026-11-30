package net.ty.createcraftedbeginning.gas.network.segment;

import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PipePageIndex {
    private final Map<BlockPos, PipePageRuntime> ownersByPosition = new HashMap<>();
    private final Map<BlockPos, Set<PipePageRuntime>> basePositionWatches = new HashMap<>();
    private final Map<Long, Set<PipePageRuntime>> baseChunkWatches = new HashMap<>();
    private final Map<PipePageRuntime, Set<BlockPos>> portDependenciesByPage = new IdentityHashMap<>();
    private final Map<BlockPos, Set<PipePageRuntime>> portPositionWatches = new HashMap<>();
    private final Map<Long, Set<PipePageRuntime>> portChunkWatches = new HashMap<>();

    private static Set<PipePageRuntime> mergeWatchingPages(@Nullable Set<PipePageRuntime> base, @Nullable Set<PipePageRuntime> ports) {
        if (base == null) {
            if (ports == null) {
                return Set.of();
            }

            return Collections.unmodifiableSet(ports);
        }

        if (ports == null) {
            return Collections.unmodifiableSet(base);
        }

        Set<PipePageRuntime> result = new LinkedHashSet<>(base);
        result.addAll(ports);
        return Collections.unmodifiableSet(result);
    }

    private static Set<BlockPos> collectBaseWatches(PipePageStorage storage) {
        Set<BlockPos> watched = new HashSet<>();
        if (storage.junction()) {
            for (Direction face : Iterate.directions) {
                watched.add(storage.origin.relative(face));
                watched.add(storage.origin.relative(face, 2));
            }
        }

        for (int i = -1; i <= storage.length; i++) {
            BlockPos pos = storage.origin.relative(storage.direction, i);
            watched.add(pos);
            if (i != -1 && i != storage.length) {
                continue;
            }

            for (Direction face : Iterate.directions) {
                watched.add(pos.relative(face));
            }
        }

        return watched;
    }

    private static Set<Long> collectWatchedChunks(Set<BlockPos> positions) {
        if (positions.isEmpty()) {
            return Set.of();
        }

        Set<Long> chunks = new HashSet<>();
        for (BlockPos pos : positions) {
            chunks.add(ChunkPos.asLong(pos));
        }

        return chunks;
    }

    private static void updateWatches(Map<BlockPos, Set<PipePageRuntime>> positions, Map<Long, Set<PipePageRuntime>> chunks, PipePageRuntime page, Set<BlockPos> previous, Set<BlockPos> next) {
        updateWatchMemberships(positions, page, previous, next);
        updateWatchMemberships(chunks, page, collectWatchedChunks(previous), collectWatchedChunks(next));
    }

    private static <K> void updateWatchMemberships(Map<K, Set<PipePageRuntime>> index, PipePageRuntime page, Set<K> previous, Set<K> next) {
        for (K key : previous) {
            if (next.contains(key)) {
                continue;
            }

            Set<PipePageRuntime> pages = index.get(key);
            if (pages == null || !pages.remove(page)) {
                throw new IllegalStateException("Missing watch %s for the pipe page at %s.".formatted(key, page.storage.origin));
            }

            if (!pages.isEmpty()) {
                continue;
            }

            index.remove(key);
        }

        for (K key : next) {
            if (previous.contains(key)) {
                continue;
            }

            index.computeIfAbsent(key, ignored -> new LinkedHashSet<>()).add(page);
        }
    }

    @Nullable PipePageRuntime findPageAt(BlockPos pos) {
        return ownersByPosition.get(pos);
    }

    Set<PipePageRuntime> getWatchingPages(BlockPos pos) {
        return mergeWatchingPages(basePositionWatches.get(pos), portPositionWatches.get(pos));
    }

    Set<PipePageRuntime> getWatchingPages(long chunk) {
        return mergeWatchingPages(baseChunkWatches.get(chunk), portChunkWatches.get(chunk));
    }

    void registerPage(PipePageRuntime page) {
        PipePageStorage storage = page.storage;
        for (int i = 0; i < storage.length; i++) {
            BlockPos pos = storage.origin.relative(storage.direction, i);
            PipePageRuntime existing = ownersByPosition.get(pos);
            if (existing != null) {
                throw new IllegalStateException("Pipe page at %s overlaps the registered page at %s at cell %s.".formatted(storage.origin, existing.storage.origin, pos));
            }
        }

        Set<BlockPos> watched = collectBaseWatches(storage);
        for (int i = 0; i < storage.length; i++) {
            ownersByPosition.put(storage.origin.relative(storage.direction, i), page);
        }

        updateWatches(basePositionWatches, baseChunkWatches, page, Set.of(), watched);
    }

    void unregisterPage(PipePageRuntime page) {
        requireRegisteredPage(page);
        Set<BlockPos> previous = portDependenciesByPage.get(page);
        if (previous != null) {
            updateWatches(portPositionWatches, portChunkWatches, page, previous, Set.of());
            portDependenciesByPage.remove(page);
        }

        PipePageStorage storage = page.storage;
        for (int i = 0; i < storage.length; i++) {
            ownersByPosition.remove(storage.origin.relative(storage.direction, i), page);
        }

        updateWatches(basePositionWatches, baseChunkWatches, page, collectBaseWatches(storage), Set.of());
    }

    void refreshPortWatches(ServerLevel level, PipePageRuntime page) {
        requireRegisteredPage(page);
        PipePageStorage storage = page.storage;
        Set<BlockPos> next = new HashSet<>();
        if (storage.junction()) {
            for (Direction face : Iterate.directions) {
                LocalStoragePorts.collectDependencies(level, storage.origin.relative(face), next);
            }
        }
        else {
            LocalStoragePorts.collectDependencies(level, storage.origin.relative(storage.direction.getOpposite()), next);
            LocalStoragePorts.collectDependencies(level, storage.origin.relative(storage.direction, storage.length), next);
        }

        Set<BlockPos> previous = portDependenciesByPage.getOrDefault(page, Set.of());
        if (next.equals(previous)) {
            return;
        }

        updateWatches(portPositionWatches, portChunkWatches, page, previous, next);
        if (next.isEmpty()) {
            portDependenciesByPage.remove(page);
            return;
        }

        portDependenciesByPage.put(page, next);
    }

    private void requireRegisteredPage(PipePageRuntime page) {
        if (ownersByPosition.get(page.storage.origin) != page) {
            throw new IllegalStateException("The pipe page instance at " + page.storage.origin + " is not registered.");
        }
    }
}
