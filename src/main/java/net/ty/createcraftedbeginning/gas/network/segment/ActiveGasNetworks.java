package net.ty.createcraftedbeginning.gas.network.segment;

import it.unimi.dsi.fastutil.objects.Reference2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap.Entry;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMaps;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.gas.network.segment.DimensionGasWorkQueue.ServiceUsage;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.ScheduledEdge;
import net.ty.createcraftedbeginning.gas.network.segment.scheduling.PipeTopologyForest;
import net.ty.createcraftedbeginning.gas.network.segment.scheduling.PipeTopologyForest.EdgeRegistration;
import net.ty.createcraftedbeginning.gas.network.segment.scheduling.PipeTopologyForest.TopologyNode;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.function.IntSupplier;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class ActiveGasNetworks {
    private static final int TOPOLOGY_STEPS = 64;
    private static final int OWNERSHIP_RETRIES = 64;
    private static final int MIN_RETAINED_BATCHES = 16;
    private static final int MAX_IDLE_BATCHES = 128;
    private final PipeTopologyForest topology = new PipeTopologyForest(true);
    private final Map<Object, Vertex> vertices = new IdentityHashMap<>();
    private Reference2ObjectLinkedOpenHashMap<TopologyNode, ReadyBatch> staged = new Reference2ObjectLinkedOpenHashMap<>();
    private @Nullable Reference2ObjectLinkedOpenHashMap<TopologyNode, ReadyBatch> spareNetworks;
    private final LinkedHashMap<TopologyNode, ReadyBatch> unresolved = new LinkedHashMap<>();
    private long sequence;

    private static int retentionTarget(int current, int pending) {
        return Math.max(Math.clamp(current, MIN_RETAINED_BATCHES, MAX_IDLE_BATCHES), pending * 2);
    }

    void attach(ScheduledEdge edge, LocalGasNode first, @Nullable LocalGasNode second) {
        Vertex from = retain(first);
        Vertex to = second == null ? null : retain(second);
        edge.membership = new EdgeMembership(from, to);
        setConnected(edge, true);
    }

    void setConnected(ScheduledEdge edge, boolean connected) {
        EdgeMembership membership = edge.membership;
        if (membership == null || membership.connected == connected) {
            return;
        }

        membership.connected = connected;
        if (!connected) {
            withdraw(edge);
        }

        Vertex to = membership.to;
        Vertex from = membership.from;
        if (to == null || from == to) {
            return;
        }

        if (!connected) {
            topology.unregisterEdge(from.node, to.node, membership);
            return;
        }

        topology.registerEdge(from.node, to.node, membership);
    }

    void detach(ScheduledEdge edge) {
        EdgeMembership membership = edge.membership;
        if (membership == null) {
            return;
        }

        setConnected(edge, false);
        edge.membership = null;
        release(membership.from);
        Vertex to = membership.to;
        if (to == null) {
            return;
        }

        release(to);
    }

    void offer(ScheduledEdge edge, boolean retry) {
        EdgeMembership membership = edge.membership;
        if (membership == null || !membership.connected || !edge.isSchedulable()) {
            return;
        }

        ReadyBatch current = edge.readyBatch;
        if (current != null) {
            edge.queuedRetry |= retry;
            return;
        }

        TopologyNode anchor = membership.from.node;
        ReadyBatch batch = unresolved.get(anchor);
        if (batch == null) {
            batch = staged.computeIfAbsent(anchor, ReadyBatch::new);
        }

        batch.add(edge);
        edge.queueSequence = ++sequence;
        edge.queuedRetry = retry;
    }

    void withdraw(ScheduledEdge edge) {
        ReadyBatch batch = edge.readyBatch;
        if (batch == null) {
            return;
        }

        batch.remove(edge);
        if (batch.first != null) {
            return;
        }

        TopologyNode anchor = batch.anchor;
        if (!staged.remove(anchor, batch)) {
            unresolved.remove(anchor, batch);
            return;
        }

        Reference2ObjectLinkedOpenHashMap<TopologyNode, ReadyBatch> networks = spareNetworks;
        if (networks == null || !staged.isEmpty()) {
            return;
        }

        networks.trim(MAX_IDLE_BATCHES);
    }

    boolean hasWork() {
        return !staged.isEmpty() || !unresolved.isEmpty();
    }

    ServiceUsage advance(long now, IntSupplier prepareFairness) {
        long fence = sequence;
        int checks = prepareFairness.getAsInt();
        topology.advance(TOPOLOGY_STEPS);
        if (!hasWork()) {
            return new ServiceUsage(0, checks);
        }

        Reference2ObjectLinkedOpenHashMap<TopologyNode, ReadyBatch> networks = spareNetworks;
        spareNetworks = null;
        if (networks == null) {
            networks = new Reference2ObjectLinkedOpenHashMap<>();
        }

        int retries = Math.min(unresolved.size(), OWNERSHIP_RETRIES);
        for (int i = 0; i < retries; i++) {
            ReadyBatch batch = unresolved.pollFirstEntry().getValue();
            classify(batch, networks);
        }

        for (ReadyBatch batch : staged.values()) {
            classify(batch, networks);
        }

        int incoming = staged.size();
        staged.clear();
        try {
            return dispatch(now, fence, checks, networks);
        }
        catch (RuntimeException | Error failure) {
            restoreReady(networks);
            throw failure;
        }
        finally {
            int pending = staged.size();
            int groups = networks.size();
            networks.clear();
            networks.trim(retentionTarget(groups, Math.min(pending, groups)));
            staged.trim(retentionTarget(incoming, pending));
            spareNetworks = networks;
        }
    }

    private ServiceUsage dispatch(long now, long fence, int checks, Reference2ObjectLinkedOpenHashMap<TopologyNode, ReadyBatch> networks) {
        int attempts = 0;
        long revision = topology.revision();
        for (Entry<TopologyNode, ReadyBatch> network : Reference2ObjectMaps.fastIterable(networks)) {
            TopologyNode component = network.getKey();
            ReadyBatch first = network.getValue();
            for (ReadyBatch batch = first; batch != null; batch = batch.detachNext()) {
                if (batch != first) {
                    network.setValue(batch);
                }

                TopologyNode anchor = batch.anchor;
                long verifiedRevision = revision;
                for (ScheduledEdge edge = batch.first; edge != null; edge = batch.first) {
                    long currentRevision = topology.revision();
                    if (currentRevision != verifiedRevision) {
                        if (topology.resolvedComponent(anchor) != component) {
                            batch.append(staged.remove(anchor));
                            defer(batch);
                            break;
                        }

                        verifiedRevision = currentRevision;
                    }

                    if (edge.queueSequence > fence) {
                        batch.remove(edge);
                        staged.computeIfAbsent(anchor, ReadyBatch::new).add(edge);
                        continue;
                    }

                    checks++;
                    boolean valid = edge.isSchedulable() && edge.isRouteLive();
                    boolean retry = valid && edge.queuedRetry;
                    if (retry) {
                        edge.validateRetryBindings();
                    }

                    boolean waitForAllowance = retry && now <= edge.blockedThrough;
                    if (edge.readyBatch != batch) {
                        continue;
                    }

                    batch.remove(edge);
                    if (!valid) {
                        continue;
                    }

                    if (waitForAllowance) {
                        offer(edge, true);
                        continue;
                    }

                    attempts++;
                    edge.exchange(now);
                    if (edge.sharedFlowTick != now) {
                        continue;
                    }

                    offer(edge, false);
                }
            }
        }

        return new ServiceUsage(attempts, checks);
    }

    private void restoreReady(Map<TopologyNode, ReadyBatch> networks) {
        Reference2ObjectLinkedOpenHashMap<TopologyNode, ReadyBatch> restored = new Reference2ObjectLinkedOpenHashMap<>();
        for (ReadyBatch first : networks.values()) {
            for (ReadyBatch batch = first; batch != null; batch = batch.detachNext()) {
                TopologyNode anchor = batch.anchor;
                if (batch.first == null || unresolved.get(anchor) == batch) {
                    continue;
                }

                ReadyBatch later = staged.remove(anchor);
                batch.append(later);
                restored.put(anchor, batch);
            }
        }

        restored.putAll(staged);
        staged = restored;
    }

    private Vertex retain(LocalGasNode node) {
        Object identity = node.inventory.getCompartmentIdentity();
        Vertex vertex = vertices.computeIfAbsent(identity, Vertex::new);
        vertex.uses++;
        return vertex;
    }

    private void release(Vertex vertex) {
        if (--vertex.uses != 0) {
            return;
        }

        vertices.remove(vertex.identity, vertex);
    }

    private void classify(ReadyBatch batch, Map<TopologyNode, ReadyBatch> networks) {
        TopologyNode component = topology.resolvedComponent(batch.anchor);
        if (component == null) {
            defer(batch);
            return;
        }

        ReadyBatch first = networks.putIfAbsent(component, batch);
        if (first == null) {
            return;
        }

        first.lastInNetwork.nextInNetwork = batch;
        first.lastInNetwork = batch;
    }

    private void defer(ReadyBatch batch) {
        ReadyBatch previous = unresolved.put(batch.anchor, batch);
        if (previous != null) {
            throw new IllegalStateException("Two unresolved gas scheduling batches have the same anchor.");
        }
    }

    static final class EdgeMembership implements EdgeRegistration {
        private final Vertex from;
        private final @Nullable Vertex to;
        private boolean connected;

        private EdgeMembership(Vertex from, @Nullable Vertex to) {
            this.from = from;
            this.to = to;
        }

        @Override
        public void setRegistered(boolean registered) {
        }
    }

    static final class ReadyBatch {
        private final TopologyNode anchor;
        private @Nullable ScheduledEdge first;
        private @Nullable LinkedHashSet<ScheduledEdge> tail;
        private @Nullable ReadyBatch nextInNetwork;
        private ReadyBatch lastInNetwork = this;

        private ReadyBatch(TopologyNode anchor) {
            this.anchor = anchor;
        }

        private @Nullable ReadyBatch detachNext() {
            ReadyBatch next = nextInNetwork;
            if (next == null) {
                return null;
            }

            nextInNetwork = null;
            lastInNetwork = this;
            return next;
        }

        private void add(ScheduledEdge edge) {
            if (first == null) {
                first = edge;
            }
            else {
                if (tail == null) {
                    tail = new LinkedHashSet<>();
                }

                tail.add(edge);
            }

            edge.readyBatch = this;
        }

        private void remove(ScheduledEdge edge) {
            LinkedHashSet<ScheduledEdge> remaining = tail;
            if (first == edge) {
                first = remaining == null || remaining.isEmpty() ? null : remaining.removeFirst();
            }
            else if (remaining != null) {
                remaining.remove(edge);
            }

            edge.readyBatch = null;
        }

        private void append(@Nullable ReadyBatch later) {
            if (later == null) {
                return;
            }

            for (ScheduledEdge edge = later.first; edge != null; edge = later.first) {
                later.remove(edge);
                add(edge);
            }
        }
    }

    private static final class Vertex {
        private final Object identity;
        private final TopologyNode node = PipeTopologyForest.createNode();
        private int uses;

        private Vertex(Object identity) {
            this.identity = identity;
        }
    }
}
