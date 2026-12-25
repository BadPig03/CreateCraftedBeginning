package net.ty.createcraftedbeginning.gas.network.segment;

import it.unimi.dsi.fastutil.objects.Reference2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap.Entry;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMaps;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.gas.network.segment.DimensionGasWorkQueue.ServiceUsage;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.ScheduledEdge;
import net.ty.createcraftedbeginning.gas.network.segment.PipeOutletFairness.OutletMode;
import net.ty.createcraftedbeginning.gas.network.segment.PipeTransferPath.Link;
import net.ty.createcraftedbeginning.gas.network.segment.scheduling.PipeTopologyForest;
import net.ty.createcraftedbeginning.gas.network.segment.scheduling.PipeTopologyForest.EdgeRegistration;
import net.ty.createcraftedbeginning.gas.network.segment.scheduling.PipeTopologyForest.TopologyNode;
import net.ty.createcraftedbeginning.gas.storage.GasTank;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Arrays;
import java.util.BitSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.IntSupplier;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class ActiveGasNetworks {
    private static final int TOPOLOGY_STEPS = 64;
    private static final int OWNERSHIP_RETRIES = 64;
    private static final int MIN_BRANCH_PORTS = 3;
    private static final int MIN_SHARED_PORTS = 2;
    private static final int MIN_RETAINED_BATCHES = 16;
    private static final int MAX_IDLE_BATCHES = 128;
    private final PipeTopologyForest topology = new PipeTopologyForest(true);
    private final Map<Object, Vertex> vertices = new IdentityHashMap<>();
    private Reference2ObjectLinkedOpenHashMap<TopologyNode, ReadyBatch> staged = new Reference2ObjectLinkedOpenHashMap<>();
    private @Nullable Reference2ObjectLinkedOpenHashMap<TopologyNode, ReadyBatch> spareNetworks;
    private final LinkedHashMap<TopologyNode, ReadyBatch> unresolved = new LinkedHashMap<>();
    private final Reference2ObjectOpenHashMap<Vertex, ReadyBatch> shared = new Reference2ObjectOpenHashMap<>();
    private final TurnOrder turns = new TurnOrder();
    private final BitSet occupied = new BitSet();
    private ReadyBatch[] priorities = new ReadyBatch[MIN_RETAINED_BATCHES];
    private long sequence;
    private long bindingSequence;

    private static int retentionTarget(int current, int pending) {
        return Math.max(Math.clamp(current, MIN_RETAINED_BATCHES, MAX_IDLE_BATCHES), pending * 2);
    }

    OutletMode outletMode(LocalGasNode pipe) {
        Vertex vertex = vertices.get(pipe.inventory.getCompartmentIdentity());
        TopologyNode component = vertex == null ? null : topology.resolvedComponent(vertex.node);
        if (component == null) {
            return OutletMode.CUMULATIVE;
        }

        if (component.allowsPassiveSharing()) {
            return OutletMode.PASSIVE;
        }

        if (component.containsPump()) {
            return OutletMode.PUMPED;
        }

        return OutletMode.CUMULATIVE;
    }

    void attach(ScheduledEdge edge, LocalGasNode first, @Nullable LocalGasNode second) {
        Vertex from = retain(first);
        Vertex to = second == null ? null : retain(second);
        boolean blocked = !(edge instanceof GasTransferEdge transfer) || transfer.hasDrive()
                || first.storagePosition != null && !first.ordinaryTank
                || second != null && second.storagePosition != null && !second.ordinaryTank;
        edge.membership = new EdgeMembership(from, to, ++bindingSequence, blocked);
        setConnected(edge, true);
    }

    void setConnected(ScheduledEdge edge, boolean connected) {
        EdgeMembership membership = edge.membership;
        if (membership == null || membership.connected == connected) {
            return;
        }

        membership.connected = connected;
        membership.from.pumpTurns = null;
        if (membership.pump) {
            membership.from.node.updatePumps(connected);
        }

        if (membership.rotationBlocked) {
            membership.from.node.updateRotationBlockers(connected);
            if (membership.passiveRelief) {
                membership.from.node.updatePassiveReliefs(connected);
            }
        }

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
        shared.clear();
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
            int target = retentionTarget(incoming, pending);
            staged.trim(target);
            shared.trim(target);
            spareNetworks = networks;
        }
    }

    private ServiceUsage dispatch(long now, long fence, int checks, Reference2ObjectLinkedOpenHashMap<TopologyNode, ReadyBatch> networks) {
        int attempts = 0;
        long revision = topology.revision();
        for (Entry<TopologyNode, ReadyBatch> network : Reference2ObjectMaps.fastIterable(networks)) {
            TopologyNode component = network.getKey();
            ReadyBatch head = orderSeries(network.getValue(), now, fence, revision);
            for (ReadyBatch batch = head; batch != null; batch = batch.detachNext()) {
                if (batch != network.getValue()) {
                    network.setValue(batch);
                }

                Vertex group = batch.group;
                if (batch.tail != null && !batch.tail.isEmpty() && component.containsPump() && topology.revision() == revision) {
                    batch.preferDirectPump(now, fence);
                }

                if (group != null && topology.revision() == revision) {
                    if (component.allowsRotation()) {
                        turns.rotate(batch, group, now, fence);
                    }
                    else if (component.containsPump()) {
                        turns.rotatePumpedTanks(batch, group, now, fence);
                    }
                }

                batch.group = null;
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

                    edge.wake();
                }
            }
        }

        return new ServiceUsage(attempts, checks);
    }

    private ReadyBatch orderSeries(ReadyBatch start, long now, long fence, long revision) {
        ScheduledEdge first = start.first;
        if (first == null || start.nextInNetwork == null && start.isSingle() || topology.revision() != revision || !start.hasDue(first, now, fence)) {
            return start;
        }

        LocalGasNode pipe;
        if (first instanceof GasTransferEdge transfer && !transfer.hasDrive()) {
            pipe = transfer.seriesPipe();
        }
        else if (first instanceof GasBoundaryEdge boundary) {
            pipe = boundary.pipe();
        }
        else {
            return start;
        }

        if (pipe.owner == null) {
            return start;
        }

        PassivePipePath path = first.workQueue().passivePath(pipe);
        if (path == null || path.series == null) {
            return start;
        }

        PassiveSeries series = path.series;
        Link source = series.source();
        if (source == null) {
            return start;
        }

        GasTransferEdge receiver = series.relayReceiver(source);
        int highest = 0;
        for (ReadyBatch batch = start; batch != null; batch = batch.nextInNetwork) {
            if (!batch.rank(series, source, now, fence)) {
                return start;
            }

            if (receiver != null && batch.first == receiver && batch.isSingle() && receiver.checksTankBeforeRelay(now)) {
                batch.priority = 0;
            }

            highest = Math.max(highest, batch.priority);
        }

        if (topology.revision() != revision || PassivePipePath.cached(pipe) != path) {
            return start;
        }

        return linkByPriority(start, highest);
    }

    private ReadyBatch linkByPriority(ReadyBatch start, int highest) {
        if (highest >= priorities.length) {
            priorities = new ReadyBatch[Math.max(highest + 1, priorities.length * 2)];
        }

        ReadyBatch batch = start;
        while (batch != null) {
            ReadyBatch next = batch.detachNext();
            if (batch.reverse) {
                batch.reverseContacts();
            }

            int priority = batch.priority;
            ReadyBatch previous = priorities[priority];
            if (previous == null) {
                priorities[priority] = batch;
                occupied.set(priority);
            }
            else {
                previous.appendBatch(batch);
            }

            batch = next;
        }

        int index = occupied.nextSetBit(0);
        ReadyBatch head = priorities[index];
        priorities[index] = null;
        for (int i = occupied.nextSetBit(index + 1); i >= 0; i = occupied.nextSetBit(i + 1)) {
            head.appendBatch(priorities[i]);
            priorities[i] = null;
        }

        occupied.clear();
        return head;
    }

    private void restoreReady(Map<TopologyNode, ReadyBatch> networks) {
        Reference2ObjectLinkedOpenHashMap<TopologyNode, ReadyBatch> restored = new Reference2ObjectLinkedOpenHashMap<>();
        for (ReadyBatch first : networks.values()) {
            for (ReadyBatch batch = first; batch != null; batch = batch.detachNext()) {
                TopologyNode anchor = batch.anchor;
                batch.group = null;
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
        vertex.tank |= node.ordinaryTank;
        if (node.owner != null && node.owner.storage.junction()) {
            vertex.junctionEdges = node.edges;
        }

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

        if (component.allowsRotation()) {
            Vertex group = batch.sharedVertex();
            if (group != null && !unresolved.containsKey(group.node)) {
                ReadyBatch previous = shared.putIfAbsent(group, batch);
                if (previous != null) {
                    previous.append(batch);
                    return;
                }

                batch.anchor = group.node;
                batch.group = group;
            }
        }
        else if (component.containsPump() && batch.first instanceof GasTransferEdge edge && batch.isSingle()) {
            EdgeMembership member = edge.membership;
            if (member != null && member.from.tank && member.from.node == batch.anchor && member.isSoleConnection()
                    && member.to != null && member.to.junctionEdges != null) {
                batch.group = member.to;
            }
        }

        ReadyBatch first = networks.putIfAbsent(component, batch);
        if (first == null) {
            return;
        }

        first.appendBatch(batch);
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
        private final long order;
        private @Nullable Vertex source;
        private boolean connected;
        private boolean rotationBlocked;
        private boolean passiveRelief;
        private boolean pump;

        private EdgeMembership(Vertex from, @Nullable Vertex to, long order, boolean blocked) {
            this.from = from;
            this.to = to;
            this.order = order;
            rotationBlocked = blocked;
        }

        @Override
        public void setRegistered(boolean registered) {
        }

        void setRotationBlocked(boolean blocked) {
            if (rotationBlocked == blocked) {
                return;
            }

            rotationBlocked = blocked;
            if (!connected) {
                return;
            }

            from.node.updateRotationBlockers(blocked);
        }

        void markPump() {
            if (pump) {
                return;
            }

            pump = true;
            setRotationBlocked(true);
            if (!connected) {
                return;
            }

            from.node.updatePumps(true);
        }

        void markPassiveRelief() {
            if (passiveRelief) {
                return;
            }

            passiveRelief = true;
            if (!connected) {
                return;
            }

            from.node.updatePassiveReliefs(true);
        }

        void observeDirection(boolean forward) {
            source = forward ? from : to;
        }

        void confirmPumpTurn(long now, boolean forward) {
            PumpTurns turns = from.pumpTurns;
            if (turns == null || turns.tick != now || turns.intake != forward || turns.pending == 0) {
                return;
            }

            if (forward) {
                turns.lastOut = turns.pending;
            }
            else {
                turns.lastIn = turns.pending;
            }

            turns.pending = 0;
        }

        boolean isSoleConnection() {
            return connected && from.uses == 1;
        }

        private boolean precedes(EdgeMembership other, long after) {
            if (order > after != other.order > after) {
                return order > after;
            }

            return order < other.order;
        }
    }

    static final class ReadyBatch {
        private TopologyNode anchor;
        private @Nullable Vertex group;
        private @Nullable ScheduledEdge first;
        private @Nullable LinkedHashSet<ScheduledEdge> tail;
        private @Nullable ReadyBatch nextInNetwork;
        private ReadyBatch lastInNetwork = this;
        private int priority;
        private boolean reverse;

        private ReadyBatch(TopologyNode anchor) {
            this.anchor = anchor;
        }

        private boolean isSingle() {
            return first != null && (tail == null || tail.isEmpty());
        }

        private boolean hasDue(ScheduledEdge edge, long now, long fence) {
            return edge.readyBatch == this && edge.queueSequence <= fence && !edge.queuedRetry && edge.reducingTick != now && edge.isSchedulable();
        }

        private void preferDirectPump(long now, long fence) {
            if (!(first instanceof GasTransferEdge contact) || tail == null || !hasDue(contact, now, fence)) {
                return;
            }

            EdgeMembership selected = contact.membership;
            if (selected == null || !selected.from.tank || selected.from.uses > LocalGasExchange.JUNCTION_PORTS) {
                return;
            }

            PipePumpStage preferred = contact.directPump();
            if (preferred == null) {
                return;
            }

            Vertex tank = selected.from;
            boolean intake = preferred.drawsFrom(contact);
            PumpTurns turns = tank.pumpTurns;
            long after = 0;
            if (turns != null) {
                after = intake ? turns.lastOut : turns.lastIn;
            }

            for (ScheduledEdge item : tail) {
                EdgeMembership member = item.membership;
                if (member == null || member.from != tank || !(item instanceof GasTransferEdge edge) || !hasDue(edge, now, fence)) {
                    return;
                }

                PipePumpStage pump = edge.directPump();
                if (pump == null || pump.drawsFrom(edge) != intake) {
                    return;
                }

                if (!member.precedes(selected, after)) {
                    continue;
                }

                selected = member;
                preferred = pump;
            }

            if (turns == null) {
                turns = new PumpTurns();
                tank.pumpTurns = turns;
            }

            turns.tick = now;
            turns.intake = intake;
            turns.pending = selected.order;
            contact.workQueue().schedulePump(preferred, true);
        }

        private @Nullable Vertex sharedVertex() {
            EdgeMembership membership = first == null ? null : first.membership;
            if (membership == null) {
                return null;
            }

            Vertex from = membership.from;
            if (from.node == anchor && from.canRotate()) {
                return from;
            }

            Vertex to = membership.to;
            if (to == null || to.junctionEdges == null || !to.canRotate()) {
                return null;
            }

            if (to.node == anchor || from.tank && from.uses == 1 && isSingle()) {
                return to;
            }

            return null;
        }

        private boolean rank(PassiveSeries series, Link source, long now, long fence) {
            if (first == null || !hasDue(first, now, fence)) {
                return false;
            }

            int head = series.priority(first, source);
            if (head < 0 || !first.current(first.version())) {
                return false;
            }

            priority = head + 1;
            reverse = false;
            if (tail == null || tail.isEmpty()) {
                return true;
            }

            ScheduledEdge other = tail.getFirst();
            if (tail.size() != 1 || !hasDue(other, now, fence)) {
                return false;
            }

            int next = series.priority(other, source);
            if (next < 0 || !other.current(other.version())) {
                return false;
            }

            reverse = next < head;
            priority = Math.min(head, next) + 1;
            return true;
        }

        private void reverseContacts() {
            if (first == null || tail == null || tail.size() != 1) {
                throw new IllegalStateException("Reversing a gas scheduling batch requires exactly two contacts.");
            }

            ScheduledEdge previous = first;
            first = tail.removeFirst();
            tail.add(previous);
        }

        private void appendBatch(ReadyBatch batch) {
            lastInNetwork.nextInNetwork = batch;
            lastInNetwork = batch.lastInNetwork;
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

        private void assignTank(ScheduledEdge edge) {
            first = edge;
            anchor = Objects.requireNonNull(edge.membership).from.node;
            edge.readyBatch = this;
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

    private static final class TurnOrder {
        private final ScheduledEdge[] slots = new ScheduledEdge[LocalGasExchange.JUNCTION_PORTS];
        private final ScheduledEdge[] sorted = new ScheduledEdge[LocalGasExchange.JUNCTION_PORTS];
        private final int[] positions = new int[LocalGasExchange.JUNCTION_PORTS];
        private final long[] orders = new long[LocalGasExchange.JUNCTION_PORTS];
        private boolean changed;

        private void rotatePumpedTanks(ReadyBatch head, Vertex group, long now, long fence) {
            int count = group.claimTankCount();
            if (count < MIN_SHARED_PORTS) {
                return;
            }

            if (head.first instanceof GasTransferEdge first && first.isDirectReceiver()) {
                if (!head.hasDue(first, now, fence)) {
                    return;
                }

                ScheduledEdge next = group.nextReceiver(now, fence);
                if (next == null || next == first) {
                    return;
                }

                ReadyBatch other = Objects.requireNonNull(next.readyBatch);
                head.assignTank(next);
                other.assignTank(first);
                return;
            }

            GasTank previous = null;
            int size = 0;
            try {
                for (ReadyBatch batch = head; size < count; batch = batch.nextInNetwork) {
                    if (batch == null || !(batch.first instanceof GasTransferEdge edge) || !batch.isSingle() || !batch.hasDue(edge, now, fence)) {
                        return;
                    }

                    EdgeMembership member = edge.membership;
                    if (member == null || member.to != group || member.source != member.from || !member.isSoleConnection()) {
                        return;
                    }

                    GasTank source = edge.mergeSource();
                    if (source == null || previous != null && !previous.hasSameGas(source)) {
                        return;
                    }

                    previous = source;
                    insert(edge, member.order, size++);
                }

                int next = indexAfter(group.lastIn, count);
                group.lastIn = orders[next];
                ReadyBatch slot = head;
                for (int i = 0; i < count; i++) {
                    if (slot == null) {
                        throw new IllegalStateException("The validated gas tank rotation is missing a scheduling batch.");
                    }

                    slot.assignTank(sorted[next]);
                    slot = slot.nextInNetwork;
                    next = (next + 1) % count;
                }
            }
            finally {
                Arrays.fill(sorted, 0, size, null);
            }
        }

        private void rotate(ReadyBatch batch, Vertex group, long now, long fence) {
            LinkedHashSet<ScheduledEdge> tail = batch.tail;
            if (batch.first == null || tail == null || tail.isEmpty() || tail.size() >= slots.length || !group.canRotate()) {
                return;
            }

            int size = 0;
            slots[size++] = batch.first;
            for (ScheduledEdge edge : tail) {
                slots[size++] = edge;
            }

            changed = false;
            group.lastIn = rotateLane(batch, group, true, group.lastIn, size, now, fence);
            group.lastOut = rotateLane(batch, group, false, group.lastOut, size, now, fence);
            if (changed) {
                batch.first = slots[0];
                tail.remove(slots[0]);
                for (int i = 1; i < size; i++) {
                    tail.addLast(slots[i]);
                }
            }

            Arrays.fill(slots, 0, size, null);
            Arrays.fill(sorted, 0, size, null);
        }

        private long rotateLane(ReadyBatch batch, Vertex group, boolean inbound, long after, int size, long now, long fence) {
            int count = 0;
            for (int i = 0; i < size; i++) {
                ScheduledEdge edge = slots[i];
                EdgeMembership membership = edge.membership;
                if (membership == null || membership.source == null || !batch.hasDue(edge, now, fence)) {
                    continue;
                }

                Vertex other = membership.from == group ? membership.to : membership.from;
                Vertex source = inbound ? other : group;
                if (other == null || other.isShared() || membership.source != source) {
                    continue;
                }

                positions[count] = i;
                insert(edge, membership.order, count++);
            }

            if (count < 2) {
                return after;
            }

            int next = indexAfter(after, count);
            long first = orders[next];
            for (int i = 0; i < count; i++) {
                int slot = positions[i];
                changed |= slots[slot] != sorted[next];
                slots[slot] = sorted[next];
                next = (next + 1) % count;
            }

            return first;
        }

        private void insert(ScheduledEdge edge, long order, int index) {
            while (index > 0 && orders[index - 1] > order) {
                sorted[index] = sorted[index - 1];
                orders[index] = orders[index - 1];
                index--;
            }

            sorted[index] = edge;
            orders[index] = order;
        }

        private int indexAfter(long after, int count) {
            for (int i = 0; i < count; i++) {
                if (orders[i] > after) {
                    return i;
                }
            }

            return 0;
        }
    }

    private static final class PumpTurns {
        private long lastIn;
        private long lastOut;
        private long tick;
        private long pending;
        private boolean intake;
    }

    private static final class Vertex {
        private final Object identity;
        private final TopologyNode node = PipeTopologyForest.createNode();
        private @Nullable List<ScheduledEdge> junctionEdges;
        private @Nullable PumpTurns pumpTurns;
        private boolean tank;
        private int uses;
        private long lastIn;
        private long lastOut;

        private Vertex(Object identity) {
            this.identity = identity;
        }

        private boolean isShared() {
            return tank && uses >= MIN_SHARED_PORTS || junctionEdges != null && uses >= MIN_BRANCH_PORTS;
        }

        private int claimTankCount() {
            List<ScheduledEdge> contacts = junctionEdges;
            if (contacts == null || contacts.size() > LocalGasExchange.JUNCTION_PORTS || uses < MIN_BRANCH_PORTS) {
                return 0;
            }

            int count = 0;
            boolean complete = true;
            for (ScheduledEdge edge : contacts) {
                EdgeMembership member = edge.membership;
                if (member == null || !member.connected || member.to != this || !member.from.tank) {
                    continue;
                }

                ReadyBatch batch = edge.readyBatch;
                if (batch == null || batch.group != this) {
                    complete = false;
                    continue;
                }

                batch.group = null;
                count++;
            }

            if (!complete) {
                return 0;
            }

            return count;
        }

        private @Nullable ScheduledEdge nextReceiver(long now, long fence) {
            List<ScheduledEdge> contacts = Objects.requireNonNull(junctionEdges);
            ScheduledEdge next = null;
            ScheduledEdge first = null;
            long nextOrder = Long.MAX_VALUE;
            long firstOrder = Long.MAX_VALUE;
            for (ScheduledEdge edge : contacts) {
                EdgeMembership member = edge.membership;
                ReadyBatch batch = edge.readyBatch;
                if (member == null || member.to != this || !member.from.tank || !member.isSoleConnection()
                        || batch == null || !batch.isSingle() || !batch.hasDue(edge, now, fence)
                        || !(edge instanceof GasTransferEdge transfer) || !transfer.isDirectReceiver()) {
                    continue;
                }

                long order = member.order;
                if (order < firstOrder) {
                    first = edge;
                    firstOrder = order;
                }

                if (order <= lastOut || order >= nextOrder) {
                    continue;
                }

                next = edge;
                nextOrder = order;
            }

            if (next != null) {
                lastOut = nextOrder;
                return next;
            }

            if (first != null) {
                lastOut = firstOrder;
            }

            return first;
        }

        private boolean canRotate() {
            if (uses > LocalGasExchange.JUNCTION_PORTS || !isShared()) {
                return false;
            }

            List<ScheduledEdge> contacts = junctionEdges;
            if (contacts == null) {
                return true;
            }

            if (contacts.size() > LocalGasExchange.JUNCTION_PORTS) {
                return false;
            }

            for (ScheduledEdge contact : contacts) {
                EdgeMembership membership = contact.membership;
                if (membership == null || !membership.connected) {
                    continue;
                }

                Vertex peer = membership.from == this ? membership.to : membership.from;
                if (peer != null && peer.isShared()) {
                    return false;
                }
            }

            return true;
        }
    }
}
