package net.ty.createcraftedbeginning.gas.network.segment;

import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment.PressureModel;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import net.ty.createcraftedbeginning.content.airtights.airtightmeters.AirtightManometerBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AirtightPipeConnections;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AxisGasPipeBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightpump.AirtightPumpBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightvalve.AirtightValveBlock;
import net.ty.createcraftedbeginning.gas.atmosphere.AtmosphereStateResolver;
import net.ty.createcraftedbeginning.gas.network.GasConnectionResolver;
import net.ty.createcraftedbeginning.gas.network.GasNetworkChunks;
import net.ty.createcraftedbeginning.gas.network.custody.UnresolvedGasCustody;
import net.ty.createcraftedbeginning.gas.network.segment.LocalStoragePorts.ResolvedStoragePort;
import net.ty.createcraftedbeginning.gas.network.segment.ManometerPaths.Ends;
import net.ty.createcraftedbeginning.gas.network.segment.PipePageConnections.PageContact;
import net.ty.createcraftedbeginning.gas.network.segment.PipePageStorage.Run;
import net.ty.createcraftedbeginning.gas.network.segment.SegmentGasNetworkRuntime.PipeContents;
import net.ty.createcraftedbeginning.gas.network.segment.SegmentGasNetworkRuntime.PipeOutflow;
import net.ty.createcraftedbeginning.gas.network.segment.SegmentGasNetworkRuntime.PipePressures;
import net.ty.createcraftedbeginning.gas.network.segment.StraightPipeInflow.PipeEnd;
import net.ty.createcraftedbeginning.gas.network.segment.StraightPipeSpans.Span;
import net.ty.createcraftedbeginning.gas.network.segment.ledger.SegmentGasLedger;
import net.ty.createcraftedbeginning.gas.network.segment.routing.GasDeviceRoutes;
import net.ty.createcraftedbeginning.gas.network.segment.routing.GasRouteDevice;
import net.ty.createcraftedbeginning.gas.storage.GasTank;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferEndpoint;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class SegmentGasNetwork {
    static final long NO_PRESSURE_READING = -1;
    private static final int PUMP_CHAMBER_SETTLEMENTS_PER_TICK = 2;
    private static final int DISCOVERIES_PER_TICK = 4;
    private static final int REBUILDS_PER_TICK = 2;
    private static final int BOUNDARY_SAMPLE_INTERVAL_TICKS = 20;
    private static final int BOUNDARY_PAGES_PER_SAMPLE = 8;
    private final LinkedHashSet<PipePageRuntime> boundarySamples = new LinkedHashSet<>();
    private final GasDeviceRoutes routes;
    private final ServerLevel level;
    private final SegmentGasLedger<PipePageStorage, PumpFaceChambers> ledger;
    private final PipePageIndex index = new PipePageIndex();
    private final LinkedHashSet<PipePageStorage> pendingRestoration = new LinkedHashSet<>();
    private final LinkedHashSet<PipePageStorage> priorityRestoration = new LinkedHashSet<>();
    private final LinkedHashSet<BlockPos> seeds = new LinkedHashSet<>();
    private final LinkedHashSet<PipePageRuntime> rebuilding = new LinkedHashSet<>();
    private final LinkedHashSet<BlockPos> pendingBoundaryChanges = new LinkedHashSet<>();
    private final SegmentGasNetworkContext context = new SegmentGasNetworkContext();
    private final Set<PipePageRuntime> prepared = Collections.newSetFromMap(new IdentityHashMap<>());
    private final ManometerPaths manometers;
    private long servicedTick = Long.MIN_VALUE;

    SegmentGasNetwork(ServerLevel level, SegmentGasLedger<PipePageStorage, PumpFaceChambers> ledger) {
        this.level = level;
        this.ledger = ledger;
        manometers = new ManometerPaths(level, index, prepared);
        GasRouteConnections connections = new GasRouteConnections(level, ledger.portReceipts(), index, context, prepared, pendingBoundaryChanges::add);
        routes = new GasDeviceRoutes(level, connections);
        ledger.forEachPage(pendingRestoration::add);
    }

    private static void notifyPageEndpoints(PipePageStorage storage, Consumer<BlockPos> notify) {
        notify.accept(storage.origin);
        if (storage.length <= 1) {
            return;
        }

        notify.accept(storage.origin.relative(storage.direction, storage.length - 1));
    }

    private static @Nullable PipePressures pressureRange(long first, long second) {
        long maximum = Math.max(first, second);
        if (maximum == NO_PRESSURE_READING) {
            return null;
        }

        long minimum = first == NO_PRESSURE_READING || second == NO_PRESSURE_READING ? maximum : Math.min(first, second);
        return new PipePressures(minimum, maximum);
    }

    private static @Nullable Direction findStraightDirection(BlockState state) {
        if (!AirtightPipeConnections.isStoragePipe(state.getBlock())) {
            return null;
        }

        Axis axis = null;
        for (Direction face : Iterate.directions) {
            if (!AirtightPipeConnections.isOpen(state, face)) {
                continue;
            }

            Axis faceAxis = face.getAxis();
            if (axis != null && axis != faceAxis) {
                return null;
            }

            axis = faceAxis;
        }

        if (axis == null) {
            return null;
        }

        return Direction.fromAxisAndDirection(axis, AxisDirection.POSITIVE);
    }

    long pressurePaAt(BlockPos pos, Direction face) {
        PipePageRuntime domain = index.findPageAt(pos);
        if (domain == null) {
            return storagePressure(pos, face);
        }

        PipePageStorage storage = domain.storage;
        if (!PipePageConnections.isPipeFaceReady(level, pos, face) || !domain.accessible()) {
            return NO_PRESSURE_READING;
        }

        Run run = storage.runAt(pos, face);
        if (run == null) {
            return NO_PRESSURE_READING;
        }

        return run.pressure();
    }

    @Nullable PipePressures readManometer(BlockPos pos) {
        PipePageRuntime page = straightPageAt(pos);
        if (page == null) {
            if (!GasNetworkChunks.isLoaded(level, pos)) {
                return null;
            }

            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof AirtightManometerBlock)) {
                return null;
            }

            Direction face = Direction.fromAxisAndDirection(state.getValue(AxisGasPipeBlock.AXIS), AxisDirection.POSITIVE);
            return pressureRange(externalPressure(pos, face), externalPressure(pos, face.getOpposite()));
        }

        PipePageStorage storage = page.storage;
        Run run = storage.run(storage.index(pos));
        if (run == null) {
            return null;
        }

        Ends ends = manometers.resolve(page, run);
        if (ends == null) {
            long pressure = run.pressure();
            return new PipePressures(pressure, pressure);
        }

        return pressureRange(endPressure(ends.first()), endPressure(ends.second()));
    }

    Optional<PipeContents> readPipeContents(BlockPos pos) {
        return readPipeContents(pos, null);
    }

    Optional<PipeContents> readPipeContents(BlockPos pos, @Nullable Direction face) {
        PipePageRuntime page = index.findPageAt(pos);
        if (page == null || !prepared.contains(page) || !GasNetworkChunks.isLoaded(level, pos) || !page.accessible()) {
            return Optional.empty();
        }

        PipePageStorage storage = page.storage;
        if (storage.valve() && face != null && face.getAxis() != storage.direction.getAxis()) {
            return Optional.empty();
        }

        Run run = face == null ? storage.run(storage.index(pos)) : storage.runAt(pos, face);
        if (run == null) {
            return Optional.empty();
        }

        LocalGasNode node = run.boundNode();
        Span span = node == null ? null : node.span();
        if (storage.valve() && face == null && (span == null || span != storage.chamber(true).span())) {
            return Optional.empty();
        }

        GasPressureCompartment inventory = span == null ? run.tank() : span.tank();
        long cells = span == null ? run.last() - run.first() + 1L : span.cells();
        return Optional.of(new PipeContents(inventory.getGasStack(), cells, inventory.getVolume()));
    }

    boolean hasStraightPipeInflow(BlockPos pos, Predicate<GasStack> filter) {
        PipePageRuntime page = straightPageAt(pos);
        if (page == null) {
            return false;
        }

        PipePageStorage storage = page.storage;
        Run run = storage.run(storage.index(pos));
        if (run == null) {
            return false;
        }

        long tick = level.getGameTime() - 1;
        if (context.straightInflow.hasInflow(run, pos, tick, filter)) {
            return true;
        }

        if (!storage.valve()) {
            return false;
        }

        Run upper = storage.chamber(true);
        Span span = run.span();
        return (span == null || span != upper.span()) && context.straightInflow.hasInflow(upper, pos, tick, filter);
    }

    @Nullable PipeOutflow readPipeOutflow(BlockPos pos) {
        Run run = straightRunAt(pos);
        if (run == null) {
            return null;
        }

        return context.straightInflow.outflowAt(run, pos, level.getGameTime() - 1);
    }

    void pipeLoaded(BlockPos pos, BlockState state) {
        if (AirtightPipeConnections.isStoragePipe(state.getBlock())) {
            requestPageRestorationAt(pos);
            seeds.add(pos.immutable());
        }

        routes.loaded(pos, state);
        changed(pos);
    }

    void connectionChanged(BlockPos pos) {
        if (GasNetworkChunks.isLoaded(level, pos)) {
            pipeLoaded(pos, level.getBlockState(pos));
            return;
        }

        changed(pos);
    }

    void blockChanged(BlockPos pos, BlockState before, BlockState after) {
        PipeSpanTopologyGuard guard = context.topologyGuard;
        if (guard.hasProtectedSpans()) {
            BlockPos location = pos.immutable();
            if (guard.deferIfAffectsProtectedSpan(index.getWatchingPages(location), () -> blockChanged(location, before, after))) {
                return;
            }
        }

        Block beforeBlock = before.getBlock();
        Block afterBlock = after.getBlock();
        boolean sameBlock = before.is(afterBlock);
        if (!sameBlock) {
            ledger.portReceipts().forgetReceipt(pos);
        }

        PipePageRuntime owner = index.findPageAt(pos);
        if (beforeBlock instanceof AirtightValveBlock && sameBlock && before.getValue(AirtightValveBlock.AXIS) == after.getValue(AirtightValveBlock.AXIS) && owner != null && prepared.contains(owner)) {
            boolean open = after.getValue(AirtightValveBlock.OPEN);
            if (before.getValue(AirtightValveBlock.OPEN) != open && owner.switchValve(context.spans, open)) {
                return;
            }
        }

        routes.loaded(pos, after);
        boolean storagePipe = AirtightPipeConnections.isStoragePipe(afterBlock);
        if (owner != null || storagePipe) {
            seeds.add(pos.immutable());
        }

        if (owner != null) {
            detachInventory(owner);
            owner.blockChanged(pos, before, after);
        }
        else if (AirtightPipeConnections.isStoragePipe(beforeBlock) && (!storagePipe || AirtightPipeConnections.isSplitPipe(beforeBlock) && !sameBlock)) {
            PipePageStorage storage = requestPageRestorationAt(pos);
            if (storage != null) {
                storage.remove(storage.index(pos));
                seeds.add(pos.immutable());
            }
        }

        changed(pos, !GasRouteDevice.isInlineDevice(afterBlock));
    }

    void clearCapturedPortReceipt(BlockPos pos, CompoundTag capturedData) {
        ledger.portReceipts().clearCapturedReceipt(pos, capturedData);
    }

    void deviceControlChanged(BlockPos pos) {
        PipePageRuntime page = index.findPageAt(pos);
        if (page != null && page.storage.valve()) {
            SmartPipeGate gate = page.smartGate();
            if (gate != null) {
                gate.retire();
            }

            PipeSpanTopologyGuard guard = context.topologyGuard;
            if (guard.hasProtectedSpans()) {
                BlockPos location = pos.immutable();
                if (guard.deferIfAffectsProtectedSpan(index.getWatchingPages(location), () -> deviceControlChanged(location))) {
                    return;
                }
            }

            invalidate(page);
            return;
        }

        routes.controlChanged(pos);
    }

    void pumpFaceRemoved(AirtightPumpBlockEntity pump, Direction former) {
        PumpFaceChambers chambers = ledger.pumpChambers();
        chambers.beginClose(pump, former);
        chambers.beginClose(pump, former.getOpposite());
    }

    void chunkChanged(long chunk) {
        PipeSpanTopologyGuard guard = context.topologyGuard;
        if (guard.hasProtectedSpans() && guard.deferIfAffectsProtectedSpan(index.getWatchingPages(chunk), () -> chunkChanged(chunk))) {
            return;
        }

        routes.chunkChanged(chunk);
        invalidateWatchingPages(index.getWatchingPages(chunk), null);
    }

    void portStorageChanged(BlockPos pos, Object storageIdentity) {
        routes.storageChanged(pos, storageIdentity);
        for (PipePageRuntime domain : index.getWatchingPages(pos)) {
            domain.storageChanged(storageIdentity);
        }
    }

    void tick() {
        long now = level.getGameTime();
        if (servicedTick == now) {
            return;
        }

        servicedTick = now;
        context.spans.settlePendingCuts();
        ledger.pumpChambers().settleClosures(PUMP_CHAMBER_SETTLEMENTS_PER_TICK, this::changed);
        if (!priorityRestoration.isEmpty()) {
            restorePage(priorityRestoration.removeFirst());
        }

        if (!pendingRestoration.isEmpty()) {
            restorePage(pendingRestoration.getFirst());
        }

        int boundaryChanges = Math.min(pendingBoundaryChanges.size(), DISCOVERIES_PER_TICK);
        for (int i = 0; i < boundaryChanges; i++) {
            changed(pendingBoundaryChanges.removeFirst());
        }

        int remaining = Math.min(seeds.size(), DISCOVERIES_PER_TICK);
        while (remaining > 0 && !seeds.isEmpty()) {
            remaining -= discover(seeds.removeFirst(), remaining);
        }

        int rebuilds = Math.min(rebuilding.size(), REBUILDS_PER_TICK);
        for (int i = 0; i < rebuilds && !rebuilding.isEmpty(); i++) {
            PipePageRuntime domain = rebuilding.removeFirst();
            try {
                repair(domain);
            }
            catch (RuntimeException | Error failure) {
                if (context.spans.hasPendingCuts()) {
                    rebuilding.add(domain);
                }

                throw failure;
            }
        }

        if (now % BOUNDARY_SAMPLE_INTERVAL_TICKS == 0) {
            ledger.pumpChambers().recover(level, PUMP_CHAMBER_SETTLEMENTS_PER_TICK, this::recoverChamberGas);
            sampleBoundaries(now);
        }

        routes.tick(now);
        context.topology.advance();
        context.workQueue.tick(now);
    }

    private long endPressure(PipeEnd end) {
        BlockPos cell = end.cell();
        Direction face = end.face();
        BlockPos neighbor = cell.relative(face);
        if (!GasNetworkChunks.isLoaded(level, neighbor) || !PipePageConnections.isPipeFaceReady(level, cell, face)) {
            return NO_PRESSURE_READING;
        }

        Block block = level.getBlockState(neighbor).getBlock();
        if (AirtightPipeConnections.isSplitPipe(block) || GasRouteDevice.isInlineDevice(block)) {
            if (!GasConnectionResolver.resolveAdjacentConnection(level, cell, face).hasTransportConnection()) {
                return NO_PRESSURE_READING;
            }

            return pressurePaAt(cell, face);
        }

        if (AirtightPipeConnections.isStoragePipe(block)) {
            PipePageRuntime peer = index.findPageAt(neighbor);
            if (peer == null || !prepared.contains(peer)) {
                return NO_PRESSURE_READING;
            }

            return pressurePaAt(neighbor, face.getOpposite());
        }

        return externalPressure(cell, face);
    }

    private long externalPressure(BlockPos cell, Direction face) {
        BlockPos neighbor = cell.relative(face);
        if (!GasNetworkChunks.isLoaded(level, neighbor)) {
            return NO_PRESSURE_READING;
        }

        long pressure = storagePressure(neighbor, face.getOpposite());
        if (pressure != NO_PRESSURE_READING || !GasConnectionResolver.resolveAdjacentConnection(level, cell, face).isAtmospheric()) {
            return pressure;
        }

        return AtmosphereStateResolver.resolvePressurePa(level, neighbor);
    }

    private long storagePressure(BlockPos pos, Direction face) {
        ResolvedStoragePort port = LocalStoragePorts.findPort(level, pos, face);
        if (port == null || port.handler().getTanks() != 1) {
            return NO_PRESSURE_READING;
        }

        return port.access().getPressurePa();
    }

    private @Nullable PipePageRuntime straightPageAt(BlockPos pos) {
        PipePageRuntime page = index.findPageAt(pos);
        if (page == null || !prepared.contains(page) || !GasNetworkChunks.isLoaded(level, pos) || page.storage.junction()) {
            return null;
        }

        return page;
    }

    private @Nullable Run straightRunAt(BlockPos pos) {
        PipePageRuntime page = straightPageAt(pos);
        if (page == null) {
            return null;
        }

        PipePageStorage storage = page.storage;
        return storage.run(storage.index(pos));
    }

    private void recoverChamberGas(BlockPos pos, Direction side, GasTank legacy) {
        if (!GasNetworkChunks.isLoaded(level, pos)) {
            return;
        }

        PipePageRuntime page = index.findPageAt(pos);
        if (page == null) {
            ResolvedStoragePort port = LocalStoragePorts.findPort(level, pos, side);
            if (port != null && port.handler().getTanks() == 1 && port.inventory().getPressureModel() == PressureModel.VARIABLE) {
                restoreLegacyGas(pos, side, legacy, GasPressureTransferEndpoint.compartment(port.access()), () -> port.matchesBinding(LocalStoragePorts.findPort(level, pos, side)), () -> LocalStoragePorts.recordTransfer(port, ledger.portReceipts()));
            }

            return;
        }

        if (!prepared.contains(page) || !page.accessible() || !PipePageConnections.isPipeFaceReady(level, pos, side)) {
            return;
        }

        Run run = page.storage.runAt(pos, side);
        LocalGasNode node = run == null ? null : run.boundNode();
        PipePageBinding binding = context.bindings.get(page);
        if (node != null && binding != null) {
            restoreLegacyGas(pos, side, legacy, node.access(), () -> prepared.contains(page) && page.accessible() && PipePageConnections.isPipeFaceReady(level, pos, side), () -> binding.exchange.inventoryChanged(node));
        }
    }

    private void restoreLegacyGas(BlockPos pos, Direction side, GasTank legacy, GasPressureTransferEndpoint target, BooleanSupplier available, Runnable inventoryChanged) {
        GasPressureTransferEndpoint source = GasPressureTransferEndpoint.compartment(legacy);
        long hardLimit = GasPressureLimits.HARD_PRESSURE_PA;
        GasPressureTransferService.transferDrivenWithLimitsAtomically(source, target, 0, legacy.getStoredAmount(), hardLimit, target.getMaxPressurePa(), false, available, gas -> true, custody -> custody.settleAndRetain(amount -> inventoryChanged.run(), entry -> UnresolvedGasCustody.retainTransfer(level, pos.relative(side), pos, entry)), (gas, amount) -> inventoryChanged.run());
    }

    private void changed(BlockPos pos) {
        changed(pos, false);
    }

    private void changed(BlockPos pos, boolean forgetStocklessBoundary) {
        PipeSpanTopologyGuard guard = context.topologyGuard;
        if (guard.hasProtectedSpans()) {
            BlockPos location = pos.immutable();
            if (guard.deferIfAffectsProtectedSpan(index.getWatchingPages(location), () -> changed(location, forgetStocklessBoundary))) {
                return;
            }
        }

        routes.changed(pos);
        invalidateWatchingPages(index.getWatchingPages(pos), forgetStocklessBoundary ? pos : null);
    }

    private void invalidateWatchingPages(Set<PipePageRuntime> pages, @Nullable BlockPos formerStocklessBoundary) {
        Throwable firstFailure = null;
        for (PipePageRuntime page : pages) {
            if (formerStocklessBoundary != null) {
                page.forgetStocklessBoundary(formerStocklessBoundary);
            }

            try {
                invalidate(page);
            }
            catch (RuntimeException | Error failure) {
                if (firstFailure == null) {
                    firstFailure = failure;
                    continue;
                }

                if (firstFailure == failure) {
                    continue;
                }

                firstFailure.addSuppressed(failure);
            }
        }

        if (firstFailure instanceof RuntimeException exception) {
            throw exception;
        }

        if (firstFailure instanceof Error error) {
            throw error;
        }
    }

    private void restorePage(PipePageStorage storage) {
        priorityRestoration.remove(storage);
        if (!pendingRestoration.remove(storage)) {
            return;
        }

        registerDomain(storage);
    }

    private @Nullable PipePageStorage requestPageRestorationAt(BlockPos pos) {
        if (pendingRestoration.isEmpty()) {
            return null;
        }

        PipePageStorage stored = ledger.findPageAt(pos);
        if (stored == null || !pendingRestoration.contains(stored)) {
            return null;
        }

        priorityRestoration.add(stored);
        return stored;
    }

    private void sampleBoundaries(long now) {
        int count = Math.min(boundarySamples.size(), BOUNDARY_PAGES_PER_SAMPLE);
        for (int i = 0; i < count; i++) {
            PipePageRuntime domain = boundarySamples.removeFirst();
            if (domain.hasNoBoundaryEdges()) {
                continue;
            }

            boundarySamples.add(domain);
            domain.sampleBoundaryEdges(now);
        }
    }

    private void repair(PipePageRuntime domain) {
        PipePageBinding binding = context.bindings.get(domain);
        if (binding == null || !domain.accessible()) {
            return;
        }

        invalidateEdges(domain, binding);
        boolean bound;
        try {
            bound = bindPageEdges(domain, binding);
        }
        catch (RuntimeException | Error failure) {
            try {
                binding.detach();
            }
            catch (RuntimeException | Error cleanupFailure) {
                if (cleanupFailure != failure) {
                    failure.addSuppressed(cleanupFailure);
                }
            }

            throw failure;
        }

        if (!bound) {
            binding.detach();
            return;
        }

        prepared.add(domain);
        notifyPageEndpoints(domain.storage, routes::changed);
        if (domain.hasNoBoundaryEdges()) {
            return;
        }

        boundarySamples.add(domain);
    }

    private boolean bindPageEdges(PipePageRuntime domain, PipePageBinding binding) {
        boolean junction = domain.storage.junction();
        index.refreshPortWatches(level, domain);
        if (junction) {
            if (!domain.buildJunction(binding)) {
                return false;
            }
        }
        else if (!validateLineForRebuild(domain) || !binding.prepare()) {
            return false;
        }

        for (PageContact contact : PipePageConnections.findContacts(level, index, domain)) {
            if (!prepared.contains(contact.peer())) {
                continue;
            }

            if (!PipePageConnections.connect(binding, contact)) {
                return false;
            }
        }

        return true;
    }

    private void invalidateEdges(PipePageRuntime domain, PipePageBinding binding) {
        manometers.invalidate(domain);
        if (prepared.remove(domain)) {
            notifyPageEndpoints(domain.storage, routes::changed);
        }

        boundarySamples.remove(domain);
        binding.detach();
    }

    private void invalidate(PipePageRuntime domain) {
        PipePageBinding binding = context.bindings.get(domain);
        if (binding == null) {
            return;
        }

        try {
            invalidateEdges(domain, binding);
        }
        finally {
            rebuilding.add(domain);
        }
    }

    private int discover(BlockPos pos, int budget) {
        if (!GasNetworkChunks.isLoaded(level, pos)) {
            return 1;
        }

        if (requestPageRestorationAt(pos) != null) {
            seeds.add(pos.immutable());
            return 1;
        }

        PipePageRuntime center = index.findPageAt(pos);
        BlockState state = level.getBlockState(pos);
        if (!AirtightPipeConnections.isStoragePipe(state.getBlock())) {
            if (center != null) {
                split(center, pos);
            }

            return 1;
        }

        if (AirtightPipeConnections.isSplitPipe(state.getBlock())) {
            Direction direction = Direction.fromAxisAndDirection(AirtightPipeConnections.inlineAxis(state), AxisDirection.POSITIVE);
            if (center != null && center.storage.valve()) {
                if (center.storage.direction == direction) {
                    return 1;
                }

                detachInventory(center);
                PipePageStorage rotated = center.storage.rotateValve(direction);
                remove(center);
                add(rotated);
                return 1;
            }

            PipePageStorage valve = center == null ? new PipePageStorage(pos, direction, 1) : separateCell(center, pos, direction);
            valve.makeValve();
            add(valve);
            return 1;
        }

        if (center != null && center.storage.valve()) {
            split(center, pos);
            seeds.add(pos.immutable());
            return 1;
        }

        Direction direction = findStraightDirection(state);
        if (direction == null) {
            for (Direction face : Iterate.directions) {
                if (!AirtightPipeConnections.isOpen(state, face)) {
                    continue;
                }

                cutAt(pos, center);
                break;
            }

            return 1;
        }

        int count = 1;
        BlockPos first = pos;
        if (center != null) {
            PipePageStorage storage = center.storage;
            if (storage.junction() || storage.direction != direction) {
                PipePageStorage cell = separateCell(center, pos, direction);
                add(cell);
                seeds.add(pos.immutable());
                return 1;
            }

            first = storage.origin;
            count = storage.length;
        }

        BlockPos before = first.relative(direction.getOpposite());
        BlockPos after = first.relative(direction, count);
        PipePageRuntime left = findMergeNeighbor(before, direction);
        PipePageRuntime right = findMergeNeighbor(after, direction);
        int leftLength = left == null ? 0 : left.storage.length;
        if (count + leftLength > PipePageStorage.MAX_CELLS) {
            left = null;
            leftLength = 0;
        }

        int rightLength = right == null ? 0 : right.storage.length;
        if (count + leftLength + rightLength > PipePageStorage.MAX_CELLS) {
            right = null;
            rightLength = 0;
        }

        if (center != null && left == null && right == null) {
            return 1;
        }

        int consumed = 1;
        if (center == null && budget > 1 && !seeds.isEmpty()) {
            BlockPos next = seeds.getFirst();
            if (right == null && next.equals(after)) {
                consumed = countConsecutiveSeeds(pos, direction, left, budget);
            }
            else if (left == null && next.equals(before)) {
                consumed = countConsecutiveSeeds(pos, direction.getOpposite(), right, budget);
                first = pos.relative(direction, 1 - consumed);
            }

            count = consumed;
        }

        if (left != null) {
            first = left.storage.origin;
        }

        PipePageStorage joined = new PipePageStorage(first, direction, count + leftLength + rightLength);
        copy(joined, left);
        copy(joined, center);
        copy(joined, right);
        remove(left);
        remove(center);
        remove(right);
        for (int i = 1; i < consumed; i++) {
            changed(pos);
            pos = seeds.removeFirst();
        }

        add(joined);
        return consumed;
    }

    private int countConsecutiveSeeds(BlockPos pos, Direction step, @Nullable PipePageRuntime neighbor, int budget) {
        if (ledger.findPageAt(seeds.getFirst()) != null || !isReadyStraightPipe(pos, step)) {
            return 1;
        }

        if (neighbor != null) {
            PipePageStorage storage = neighbor.storage;
            budget = Math.min(budget, PipePageStorage.MAX_CELLS - storage.length);
            if (budget < 2 || storage.released() != 0 || !neighbor.accessible()) {
                return 1;
            }

            for (int i = 0; i < storage.length; i++) {
                if (storage.run(i) != null) {
                    return 1;
                }
            }

            if (!PipePageConnections.isPipeFaceReady(level, pos.relative(step.getOpposite()), step)) {
                return 1;
            }
        }

        int count = 1;
        BlockPos expected = pos.relative(step);
        for (BlockPos next : seeds) {
            if (!next.equals(expected) || !isReadyStraightPipe(next, step)) {
                break;
            }

            expected = next.relative(step);
            if (ledger.findPageAt(expected) != null) {
                break;
            }

            Set<PipePageRuntime> watchers = index.getWatchingPages(pos);
            if (!watchers.isEmpty() && (watchers.size() != 1 || !watchers.contains(neighbor))) {
                break;
            }

            count++;
            if (count == budget) {
                break;
            }

            pos = next;
        }

        return count;
    }

    private boolean isReadyStraightPipe(BlockPos pos, Direction step) {
        if (!PipePageConnections.isPipeFaceReady(level, pos, step)) {
            return false;
        }

        BlockState state = level.getBlockState(pos);
        return !AirtightPipeConnections.isSplitPipe(state.getBlock()) && AirtightPipeConnections.straightAxis(state) == step.getAxis();
    }

    private @Nullable PipePageRuntime findMergeNeighbor(BlockPos pos, Direction direction) {
        PipePageRuntime found = index.findPageAt(pos);
        if (found == null) {
            return null;
        }

        PipePageStorage storage = found.storage;
        if (storage.valve() || storage.junction() || storage.direction != direction || !GasNetworkChunks.isLoaded(level, pos)) {
            return null;
        }

        BlockState state = level.getBlockState(pos);
        if (AirtightPipeConnections.isSplitPipe(state.getBlock()) || findStraightDirection(state) != direction) {
            return null;
        }

        return found;
    }

    private void detachInventory(PipePageRuntime domain) {
        if (context.spans.hasPendingCuts()) {
            context.spans.settlePendingCuts();
        }

        PipePageStorage storage = domain.storage;
        Run first = storage.run(0);
        Run last = storage.lastRun();
        if ((first == null || first.span() == null) && (last == null || last.span() == null)) {
            return;
        }

        invalidate(domain);
    }

    private void copy(PipePageStorage joined, @Nullable PipePageRuntime domain) {
        if (domain == null) {
            return;
        }

        detachInventory(domain);
        PipePageStorage storage = domain.storage;
        storage.copyInto(joined);
        joined.addReleased(storage.released());
    }

    private void split(PipePageRuntime domain, BlockPos pos) {
        PipePageStorage old = domain.storage;
        int i = old.index(pos);
        detachInventory(domain);
        old.remove(i);
        int remaining = old.length - i - 1;
        remove(domain);
        long released = old.released();
        if (i > 0) {
            PipePageStorage left = new PipePageStorage(old.origin, old.direction, i);
            old.copyInto(left);
            left.addReleased(released);
            released = 0;
            add(left);
        }

        if (remaining > 0) {
            PipePageStorage right = new PipePageStorage(pos.relative(old.direction), old.direction, remaining);
            old.copyInto(right);
            right.addReleased(released);
            add(right);
            return;
        }

        ledger.recordRetiredRelease(released);
    }

    private PipePageStorage separateCell(PipePageRuntime owner, BlockPos pos, Direction direction) {
        PipePageStorage old = owner.storage;
        int cellIndex = old.index(pos);
        int remaining = old.length - cellIndex - 1;
        Direction oldDirection = old.direction;
        PipePageStorage cell = new PipePageStorage(pos, direction, 1);
        detachInventory(owner);
        old.isolate(cellIndex);
        old.copyInto(cell);
        cell.addReleased(old.released());
        remove(owner);
        if (cellIndex > 0) {
            PipePageStorage left = new PipePageStorage(old.origin, oldDirection, cellIndex);
            old.copyInto(left);
            add(left);
        }

        if (remaining > 0) {
            PipePageStorage right = new PipePageStorage(pos.relative(oldDirection), oldDirection, remaining);
            old.copyInto(right);
            add(right);
        }

        return cell;
    }

    private void cutAt(BlockPos pos, @Nullable PipePageRuntime owner) {
        PipePageStorage chamber;
        if (owner == null) {
            chamber = new PipePageStorage(pos, Direction.EAST, 1);
        }
        else {
            PipePageStorage old = owner.storage;
            if (old.junction()) {
                if (old.run(0) != null) {
                    return;
                }

                old.markJunction();
                invalidate(owner);
                return;
            }

            chamber = separateCell(owner, pos, old.direction);
        }

        chamber.markJunction();
        add(chamber);
    }

    private boolean validateLineForRebuild(PipePageRuntime domain) {
        PipePageStorage line = domain.storage;
        Direction direction = line.direction;
        for (int i = -1; i <= line.length; i++) {
            BlockPos pos = line.origin.relative(direction, i);
            if (!GasNetworkChunks.isLoaded(level, pos)) {
                if (domain.canLeaveUnloaded(pos)) {
                    continue;
                }

                return false;
            }

            BlockState state = level.getBlockState(pos);
            boolean pipe = AirtightPipeConnections.isStoragePipe(state.getBlock());
            if (i == -1 || i == line.length) {
                if (!pipe) {
                    continue;
                }

                Direction face = i == -1 ? direction : direction.getOpposite();
                if (!AirtightPipeConnections.isOpen(state, face)) {
                    continue;
                }

                PipePageRuntime other = index.findPageAt(pos);
                if (other != null && (other.storage.junction() || other.storage.direction == direction)) {
                    continue;
                }

                if (findStraightDirection(state) == direction) {
                    seeds.add(pos);
                }

                return false;
            }

            if (!pipe) {
                seeds.add(pos);
                return false;
            }

            if (line.valve() != AirtightPipeConnections.isSplitPipe(state.getBlock()) || findStraightDirection(state) != direction) {
                return false;
            }
        }

        return true;
    }

    private void add(PipePageStorage storage) {
        ledger.addPage(storage);
        registerDomain(storage);
    }

    private void remove(@Nullable PipePageRuntime domain) {
        if (domain == null) {
            return;
        }

        invalidate(domain);
        index.unregisterPage(domain);
        context.bindings.remove(domain);
        PipePageStorage storage = domain.storage;
        notifyPageEndpoints(storage, this::changed);
        rebuilding.remove(domain);
        ledger.removePage(storage);
    }

    private boolean pendingPage(BlockPos pos) {
        return seeds.contains(pos) || rebuilding.contains(index.findPageAt(pos));
    }

    private void registerDomain(PipePageStorage storage) {
        PipePageRuntime domain = new PipePageRuntime(level, storage, ledger.portReceipts(), pendingBoundaryChanges::add, context.straightInflow, this::pendingPage);
        index.registerPage(domain);
        context.bindings.put(domain, new PipePageBinding(domain, context));
        notifyPageEndpoints(storage, this::changed);
        rebuilding.add(domain);
    }
}
