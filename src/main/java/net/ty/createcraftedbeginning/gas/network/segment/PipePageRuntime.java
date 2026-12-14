package net.ty.createcraftedbeginning.gas.network.segment;

import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.api.events.GasCollisionEvent;
import net.ty.createcraftedbeginning.api.gas.handler.GasHandler;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AirtightPipeBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AirtightPipeConnections;
import net.ty.createcraftedbeginning.content.airtights.airtighttank.AbstractAirtightTankBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtighttank.AirtightTankBlockEntity;
import net.ty.createcraftedbeginning.gas.behaviour.GasTransportBehaviour;
import net.ty.createcraftedbeginning.gas.network.GasConnectionResolver;
import net.ty.createcraftedbeginning.gas.network.GasNetworkChunks;
import net.ty.createcraftedbeginning.gas.network.custody.UnresolvedGasCustody;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.Recovery;
import net.ty.createcraftedbeginning.gas.network.segment.LocalStoragePorts.IndexedPort;
import net.ty.createcraftedbeginning.gas.network.segment.LocalStoragePorts.ResolvedStoragePort;
import net.ty.createcraftedbeginning.gas.network.segment.PipePageStorage.Run;
import net.ty.createcraftedbeginning.gas.network.segment.PressureSinkConnection.SinkCapabilityWatch;
import net.ty.createcraftedbeginning.gas.network.segment.StraightPipeInflow.PipeEnd;
import net.ty.createcraftedbeginning.gas.network.segment.ledger.PortReceipts;
import net.ty.createcraftedbeginning.gas.network.segment.routing.GasRouteDevice;
import net.ty.createcraftedbeginning.gas.storage.GasStorageOwner;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferEndpoint;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService.TransferCustody;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PipePageRuntime {
    final PipePageStorage storage;
    private final ServerLevel level;
    private final Map<Long, BlockPos> chunks = new LinkedHashMap<>();
    private final Map<Object, LocalGasNode> tanks = new IdentityHashMap<>();
    private final List<GasTransferEdge> edges = new ArrayList<>();
    private final Map<BlockPos, GasBoundaryEdge> boundaryEdges = new LinkedHashMap<>();
    private final List<SinkCapabilityWatch> boundaryWatches = new ArrayList<>();
    private final @Nullable Consumer<BlockPos> rebindBoundary;
    private final PortReceipts portReceipts;
    private final @Nullable StraightPipeInflow straightInflow;
    private final boolean[] removed;
    private final PipeInlet[] inlets;
    private @Nullable LocalGasExchange exchange;
    private @Nullable BlockPos startStocklessBoundary;
    private @Nullable BlockPos endStocklessBoundary;
    private boolean dirty = true;
    private boolean servicing;

    PipePageRuntime(ServerLevel level, PipePageStorage storage, PortReceipts portReceipts, @Nullable Consumer<BlockPos> rebindBoundary, @Nullable StraightPipeInflow straightInflow) {
        this.level = level;
        this.rebindBoundary = rebindBoundary;
        this.storage = storage;
        this.portReceipts = portReceipts;
        this.straightInflow = straightInflow;
        removed = new boolean[storage.length];
        inlets = new PipeInlet[storage.length];
        boolean junction = storage.junction();
        int first = junction ? 0 : -1;
        int last = junction ? 0 : storage.length;
        for (int i = first; i <= last; i++) {
            BlockPos pos = storage.origin.relative(storage.direction, i);
            chunks.putIfAbsent(ChunkPos.asLong(pos), pos);
        }
    }

    void retainTransfer(BlockPos source, BlockPos target, TransferCustody custody) {
        UnresolvedGasCustody.retainTransfer(level, source, target, custody);
    }

    GasPressureTransferEndpoint inletAt(BlockPos cell, GasPressureTransferEndpoint inventory) {
        int index = storage.index(cell);
        PipeInlet inlet = inlets[index];
        if (inlet == null || inlet.inventory != inventory) {
            inlet = new PipeInlet(inventory, inventory.atPipeContact((stored, incoming) -> GasCollisionEvent.handleCollision(level, cell, stored, incoming)));
            inlets[index] = inlet;
        }

        return inlet.contact;
    }

    void blockChanged(BlockPos pos, BlockState before, BlockState after) {
        int index = storage.index(pos);
        if (index == Integer.MIN_VALUE) {
            return;
        }

        invalidate();
        if (index < 0 || index >= storage.length || !(before.getBlock() instanceof AirtightPipeBlock) || after.getBlock() instanceof AirtightPipeBlock) {
            return;
        }

        if (servicing) {
            removed[index] = true;
            return;
        }

        storage.remove(index);
    }

    void invalidate() {
        dirty = true;
        if (straightInflow != null && !storage.junction()) {
            straightInflow.discard(storage.origin, storage.direction.getAxis(), storage.length);
        }

        for (SinkCapabilityWatch watch : boundaryWatches) {
            watch.retire();
        }
        boundaryWatches.clear();

        for (GasTransferEdge edge : edges) {
            edge.disconnect();
        }

        for (GasBoundaryEdge edge : boundaryEdges.values()) {
            edge.disconnect();
        }

        boundaryEdges.clear();
        edges.clear();
        tanks.clear();
        exchange = null;
    }

    boolean hasNoBoundaryEdges() {
        return boundaryEdges.isEmpty();
    }

    @Nullable StraightPipeInflow activeInflow() {
        if (dirty) {
            return null;
        }

        return straightInflow;
    }

    void sampleBoundaryEdges(long now) {
        for (GasBoundaryEdge edge : boundaryEdges.values()) {
            edge.sampleAndWake(now);
        }
    }

    void storageChanged(Object identity) {
        LocalGasNode node = tanks.get(identity);
        LocalGasExchange current = exchange;
        if (node == null || current == null) {
            return;
        }

        current.inventoryChanged(node);
    }

    void beginService() {
        servicing = true;
    }

    void endService() {
        servicing = false;
        if (!dirty) {
            return;
        }

        for (int i = 0; i < removed.length; i++) {
            if (!removed[i]) {
                continue;
            }

            removed[i] = false;
            storage.remove(i);
        }
    }

    void forgetStocklessBoundary(BlockPos pos) {
        if (pos.equals(startStocklessBoundary)) {
            startStocklessBoundary = null;
            return;
        }

        if (!pos.equals(endStocklessBoundary)) {
            return;
        }

        endStocklessBoundary = null;
    }

    boolean canLeaveUnloaded(BlockPos pos) {
        return pos.equals(startStocklessBoundary) || pos.equals(endStocklessBoundary);
    }

    boolean accessible() {
        for (BlockPos pos : chunks.values()) {
            if (!GasNetworkChunks.isLoaded(level, pos) && !canLeaveUnloaded(pos)) {
                return false;
            }
        }

        return true;
    }

    boolean buildEdges(LocalGasExchange current) {
        int length = storage.length;
        boolean[] present = new boolean[length];
        boolean[] joined = new boolean[length];
        boolean[] inlet = new boolean[length];
        boolean[] outlet = new boolean[length];
        Direction axis = storage.direction;
        Direction opposite = axis.getOpposite();
        Axis lineAxis = axis.getAxis();
        for (int i = -1; i <= length; i++) {
            BlockPos pos = storage.origin.relative(axis, i);
            if (!GasNetworkChunks.isLoaded(level, pos)) {
                if (!canLeaveUnloaded(pos)) {
                    return false;
                }

                continue;
            }

            BlockState state = level.getBlockState(pos);
            if (i < 0 || i == length) {
                observeBoundary(pos, state, i < 0);
            }

            if (i < 0 || i == length || !(state.getBlock() instanceof AirtightPipeBlock)) {
                continue;
            }

            present[i] = true;
            boolean straight = true;
            for (Direction face : Iterate.directions) {
                if (face.getAxis() != lineAxis && AirtightPipeConnections.isOpen(state, face)) {
                    straight = false;
                    break;
                }
            }

            GasTransportBehaviour transport = GasConnectionResolver.getTransportBehaviour(level, pos);
            if (!straight || transport == null || transport.getPendingFaces() != 0) {
                continue;
            }

            inlet[i] = AirtightPipeConnections.isOpen(state, opposite);
            outlet[i] = AirtightPipeConnections.isOpen(state, axis);
            joined[i] = i > 0 && outlet[i - 1] && inlet[i];
        }

        storage.reconcile(present, joined);
        dirty = false;
        exchange = current;
        for (int i = 0; i < length; i++) {
            Run run = storage.run(i);
            if (run == null || run.first() != i) {
                continue;
            }

            LocalGasNode node = current.bindSegment(run);
            node.owner = this;
            BlockPos start = storage.origin.relative(axis, i);
            node.start = start;
            if (joined[i]) {
                Run previous = storage.run(i - 1);
                if (previous != null) {
                    LocalGasNode left = current.bindSegment(previous);
                    BlockPos lowCell = start.relative(opposite);
                    Recovery recovery = (source, target, custody) -> UnresolvedGasCustody.retainTransfer(level, source == left ? lowCell : start, target == node ? start : lowCell, custody);
                    GasTransferEdge edge = current.connectContact(left, node, () -> !dirty && accessible(), recovery, edges::add);
                    edge.observePipeEnds(new PipeEnd(lowCell, axis), new PipeEnd(start, opposite));
                }
            }

            if (inlet[i]) {
                attach(current, node, start.relative(opposite), axis);
            }

            int last = run.last();
            if (!outlet[last]) {
                continue;
            }

            attach(current, node, storage.origin.relative(axis, last + 1), opposite);
        }

        for (GasTransferEdge edge : edges) {
            edge.bindDirectTankIntake();
        }
        return true;
    }

    boolean buildJunction(PipePageBinding binding) {
        BlockPos center = storage.origin;
        Run run = storage.run(0);
        if (run == null || !(level.getBlockState(center).getBlock() instanceof AirtightPipeBlock)) {
            return false;
        }

        LocalGasNode node = binding.bindJunction(run, this);
        LocalGasExchange current = binding.exchange;
        exchange = current;
        dirty = false;
        for (Direction face : Iterate.directions) {
            if (!PipePageConnections.isPipeFaceReady(level, center, face)) {
                continue;
            }

            attach(current, node, center.relative(face), face.getOpposite());
        }

        return true;
    }

    private void observeBoundary(BlockPos pos, BlockState state, boolean atStart) {
        BlockPos boundary = null;
        if (GasRouteDevice.isInlineDevice(state.getBlock())) {
            Direction intoPage = atStart ? storage.direction : storage.direction.getOpposite();
            if (ChunkPos.asLong(pos) != ChunkPos.asLong(pos.relative(intoPage))) {
                boundary = pos;
            }
        }

        if (atStart) {
            startStocklessBoundary = boundary;
            return;
        }

        endStocklessBoundary = boundary;
    }

    private void attachOpenFace(LocalGasExchange current, LocalGasNode segment, BlockPos cell, Direction face) {
        if (!PipePageConnections.isPipeFaceReady(level, cell, face)) {
            return;
        }

        OpenPipeAtmosphere boundary = OpenPipeAtmosphere.find(level, cell, face);
        if (boundary == null) {
            return;
        }

        GasBoundaryEdge edge = current.connectOpenAtmosphere(segment, boundary, () -> accessible() && PipePageConnections.isPipeFaceReady(level, cell, face));
        edge.observePipeEnd(new PipeEnd(cell, face));
        boundaryEdges.put(cell.relative(face), edge);
    }

    private void attach(LocalGasExchange current, LocalGasNode segment, BlockPos pos, Direction side) {
        if (!GasNetworkChunks.isLoaded(level, pos)) {
            return;
        }

        if (GasRouteDevice.isInlineDevice(level.getBlockState(pos).getBlock())) {
            return;
        }

        List<IndexedPort> ports = LocalStoragePorts.availablePorts(level, pos, side);
        if (ports.isEmpty()) {
            BlockPos cell = pos.relative(side);
            Direction face = side.getOpposite();
            attachOpenFace(current, segment, cell, face);
            BlockEntity entity = level.getBlockEntity(pos);
            if (entity instanceof AbstractAirtightTankBlockEntity || GasStorageOwner.find(entity) == null) {
                return;
            }

            SinkCapabilityWatch watch = new SinkCapabilityWatch(level, pos, rebindBoundary);
            boundaryWatches.add(watch);
            GasHandler handler = PressureSinkConnection.resolveHandler(level, pos, side);
            if (PressureSinkConnection.resolveBoundary(handler) == null || !watch.isCurrent()) {
                return;
            }

            PressureSinkConnection sink = new PressureSinkConnection(level, segment, cell, pos, side, null, watch);
            GasBoundaryEdge edge = current.connectBoundary(segment, ignored -> sink.sampleChanged(), (now, access, connected, quota) -> sink.transfer(now, access, connected, quota, null), () -> accessible() && PipePageConnections.isPipeFaceReady(level, cell, face));
            edge.bindTerminal(sink::terminal, false, 0);
            edge.admitFairPressureSink(sink);
            edge.observePipeEnd(new PipeEnd(cell, face));
            boundaryEdges.put(pos, edge);
            return;
        }

        for (IndexedPort indexed : ports) {
            attachStorage(current, segment, pos, side, indexed.port(), indexed.index(), indexed != ports.getFirst());
        }
    }

    private void attachStorage(LocalGasExchange current, LocalGasNode segment, BlockPos pos, Direction side, ResolvedStoragePort port, int slot, boolean sharedPipePort) {
        LocalGasNode node = LocalStoragePorts.bind(current, port);
        tanks.put(port.inventory().getCompartmentIdentity(), node);
        BlockPos pipeCell = pos.relative(side);
        BlockPos storagePos = port.storageOwner().getBlockPos();
        node.storagePosition = storagePos;
        node.ordinaryTank = port.storageOwner() instanceof AirtightTankBlockEntity;
        Recovery retain = (source, target, custody) -> UnresolvedGasCustody.retainTransfer(level, source == segment ? pipeCell : storagePos, target == segment ? pipeCell : storagePos, custody);
        GasTransferEdge edge = current.connectStorage(node, segment, () -> accessible() && port.matchesBinding(LocalStoragePorts.findPort(level, pos, side, slot)), () -> LocalStoragePorts.recordTransfer(port, portReceipts), sharedPipePort, retain);
        edge.observe(GasInflowContact.forEndpoints(level, segment, pipeCell, null));
        edge.observePipeEnds(null, new PipeEnd(pipeCell, side.getOpposite()));
        edges.add(edge);
    }

    private record PipeInlet(GasPressureTransferEndpoint inventory, GasPressureTransferEndpoint contact) {
    }
}
