package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.atmosphere.AtmosphereState;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.GasUnits;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment.PressureModel;
import net.ty.createcraftedbeginning.gas.network.segment.ActiveGasNetworks.EdgeMembership;
import net.ty.createcraftedbeginning.gas.network.segment.ActiveGasNetworks.ReadyBatch;
import net.ty.createcraftedbeginning.gas.network.segment.DimensionGasWorkQueue.ServiceUsage;
import net.ty.createcraftedbeginning.gas.network.segment.PipeFairnessFrontier.Region;
import net.ty.createcraftedbeginning.gas.network.segment.PipePageStorage.Run;
import net.ty.createcraftedbeginning.gas.network.segment.StraightPipeSpans.Span;
import net.ty.createcraftedbeginning.gas.network.segment.routing.GasDevicePath.InventoryConnection;
import net.ty.createcraftedbeginning.gas.network.segment.scheduling.PipeTopologyForest;
import net.ty.createcraftedbeginning.gas.network.segment.scheduling.PipeTopologyForest.TopologyNode;
import net.ty.createcraftedbeginning.gas.storage.GasTank;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferEndpoint;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService.TransferCustody;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.LongPredicate;
import java.util.function.ObjLongConsumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class LocalGasExchange {
    static final long LITERS_PER_PIPE = GasUnits.LITERS_PER_PIPE;
    static final long HALF_PIPE_LITERS = LITERS_PER_PIPE / 2;
    private static final int STRAIGHT_PORTS = 2;
    private final Map<GasPressureCompartment, LocalGasNode> nodes = new IdentityHashMap<>();
    private final Map<LocalGasNode, List<ScheduledEdge>> neighbors = new WeakHashMap<>();
    private final @Nullable PipeSpanTopologyGuard topologyGuard;
    private final DimensionGasWorkQueue workQueue;
    private final TopologyNode topologyNode = PipeTopologyForest.createNode();

    LocalGasExchange(DimensionGasWorkQueue workQueue, @Nullable PipeSpanTopologyGuard topologyGuard) {
        this.topologyGuard = topologyGuard;
        this.workQueue = workQueue;
    }

    static void wake(List<ScheduledEdge> edges) {
        for (ScheduledEdge edge : edges) {
            edge.workQueue().offer(edge, false);
        }
    }

    static int portsUsed(List<ScheduledEdge> edges, LocalGasNode node) {
        int count = 0;
        for (ScheduledEdge edge : edges) {
            count += edge.holdsPort(node) ? 1 : 0;
        }

        return count;
    }

    ServiceUsage tick(long now) {
        return workQueue.tick(now);
    }

    TopologyNode topologyNode() {
        return topologyNode;
    }

    LocalGasNode bindSegment(Run run) {
        return bindRun(run, STRAIGHT_PORTS);
    }

    LocalGasNode bindJunction(Run run) {
        return bindRun(run, 6);
    }

    LocalGasNode bindPort(GasPressureCompartment tank, GasPressureCompartment access, int maxPorts) {
        LocalGasNode node = nodes.computeIfAbsent(tank, ignored -> new LocalGasNode(tank, access, maxPorts));
        neighbors.computeIfAbsent(node, ignored -> new ArrayList<>());
        return node;
    }

    LocalGasNode bindRoutePort(GasPressureCompartment tank, GasPressureCompartment access) {
        return bindNode(new LocalGasNode(tank, access, 1));
    }

    LocalGasNode bindNode(LocalGasNode node) {
        neighbors.put(node, node.edges);
        return node;
    }

    GasTransferEdge connectContact(LocalGasNode left, LocalGasNode right, BooleanSupplier available, Recovery recovery, Consumer<GasTransferEdge> register) {
        GasTransferEdge edge = connectLocal(left, right, available, () -> {}, null, null, false, recovery, null, register);
        edge.allowFairPipeLink();
        return edge;
    }

    GasTransferEdge connectSeam(LocalGasNode left, LocalGasNode right, BooleanSupplier available, StraightPipeSpans spans, @Nullable Recovery recovery, Consumer<GasTransferEdge> register) {
        return connectLocal(left, right, available, () -> {}, null, null, false, recovery, spans, register);
    }

    GasTransferEdge connectStorage(LocalGasNode storage, LocalGasNode pipe, BooleanSupplier available, Runnable receipt, boolean sharedPipePort, Recovery recovery) {
        return connectLocal(storage, pipe, available, receipt, null, null, sharedPipePort, recovery, null, null);
    }

    GasTransferEdge connectRoute(LocalGasNode left, LocalGasNode right, BooleanSupplier available, Runnable receipt, @Nullable Drive drive, @Nullable BiPredicate<LocalGasNode, GasStack> gate, Recovery recovery, BooleanSupplier routeLive) {
        return addEdge(left, right, available, receipt, drive, gate, recovery, false, routeLive, null);
    }

    GasBoundaryEdge connectBoundary(LocalGasNode target, LongPredicate shouldWake, BoundaryTransfer transfer, BooleanSupplier available) {
        return connectBoundary(target, shouldWake, transfer, available, false);
    }

    GasBoundaryEdge connectBoundary(LocalGasNode target, LongPredicate shouldWake, BoundaryTransfer transfer, BooleanSupplier available, boolean auxiliary) {
        return addBoundaryEdge(target, shouldWake, transfer, available, auxiliary, null);
    }

    GasBoundaryEdge connectOpenAtmosphere(LocalGasNode target, OpenPipeAtmosphere atmosphere, BooleanSupplier available) {
        GasBoundaryEdge edge = addBoundaryEdge(target, ignored -> atmosphere.sampleChanged(), atmosphere::exchange, available, false, null);
        edge.admitAtmosphericMouth(atmosphere);
        return edge;
    }

    GasBoundaryEdge connectRouteBoundary(LocalGasNode target, LongPredicate shouldWake, BoundaryTransfer transfer, BooleanSupplier available, BooleanSupplier routeLive) {
        return addBoundaryEdge(target, shouldWake, transfer, available, false, routeLive);
    }

    void inventoryChanged(LocalGasNode node) {
        List<ScheduledEdge> edges = neighbors.get(node);
        if (edges == null) {
            throw new IllegalArgumentException("The changed inventory is outside this gas network.");
        }

        workQueue.inventoryChanged(node);

        StraightPipeSpans spans = node.spans;
        if (spans != null) {
            Span span = spans.requireSpan(node);
            wake(span.first().edges);
            wake(span.last().edges);
            return;
        }

        if (node.inventory.getPressureModel() == PressureModel.FIXED) {
            for (ScheduledEdge edge : edges) {
                edge.switchVersion++;
            }
        }

        wake(edges);
    }

    void clearBindings() {
        nodes.clear();
    }

    boolean hasWork() {
        return workQueue.hasWork();
    }

    GasTransferEdge connectLocal(LocalGasNode left, LocalGasNode right, BooleanSupplier available, Runnable receipt, @Nullable Drive drive, @Nullable BiPredicate<LocalGasNode, GasStack> gate, boolean sharedRightPort, @Nullable Recovery recovery, @Nullable StraightPipeSpans seamSpans, @Nullable Consumer<GasTransferEdge> register) {
        List<ScheduledEdge> leftEdges = neighbors.get(left);
        List<ScheduledEdge> rightEdges = neighbors.get(right);
        if (left == right || leftEdges == null || rightEdges == null) {
            throw new IllegalArgumentException("Connect two distinct inventories in this gas network.");
        }

        for (ScheduledEdge scheduled : leftEdges) {
            if (scheduled instanceof GasTransferEdge edge && edge.other(left) == right) {
                return edge;
            }
        }

        if (portsUsed(leftEdges, left) >= left.maxPorts || !sharedRightPort && portsUsed(rightEdges, right) >= right.maxPorts) {
            throw new IllegalStateException("Gas inventory has no free local port.");
        }

        if (recovery == null && seamSpans == null) {
            throw new IllegalStateException("A non-route gas edge requires a local recovery handler.");
        }

        GasTransferEdge edge = addEdge(left, right, available, receipt, drive, gate, recovery, sharedRightPort, null, seamSpans);
        if (register != null) {
            register.accept(edge);
        }

        return edge;
    }

    private LocalGasNode bindRun(Run run, int maxPorts) {
        if (topologyGuard == null) {
            GasTank tank = run.tank();
            return bindPort(tank, tank, maxPorts);
        }

        return bindNode(run.node(maxPorts));
    }

    private GasBoundaryEdge addBoundaryEdge(LocalGasNode target, LongPredicate shouldWake, BoundaryTransfer transfer, BooleanSupplier available, boolean auxiliary, @Nullable BooleanSupplier routeLive) {
        List<ScheduledEdge> edges = neighbors.get(target);
        if (!auxiliary && portsUsed(edges, target) >= target.maxPorts) {
            throw new IllegalStateException("Gas inventory has no free boundary port.");
        }

        GasBoundaryEdge edge = new GasBoundaryEdge(this, target, shouldWake, transfer, available, auxiliary, routeLive);
        workQueue.topologyChanged(target);
        edges.add(edge);
        workQueue.attach(edge, target, null);
        workQueue.offer(edge, false);
        return edge;
    }

    private GasTransferEdge addEdge(LocalGasNode left, LocalGasNode right, BooleanSupplier available, Runnable receipt, @Nullable Drive drive, @Nullable BiPredicate<LocalGasNode, GasStack> gate, @Nullable Recovery recovery, boolean sharedRightPort, @Nullable BooleanSupplier routeLive, @Nullable StraightPipeSpans seamSpans) {
        GasTransferEdge edge = new GasTransferEdge(this, left, right, available, receipt, drive, gate, recovery, sharedRightPort, routeLive, seamSpans);
        edge.fairnessTopologyChanged();
        neighbors.get(left).add(edge);
        neighbors.get(right).add(edge);
        workQueue.attach(edge, left, right);
        workQueue.offer(edge, false);
        return edge;
    }

    @FunctionalInterface
    interface Drive {
        void transfer(long now, LocalGasNode source, LocalGasNode target, InventoryConnection connection, Consumer<TransferCustody> retain, ObjLongConsumer<GasStack> confirmDelivery);
    }

    @FunctionalInterface
    interface FlowObservation {
        void record(long now, LocalGasNode target, GasStack gas, long confirmedGu);
    }

    @FunctionalInterface
    interface Recovery {
        void retain(LocalGasNode source, LocalGasNode target, TransferCustody custody);
    }

    abstract static class ScheduledEdge {
        private final LocalGasExchange owner;
        private final @Nullable BooleanSupplier routeLive;
        @Nullable EdgeMembership membership;
        @Nullable ReadyBatch readyBatch;
        long queueSequence;
        boolean queuedRetry;
        long blockedThrough = Long.MIN_VALUE;
        long sharedFlowTick = Long.MIN_VALUE;
        long deliveryTick = Long.MIN_VALUE;
        @Nullable LocalGasNode deliveredTo;
        private boolean registered = true;
        private boolean connected = true;
        private boolean enabled = true;
        private long switchVersion;

        ScheduledEdge(LocalGasExchange owner, @Nullable BooleanSupplier routeLive) {
            this.owner = owner;
            this.routeLive = routeLive;
        }

        static Throwable retainFailure(@Nullable Throwable primary, Throwable failure) {
            if (primary == null) {
                return failure;
            }

            suppressFailure(primary, failure);
            return primary;
        }

        static void suppressFailure(Throwable primary, Throwable failure) {
            if (primary == failure) {
                return;
            }

            primary.addSuppressed(failure);
        }

        static void throwIfFailed(@Nullable Throwable failure) {
            if (failure instanceof RuntimeException exception) {
                throw exception;
            }

            if (failure instanceof Error error) {
                throw error;
            }
        }

        public final void setRegistered(boolean registered) {
            if (this.registered == registered) {
                return;
            }

            fairnessTopologyChanged();
            this.registered = registered;
            switchVersion++;
            if (!registered) {
                owner.workQueue.withdraw(this);
                return;
            }

            owner.workQueue.offer(this, false);
        }

        final LocalGasExchange owner() {
            return owner;
        }

        final DimensionGasWorkQueue workQueue() {
            return owner.workQueue;
        }

        final void removeFromNeighbors(LocalGasNode node) {
            owner.neighbors.get(node).remove(this);
        }

        boolean holdsPort(LocalGasNode node) {
            return routeLive == null;
        }

        void setEnabled(boolean open) {
            if (enabled == open) {
                return;
            }

            fairnessTopologyChanged();
            enabled = open;
            switchVersion++;
            if (open) {
                owner.workQueue.offer(this, false);
                return;
            }

            owner.workQueue.withdraw(this);
        }

        void controlChanged(boolean open) {
            if (enabled != open) {
                setEnabled(open);
                return;
            }

            switchVersion++;
            owner.workQueue.offer(this, false);
        }

        void schedulingConnectionChanged(boolean open) {
            owner.workQueue.setConnected(this, open);
            controlChanged(open);
        }

        void disconnect() {
            fairnessTopologyChanged();
            connected = false;
            owner.workQueue.detach(this);
        }

        long version() {
            return switchVersion;
        }

        boolean current(long version) {
            PipeSpanTopologyGuard guard = owner.topologyGuard;
            return isSchedulable() && version == switchVersion && (guard == null || guard.hasNoDeferredChanges());
        }

        final boolean isRouteLive() {
            return routeLive == null || routeLive.getAsBoolean();
        }

        final void retryAfter(long tick) {
            blockedThrough = tick;
            owner.workQueue.offer(this, true);
        }

        void fairnessTopologyChanged() {
        }

        @Nullable LocalGasNode fairPeer(LocalGasNode pipe) {
            return null;
        }

        boolean isFairOutlet(LocalGasNode pipe) {
            return false;
        }

        @Nullable Object fairDemand(Region region, LocalGasNode pipe, GasStack gas) {
            return null;
        }

        boolean drawsAtmosphere(long now, LocalGasNode from, AtmosphereState sample, GasStack gas, GasPressureTransferEndpoint source) {
            return false;
        }

        abstract void validateRetryBindings();

        abstract void exchange(long now);

        final boolean isSchedulable() {
            return connected && registered && enabled;
        }

        final class ExchangeAttempt {
            private @Nullable PipePageRuntime sourcePage;
            private @Nullable PipePageRuntime targetPage;
            private @Nullable PipePageRuntime middlePage;
            private @Nullable PipeSpanTopologyGuard heldTopologyGuard;
            private @Nullable Set<PipePageRuntime> routePages;

            private static @Nullable Throwable endService(@Nullable PipePageRuntime page, @Nullable Throwable exchangeFailure, @Nullable Throwable cleanupFailure) {
                if (page == null) {
                    return cleanupFailure;
                }

                try {
                    page.endService();
                    return cleanupFailure;
                }
                catch (RuntimeException | Error failure) {
                    if (failure == exchangeFailure) {
                        return cleanupFailure;
                    }

                    return retainFailure(cleanupFailure, failure);
                }
            }

            void finish(@Nullable Throwable exchangeFailure) {
                Throwable cleanupFailure = endService(sourcePage, exchangeFailure, null);
                cleanupFailure = endService(targetPage, exchangeFailure, cleanupFailure);
                cleanupFailure = endService(middlePage, exchangeFailure, cleanupFailure);

                if (routePages != null) {
                    for (PipePageRuntime page : routePages) {
                        cleanupFailure = endService(page, exchangeFailure, cleanupFailure);
                    }
                }

                PipeSpanTopologyGuard guard = heldTopologyGuard;
                if (guard != null) {
                    Throwable replayFailure = guard.releaseSpansAndReplay(exchangeFailure, cleanupFailure);
                    if (replayFailure != null) {
                        cleanupFailure = retainFailure(cleanupFailure, replayFailure);
                    }
                }

                if (cleanupFailure == null) {
                    return;
                }

                if (exchangeFailure == null) {
                    throwIfFailed(cleanupFailure);
                    return;
                }

                suppressFailure(exchangeFailure, cleanupFailure);
            }

            void holdRoute(Set<PipePageRuntime> pages) {
                PipeSpanTopologyGuard guard = owner.topologyGuard;
                if (guard != null) {
                    guard.protectRoute(pages);
                    heldTopologyGuard = guard;
                }

                routePages = pages;
                for (PipePageRuntime page : pages) {
                    page.beginService();
                }
            }

            void holdPages(LocalGasNode source, @Nullable LocalGasNode target) {
                holdPages(source, target, null);
            }

            void holdPages(LocalGasNode source, @Nullable LocalGasNode target, @Nullable LocalGasNode middle) {
                if (source.spans != null || target != null && target.spans != null || middle != null && middle.spans != null) {
                    PipeSpanTopologyGuard guard = Objects.requireNonNull(owner.topologyGuard, "An exchange using a shared pipe span requires a topology guard.");
                    guard.protectSpans(source, target, middle);
                    heldTopologyGuard = guard;
                }

                PipePageRuntime sourceOwner = source.owner;
                if (sourceOwner != null) {
                    sourceOwner.beginService();
                    sourcePage = sourceOwner;
                }

                PipePageRuntime targetOwner = target == null ? null : target.owner;
                PipePageRuntime middleOwner = middle == null ? null : middle.owner;
                if (middleOwner != null && middleOwner != sourceOwner && middleOwner != targetOwner) {
                    middleOwner.beginService();
                    middlePage = middleOwner;
                }
                if (targetOwner == null || targetOwner == sourceOwner) {
                    return;
                }

                targetOwner.beginService();
                targetPage = targetOwner;
            }
        }
    }

    enum FlowDirection {
        IN, OUT
    }

    @FunctionalInterface
    interface AtmosphericOutletDemand {
        boolean draws(long now, AtmosphereState sample, GasStack gas);
    }

    @FunctionalInterface
    interface BoundaryTransfer {
        void exchange(long now, GasPressureTransferEndpoint inventory, BooleanSupplier connected, BoundaryQuota quota);
    }

    interface BoundaryQuota {
        boolean allowsAtmosphericIntake(AtmosphereState sample);

        void record(FlowDirection direction, GasStack gas, long amount);

        void retryNextTick();

        default GasPressureTransferEndpoint atmosphericPort(GasPressureTransferEndpoint local, boolean intake, GasStack gas) {
            return local;
        }

        default long admitOutput(Object identity, GasStack gas, long possible, boolean receiverLimited) {
            return possible;
        }

        default boolean balancesOutput() {
            return false;
        }

        default void rejectOutput(Object identity, GasStack gas) {
        }
    }
}
