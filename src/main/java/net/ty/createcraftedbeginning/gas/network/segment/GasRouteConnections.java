package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.ty.createcraftedbeginning.api.gas.handler.GasHandler;
import net.ty.createcraftedbeginning.api.gas.handler.GasStorageHandler;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import net.ty.createcraftedbeginning.content.airtights.airtightmeters.AbstractAirtightMeterBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightpump.AirtightPumpBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.pressureregulation.RegulatedOutlet;
import net.ty.createcraftedbeginning.gas.network.GasNetworkChunks;
import net.ty.createcraftedbeginning.gas.network.custody.UnresolvedGasCustody;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.Drive;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.FlowDirection;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.Recovery;
import net.ty.createcraftedbeginning.gas.network.segment.LocalStoragePorts.IndexedPort;
import net.ty.createcraftedbeginning.gas.network.segment.LocalStoragePorts.ResolvedStoragePort;
import net.ty.createcraftedbeginning.gas.network.segment.PipePageStorage.Run;
import net.ty.createcraftedbeginning.gas.network.segment.PipePressurePlan.OutletBudget;
import net.ty.createcraftedbeginning.gas.network.segment.PressureSinkConnection.SinkCapabilityWatch;
import net.ty.createcraftedbeginning.gas.network.segment.StraightPipeInflow.PipeEnd;
import net.ty.createcraftedbeginning.gas.network.segment.atmosphere.AtmosphericSink;
import net.ty.createcraftedbeginning.gas.network.segment.atmosphere.AtmosphericSource;
import net.ty.createcraftedbeginning.gas.network.segment.atmosphere.OutletPressureRelief;
import net.ty.createcraftedbeginning.gas.network.segment.ledger.PortReceipts;
import net.ty.createcraftedbeginning.gas.network.segment.routing.GasDevicePath;
import net.ty.createcraftedbeginning.gas.network.segment.routing.GasDeviceRoutes.EndpointAssembly;
import net.ty.createcraftedbeginning.gas.network.segment.routing.GasDeviceRoutes.RouteEnd;
import net.ty.createcraftedbeginning.gas.network.segment.routing.GasRouteDevice;
import net.ty.createcraftedbeginning.gas.storage.NetworkStorageSlots;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import static net.ty.createcraftedbeginning.gas.network.segment.BoundRoute.runBoth;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasRouteConnections implements EndpointAssembly {
    private static final int BOUNDARY_SAMPLES = 8;
    private static final int SAMPLE_INTERVAL = 8;
    private final ServerLevel level;
    private final PortReceipts portReceipts;
    private final PipePageIndex index;
    private final SegmentGasNetworkContext context;
    private final Set<PipePageRuntime> prepared;
    private final @Nullable Consumer<BlockPos> rebindBoundary;
    private final LinkedHashSet<GasBoundaryEdge> boundaries = new LinkedHashSet<>();

    GasRouteConnections(ServerLevel level, PortReceipts portReceipts, PipePageIndex index, SegmentGasNetworkContext context, Set<PipePageRuntime> prepared) {
        this(level, portReceipts, index, context, prepared, null);
    }

    GasRouteConnections(ServerLevel level, PortReceipts portReceipts, PipePageIndex index, SegmentGasNetworkContext context, Set<PipePageRuntime> prepared, @Nullable Consumer<BlockPos> rebindBoundary) {
        this.level = level;
        this.rebindBoundary = rebindBoundary;
        this.portReceipts = portReceipts;
        this.index = index;
        this.context = context;
        this.prepared = prepared;
    }

    @Override
    public void collectStorageDependencies(BlockPos pos, Set<BlockPos> dependencies) {
        LocalStoragePorts.collectDependencies(level, pos, dependencies);
    }

    @Override
    public BoundRoute bind(Direction axis, List<GasRouteDevice> devices, RouteEnd first, RouteEnd last, BooleanSupplier routeLive) {
        GasDevicePath path = new GasDevicePath(level, devices);
        PipePageRuntime firstPage = preparedPageAt(first.pos());
        PipePageRuntime lastPage = preparedPageAt(last.pos());
        PipePageBinding firstBinding = firstPage == null ? null : context.bindings.get(firstPage);
        PipePageBinding lastBinding = lastPage == null ? null : context.bindings.get(lastPage);
        LocalGasExchange exchange;
        if (firstBinding != null) {
            exchange = firstBinding.exchange;
        }
        else if (lastBinding != null) {
            exchange = lastBinding.exchange;
        }
        else {
            exchange = new LocalGasExchange(context.workQueue, context.topologyGuard);
        }

        BoundRoute bound = new BoundRoute(path.canLinkInventories(axis), context.topology, boundaries);
        try {
            List<Endpoint> left = bindEndpoints(bound, first, firstBinding == null ? null : firstPage, exchange);
            List<Endpoint> right = bindEndpoints(bound, last, lastBinding == null ? null : lastPage, exchange);
            if (path.hasCompatibleDriveDirections()) {
                boolean hasLeft = !left.isEmpty();
                boolean hasRight = !right.isEmpty();
                if (left.size() > 1 && right.size() > 1 && (left.getFirst().routedSlots || right.getFirst().routedSlots)) {
                    StorageBankRoute route = new StorageBankRoute(exchange, level, axis, path, left, right, routeLive);
                    route.attach();
                    bound.track(route, null);
                }
                else if (hasLeft && hasRight) {
                    LocalGasExchange peer = firstBinding != null && lastBinding != null && firstBinding != lastBinding ? lastBinding.exchange : null;
                    for (Endpoint a : left) {
                        for (Endpoint b : right) {
                            connectInventories(bound, axis, routeLive, exchange, path, a, b, peer);
                        }
                    }
                }
                else if (hasLeft) {
                    connectBoundary(bound, routeLive, exchange, path, left, last);
                }
                else if (hasRight) {
                    connectBoundary(bound, routeLive, exchange, path, right, first);
                }
            }

            connectRelief(bound, axis, routeLive, exchange, path, left, first.side());
            connectRelief(bound, axis, routeLive, exchange, path, right, last.side());
            bound.initializeControls(level, devices);
        }
        catch (RuntimeException | Error failure) {
            bound.rollback(failure);
            throw failure;
        }

        return bound;
    }

    @Override
    public void sampleBoundaries(long now) {
        if (now % SAMPLE_INTERVAL != 0) {
            return;
        }

        int count = Math.min(boundaries.size(), BOUNDARY_SAMPLES);
        for (int i = 0; i < count; i++) {
            GasBoundaryEdge edge = boundaries.removeFirst();
            boundaries.add(edge);
            edge.sampleAndWake(now);
        }
    }

    private @Nullable PipePageRuntime preparedPageAt(BlockPos pos) {
        PipePageRuntime domain = index.findPageAt(pos);
        if (domain == null || !prepared.contains(domain)) {
            return null;
        }

        return domain;
    }

    private List<Endpoint> bindEndpoints(BoundRoute bound, RouteEnd end, @Nullable PipePageRuntime domain, LocalGasExchange exchange) {
        BlockPos pos = end.pos();
        Direction contact = end.side().getOpposite();
        if (!GasNetworkChunks.isLoaded(level, pos)) {
            return List.of();
        }

        if (domain != null) {
            PipePageStorage storage = domain.storage;
            Run run = storage.run(storage.index(pos));
            if (run == null || !PipePageConnections.isPipeFaceReady(level, pos, contact)) {
                return List.of();
            }

            boolean junction = storage.junction();
            LocalGasNode node = junction ? exchange.bindJunction(run) : exchange.bindSegment(run);
            PipeEnd pipeEnd = junction ? null : new PipeEnd(pos, contact);
            return List.of(new Endpoint(node, pos, pos, pipeEnd, () -> prepared.contains(domain) && domain.accessible() && PipePageConnections.isPipeFaceReady(level, pos, contact), () -> {}, false));
        }

        List<Endpoint> endpoints = new ArrayList<>();
        for (IndexedPort indexed : LocalStoragePorts.availablePorts(level, pos, contact)) {
            int tank = indexed.index();
            ResolvedStoragePort port = indexed.port();
            GasPressureCompartment inventory = port.inventory();
            LocalGasNode node = exchange.bindRoutePort(inventory, port.access());
            BlockPos storagePos = port.storageOwner().getBlockPos();
            node.storagePosition = storagePos;
            BooleanSupplier available = () -> port.matchesBinding(LocalStoragePorts.findPort(level, pos, contact, tank));
            Endpoint endpoint = new Endpoint(node, pos, storagePos, null, available, () -> LocalStoragePorts.recordTransfer(port, portReceipts), port.handler() instanceof NetworkStorageSlots);
            endpoints.add(endpoint);
            bound.trackStorage(exchange, node, available);
        }

        return endpoints;
    }

    private void connectInventories(BoundRoute bound, Direction axis, BooleanSupplier routeLive, LocalGasExchange exchange, GasDevicePath path, Endpoint first, Endpoint last, @Nullable LocalGasExchange peer) {
        if (first.node.inventory.getCompartmentIdentity() == last.node.inventory.getCompartmentIdentity()) {
            return;
        }

        Direction driveOutput = path.driveOutput();
        Direction flow = driveOutput == null ? axis : driveOutput;
        Direction reverseFlow = flow.getOpposite();
        Endpoint left = flow == axis ? first : last;
        Endpoint right = left == first ? last : first;
        BooleanSupplier available = () -> path.wasAvailableAtBind() && left.available.getAsBoolean() && right.available.getAsBoolean();
        Drive drive = driveOutput == null ? null : (now, source, target, connection, retain, confirmDelivery) -> path.transferToInventory(now, source.access(), target.inletAt(right.pipeEnd), Long.MAX_VALUE, flow, connection, retain, confirmDelivery);
        Recovery retain = (source, target, custody) -> UnresolvedGasCustody.retainTransfer(level, source == left.node ? left.pos : right.pos, target == left.node ? left.pos : right.pos, custody);
        List<GasRouteDevice> devices = path.devices();
        GasTransferEdge edge = exchange.connectRoute(left.node, right.node, available, () -> runBoth(left.commit, right.commit), drive, (source, gas) -> path.accepts(devices, source == left.node ? flow : reverseFlow, gas), retain, routeLive);
        edge.bindDevicePath(path);

        if (devices.size() == 1 && devices.getFirst().entity() instanceof AirtightPumpBlockEntity pump) {
            edge.setPumpStage(new PipePumpStage(level, edge, pump, flow, left.node, right.node, left.pos, right.pos, path));
        }

        if (drive != null) {
            edge.admitAtmosphericDrive((now, sample, gas) -> path.drawsAtmosphere(now, flow, sample, gas, right.node.access()));
        }
        else if (devices.stream().allMatch(device -> device.entity().getBlockState().getBlock() instanceof AbstractAirtightMeterBlock<?>)) {
            edge.allowFairPipeLink();
        }

        bound.track(edge, peer);
        GasInflowContact ports = GasInflowContact.forEndpoints(level, left.node, left.pos, right.pos);
        edge.observe((now, target, gas, confirmedGu) -> runBoth(() -> ports.record(now, target, gas, confirmedGu), () -> path.recordConfirmedFlow(devices, now, gas, confirmedGu)));
        edge.observePipeEnds(left.pipeEnd, right.pipeEnd);
    }

    private void connectBoundary(BoundRoute bound, BooleanSupplier routeLive, LocalGasExchange exchange, GasDevicePath path, List<Endpoint> endpoints, RouteEnd end) {
        BlockPos pos = end.pos();
        if (!GasNetworkChunks.isLoaded(level, pos)) {
            return;
        }

        Direction side = end.side();
        Direction sinkFace = side.getOpposite();
        SinkCapabilityWatch watch = level.getBlockEntity(pos) == null ? null : bound.watchBoundary(level, pos, routeLive, rebindBoundary);
        GasHandler handler = PressureSinkConnection.resolveHandler(level, pos, sinkFace);
        if (watch == null && handler != null) {
            watch = bound.watchBoundary(level, pos, routeLive, rebindBoundary);
        }

        if (handler instanceof GasStorageHandler || watch != null && !watch.isCurrent()) {
            return;
        }

        if (watch != null && PressureSinkConnection.resolveBoundary(handler) != null) {
            connectPressureSink(bound, routeLive, exchange, path, endpoints, end, sinkFace, watch);
            return;
        }

        GasRouteAtmosphere atmosphere = new GasRouteAtmosphere(level, end.device(), side, path);
        if (atmosphere.isMouthUnavailable()) {
            return;
        }

        for (Endpoint port : endpoints) {
            GasBoundaryEdge edge = atmosphere.bindBoundary(exchange, port.node, port.pos, routeLive, port.available, port.commit);
            edge.observePipeEnd(port.pipeEnd);
            bound.track(edge, null);
        }
    }

    private void connectPressureSink(BoundRoute bound, BooleanSupplier routeLive, LocalGasExchange exchange, GasDevicePath path, List<Endpoint> endpoints, RouteEnd end, Direction sinkFace, SinkCapabilityWatch watch) {
        Direction driveOutput = path.driveOutput();
        if (!watch.isCurrent() || driveOutput != null && driveOutput != end.side()) {
            return;
        }

        for (Endpoint port : endpoints) {
            PressureSinkConnection sink = new PressureSinkConnection(level, port.node, port.pos, end.pos(), sinkFace, path, watch);
            GasBoundaryEdge edge = exchange.connectRouteBoundary(port.node, ignored -> sink.sampleChanged(), (now, access, current, quota) -> sink.transfer(now, access, current, quota, (gas, amount) -> runBoth(port.commit, () -> path.recordConfirmedFlow(path.devices(), now, gas, amount))), () -> routeLive.getAsBoolean() && path.wasAvailableAtBind() && port.available.getAsBoolean() && routeLive.getAsBoolean(), routeLive);
            edge.bindTerminal(sink::terminal, false, path.devices().size());
            if (driveOutput == null) {
                edge.admitFairPressureSink(sink);
            }
            else {
                edge.admitAtmosphericOutlet((now, sample, gas) -> sink.drawsAtmosphere(now, sample, gas, AtmosphericSource.at(sample, sample.pressurePa())));
            }

            edge.observePipeEnd(port.pipeEnd);
            bound.track(edge, null);
        }
    }

    private void connectRelief(BoundRoute bound, Direction axis, BooleanSupplier routeLive, LocalGasExchange exchange, GasDevicePath path, List<Endpoint> endpoints, Direction side) {
        if (endpoints.isEmpty()) {
            return;
        }

        List<GasRouteDevice> devices = path.devices();
        List<GasRouteDevice> ordered = side == axis ? devices.reversed() : devices;
        List<GasRouteDevice> outlet = new ArrayList<>();
        for (GasRouteDevice device : ordered) {
            outlet.add(device);
            Direction out = device.pressureStageOutput();
            if (out == null) {
                continue;
            }

            if (out != side || !(device.entity() instanceof RegulatedOutlet regulator)) {
                return;
            }

            boolean availableAtBind = path.areContactsAvailable(outlet);
            for (Endpoint port : endpoints) {
                OutletPressureRelief relief = new OutletPressureRelief(level, regulator, out);
                GasBoundaryEdge edge = exchange.connectBoundary(port.node, ignored -> relief.sampleChanged(), (now, access, current, quota) -> relief.relieve(now, access, port.pos, Long.MAX_VALUE, gas -> path.accepts(outlet, side.getOpposite(), gas) && current.getAsBoolean(), (gas, confirmedGu) -> runBoth(() -> quota.record(FlowDirection.OUT, gas, confirmedGu), () -> runBoth(port.commit, () -> path.recordConfirmedFlow(outlet, now, gas, confirmedGu))), quota::retryNextTick), () -> availableAtBind && routeLive.getAsBoolean() && port.available.getAsBoolean() && routeLive.getAsBoolean(), true);
                edge.bindTerminal((now, gas) -> {
                    if (gas == null || !path.areContactsAvailable(outlet) || !path.accepts(outlet, side.getOpposite(), gas)) {
                        return null;
                    }

                    long floor = relief.readReliefFloorPa();
                    if (floor < 0) {
                        return null;
                    }

                    long rated = regulator.getFlowRateLimit();
                    long remaining = regulator.remainingFlow(now);
                    OutletBudget budget = new OutletBudget(pressure -> rated, rated - remaining);
                    BooleanSupplier current = () -> relief.readReliefFloorPa() == floor && regulator.getFlowRateLimit() == rated && regulator.remainingFlow(now) == remaining && path.areContactsAvailable(outlet) && path.accepts(outlet, side.getOpposite(), gas);
                    return new PipeTerminal(AtmosphericSink.at(floor), null, current, budget, (sent, amount, pressure) -> relief.settleRelief(now, sent, pressure, amount, (moved, count) -> path.recordConfirmedFlow(outlet, now, moved, count)), device.pos(), null);
                }, false, outlet.size() + 1);
                edge.observePipeEnd(port.pipeEnd);
                bound.track(edge, null);
            }

            return;
        }
    }

    record Endpoint(LocalGasNode node, BlockPos pos, BlockPos storagePos, @Nullable PipeEnd pipeEnd, BooleanSupplier available, Runnable commit, boolean routedSlots) {
    }
}
