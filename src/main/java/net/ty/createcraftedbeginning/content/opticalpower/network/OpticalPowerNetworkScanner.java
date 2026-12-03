package net.ty.createcraftedbeginning.content.opticalpower.network;

import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.content.opticalpower.network.OpticalPowerNetwork.DynamicSourceFailure;
import net.ty.createcraftedbeginning.content.opticalpower.network.OpticalPowerNetwork.SourceEntry;
import net.ty.createcraftedbeginning.content.opticalpower.network.OpticalPowerSource.Source;
import net.ty.createcraftedbeginning.content.opticalpower.network.OpticalPowerSourceRetries.Retry;
import net.ty.createcraftedbeginning.content.opticalpower.opticalfiber.OpticalFiberBlock;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class OpticalPowerNetworkScanner {
    private static final int MAX_VISITED_POSITIONS = 4096;
    private static final Comparator<BlockPos> POSITION_ORDER = Comparator.<BlockPos>comparingInt(BlockPos::getX).thenComparingInt(BlockPos::getY).thenComparingInt(BlockPos::getZ);

    final OpticalPowerSourceRetries retries = new OpticalPowerSourceRetries();

    private static void enqueueFibersConnectedToSource(Level level, Source source, Deque<BlockPos> frontier, Set<BlockPos> visited) {
        for (BlockPos dependency : source.dependencies()) {
            if (!level.isLoaded(dependency)) {
                continue;
            }

            BlockState sourceState = level.getBlockState(dependency);
            for (Direction direction : Iterate.directions) {
                if (!OpticalFiberBlock.canConnectTo(level, dependency, sourceState, direction)) {
                    continue;
                }

                BlockPos fiberPos = dependency.relative(direction);
                if (visited.contains(fiberPos) || !level.isLoaded(fiberPos)) {
                    continue;
                }

                BlockState fiberState = level.getBlockState(fiberPos);
                if (!OpticalFiberBlock.isConnected(fiberState, direction.getOpposite())) {
                    continue;
                }

                frontier.addLast(fiberPos.immutable());
            }
        }
    }

    private static boolean isFiber(BlockState state) {
        return state.getBlock() instanceof OpticalFiberBlock;
    }

    private static boolean isConsumer(BlockState state) {
        return state.getBlock() instanceof OpticalPowerConsumer;
    }

    private static boolean canConsumerConnectOnSide(BlockState state, Direction side) {
        return state.getBlock() instanceof OpticalPowerConsumer consumer && consumer.canConnectOpticalPower(state, side);
    }

    ScanResult scanNetwork(Level level, BlockPos startConsumer) {
        if (!level.isLoaded(startConsumer) || !isConsumer(level.getBlockState(startConsumer))) {
            return new ScanResult(new OpticalPowerNetwork(List.of(), List.of(), Map.of(), Set.of(), false), List.of(), Long.MIN_VALUE, Set.of());
        }

        long now = level.getGameTime();
        Set<Retry> blocked = new HashSet<>();
        Deque<BlockPos> pendingPositions = new ArrayDeque<>();
        Set<BlockPos> visitedPositions = new HashSet<>();
        List<BlockPos> nodes = new ArrayList<>();
        List<BlockPos> consumers = new ArrayList<>();
        Map<BlockPos, SourceEntry> sourcesByKey = new LinkedHashMap<>();
        Map<BlockPos, SourceEntry> sourceEntriesByDependency = new HashMap<>();
        Set<BlockPos> sourceDependencies = new LinkedHashSet<>();
        boolean scanLimitExceeded = false;
        pendingPositions.add(startConsumer.immutable());
        while (!pendingPositions.isEmpty()) {
            BlockPos current = pendingPositions.removeFirst();
            if (!visitedPositions.add(current)) {
                continue;
            }

            if (visitedPositions.size() > MAX_VISITED_POSITIONS) {
                scanLimitExceeded = true;
                break;
            }

            if (!level.isLoaded(current)) {
                continue;
            }

            BlockState currentState = level.getBlockState(current);
            boolean currentIsFiber = isFiber(currentState);
            boolean currentIsConsumer = isConsumer(currentState);
            if (!currentIsFiber && !currentIsConsumer) {
                continue;
            }

            BlockPos node = current.immutable();
            nodes.add(node);
            if (currentIsConsumer) {
                consumers.add(node);
            }

            for (Direction direction : Iterate.directions) {
                if (currentIsConsumer && !canConsumerConnectOnSide(currentState, direction)) {
                    continue;
                }

                if (!currentIsConsumer && !OpticalFiberBlock.isConnected(currentState, direction)) {
                    continue;
                }

                BlockPos neighbor = current.relative(direction);
                if (!level.isLoaded(neighbor)) {
                    continue;
                }

                BlockState neighborState = level.getBlockState(neighbor);
                if (currentIsConsumer) {
                    if (OpticalFiberBlock.isConnected(neighborState, direction.getOpposite())) {
                        pendingPositions.addLast(neighbor.immutable());
                    }
                    continue;
                }

                if (isFiber(neighborState)) {
                    if (OpticalFiberBlock.isConnected(neighborState, direction.getOpposite())) {
                        pendingPositions.addLast(neighbor.immutable());
                    }
                    continue;
                }

                if (isConsumer(neighborState)) {
                    if (canConsumerConnectOnSide(neighborState, direction.getOpposite())) {
                        pendingPositions.addLast(neighbor.immutable());
                    }
                    continue;
                }

                if (!OpticalFiberBlock.canConnectTo(level, neighbor, neighborState, direction.getOpposite())) {
                    continue;
                }

                SourceEntry sourceEntry = sourceEntriesByDependency.get(neighbor);
                boolean isNewlyResolved = sourceEntry == null;
                if (isNewlyResolved) {
                    sourceEntry = resolveSourceEntry(level, neighbor, neighborState, now, blocked);
                    if (sourceEntry == null) {
                        continue;
                    }
                }

                Source source = sourceEntry.discoveredSource();
                List<BlockPos> dependencies = source.dependencies();
                if (isNewlyResolved) {
                    for (BlockPos dependency : dependencies) {
                        sourceEntriesByDependency.put(dependency, sourceEntry);
                    }
                }

                sourceDependencies.addAll(dependencies);
                if (!source.topologyValid()) {
                    continue;
                }

                BlockPos sourceKey = source.key();
                SourceEntry previous = sourcesByKey.get(sourceKey);
                boolean isNewLogicalSource = previous == null;
                if (isNewLogicalSource || sourceEntry.currentFluxLm() > previous.currentFluxLm()) {
                    sourcesByKey.put(sourceKey, sourceEntry);
                }
                if (!isNewLogicalSource) {
                    continue;
                }

                enqueueFibersConnectedToSource(level, source, pendingPositions, visitedPositions);
            }
        }

        if (!blocked.isEmpty()) {
            long retryAt = Long.MIN_VALUE;
            Set<BlockPos> contacts = new HashSet<>();
            for (Retry retry : blocked) {
                retryAt = Math.max(retryAt, retry.tick());
                contacts.addAll(retry.contacts());
            }
            return new ScanResult(null, List.copyOf(consumers), retryAt, Set.copyOf(contacts));
        }

        consumers.sort(POSITION_ORDER);
        nodes.sort(POSITION_ORDER);
        List<BlockPos> members = List.copyOf(consumers);
        OpticalPowerNetwork network = new OpticalPowerNetwork(List.copyOf(nodes), members, Map.copyOf(sourcesByKey), Set.copyOf(sourceDependencies), scanLimitExceeded);
        return new ScanResult(network, members, Long.MIN_VALUE, Set.of());
    }

    private @Nullable SourceEntry resolveSourceEntry(Level level, BlockPos pos, BlockState state, long now, Set<Retry> blocked) {
        Block provider = state.getBlock();
        if (!(provider instanceof OpticalPowerSource sourceProvider)) {
            Source source = new Source(pos, OpticalPowerNetwork.ORDINARY_LIGHT_FLUX_LM);
            return new SourceEntry(pos.immutable(), source, source.fluxLm(), true);
        }

        Retry direct = retries.find(pos, provider);
        if (direct != null && now < direct.tick()) {
            blocked.add(direct);
            return null;
        }

        try {
            Source source = sourceProvider.resolveOpticalPowerSource(level, pos, state);
            Retry retry = retries.match(pos, provider, source, direct);
            double fluxLm = source.fluxLm();
            if (retry != null) {
                retries.remember(retry);
                if (now < retry.tick()) {
                    blocked.add(retry);
                    return null;
                }

                if (retry.verifyDynamic() && source.dynamic() && source.topologyValid()) {
                    fluxLm = OpticalPowerNetwork.readDynamicFlux(level, pos, state, sourceProvider, source);
                }
                retries.recover(retry);
            }
            return new SourceEntry(pos.immutable(), source, fluxLm, false);
        }
        catch (DynamicSourceFailure failure) {
            blocked.add(retries.defer(level, failure));
        }
        catch (RuntimeException failure) {
            blocked.add(retries.defer(level, pos, provider, null, failure));
        }
        return null;
    }

    record ScanResult(@Nullable OpticalPowerNetwork network, List<BlockPos> consumers, long retryAt, Set<BlockPos> failedContacts) {}
}
