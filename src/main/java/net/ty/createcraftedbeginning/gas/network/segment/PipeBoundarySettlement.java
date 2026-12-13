package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment.PressureModel;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.ScheduledEdge;
import net.ty.createcraftedbeginning.gas.network.segment.StraightPipeSpans.Span;
import net.ty.createcraftedbeginning.gas.transfer.GasBoundaryFlow;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PipeBoundarySettlement {
    private static final int WORK_PER_TICK = 32;
    private static final int CONTACT_WORK = 2;
    private static final int ATOMIC_RELAY_WORK = 9;
    private final Map<ScheduledEdge, Search> outlets = new IdentityHashMap<>();
    private final Map<ScheduledEdge, Search> sources = new IdentityHashMap<>();
    private final Map<LocalGasNode, Set<Search>> observers = new IdentityHashMap<>();
    private final LinkedHashSet<Search> pending = new LinkedHashSet<>();

    void offer(ScheduledEdge edge, LocalGasNode pipe, GasBoundaryFlow direction, long pressure) {
        Map<ScheduledEdge, Search> searches = direction == GasBoundaryFlow.FILL ? sources : outlets;
        Search old = searches.get(edge);
        if (old != null && old.pressure != pressure) {
            searches.remove(edge);
            queueRetirement(old);
        }

        GasPressureCompartment root = pipe.contents();
        if (pressure < 0 || !direction.canRelay(root.getStoredAmount(), root.getVolume(), pressure)) {
            return;
        }

        if (old != null && old.pressure == pressure) {
            if (old.version != edge.version()) {
                old.version = edge.version();
                if (!pending.contains(old)) {
                    old.rescan = true;
                    pending.add(old);
                }
            }

            return;
        }

        Search search = new Search(edge, pipe, direction, pressure, searches);
        searches.put(edge, search);
        pending.add(search);
    }

    void retire(ScheduledEdge edge) {
        queueRetirement(outlets.remove(edge));
        queueRetirement(sources.remove(edge));
    }

    boolean hasWork() {
        return !pending.isEmpty();
    }

    int tick(long now) {
        int charged = 0;
        while (!pending.isEmpty()) {
            Search search = pending.getFirst();
            int cost = search.workBound();
            if (cost > WORK_PER_TICK - charged) {
                break;
            }

            charged += cost;
            pending.removeFirst();
            if (!search.step(now)) {
                continue;
            }

            pending.add(search);
        }

        return charged;
    }

    void changed(LocalGasNode node, boolean topology) {
        if (observers.isEmpty()) {
            return;
        }

        notifyObservers(node, topology);
        LocalGasNode first = PipeFairnessFrontier.representative(node);
        if (first == node) {
            return;
        }

        notifyObservers(first, topology);
    }

    private void queueRetirement(@Nullable Search search) {
        if (search == null) {
            return;
        }

        search.reset = true;
        pending.add(search);
    }

    private void notifyObservers(LocalGasNode node, boolean topology) {
        Set<Search> watching = observers.get(node);
        if (watching == null) {
            return;
        }

        GasStack held = topology ? GasStack.EMPTY : node.contents().getGasStack();
        for (Search search : watching) {
            if (topology) {
                search.reset = true;
            }
            else {
                GasStack previous = search.watched.put(node, held);
                if (search.reset || GasStack.matches(Objects.requireNonNull(previous, "A boundary settlement observer must have a previous gas snapshot for its watched node."), held)) {
                    continue;
                }

                search.rescan = true;
                if (!held.isEmpty() && search.gas != null && !GasStack.isSameGasSameComponents(held, search.gas)) {
                    search.reset = true;
                }
            }

            pending.add(search);
        }
    }

    private final class Search {
        private final ScheduledEdge outlet;
        private final GasBoundaryFlow direction;
        private final long pressure;
        private long version;
        private final Map<ScheduledEdge, Search> searches;
        private final LocalGasNode inlet;
        private final LinkedHashMap<LocalGasNode, GasStack> watched = new LinkedHashMap<>();
        private Set<LocalGasNode> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        private ArrayDeque<Hop> paths = new ArrayDeque<>();
        private LinkedHashSet<GasStack> gases = new LinkedHashSet<>();
        private @Nullable GasStack gas;
        private @Nullable Hop delivery;
        private @Nullable LocalGasNode end;
        private @Nullable LocalGasNode last;
        private int edgeIndex;
        private boolean reset = true;
        private boolean rescan;

        private Search(ScheduledEdge outlet, LocalGasNode inlet, GasBoundaryFlow direction, long pressure, Map<ScheduledEdge, Search> searches) {
            this.outlet = outlet;
            this.inlet = inlet;
            this.direction = direction;
            this.pressure = pressure;
            version = outlet.version();
            this.searches = searches;
        }

        private int workBound() {
            if (reset) {
                return 1;
            }

            if (delivery != null) {
                return ATOMIC_RELAY_WORK;
            }

            if (paths.isEmpty()) {
                return 1;
            }

            return CONTACT_WORK;
        }

        private boolean step(long now) {
            if (reset) {
                Entry<LocalGasNode, GasStack> previous = watched.pollFirstEntry();
                if (previous != null) {
                    LocalGasNode node = previous.getKey();
                    Set<Search> watching = observers.get(node);
                    watching.remove(this);
                    if (watching.isEmpty()) {
                        observers.remove(node);
                    }

                    return true;
                }

                if (searches.get(outlet) != this) {
                    return false;
                }

                GasStack local = inlet.contents().getGasStack();
                gas = local.isEmpty() ? null : local.copyWithAmount(1);
                rescan = false;
                reset = false;
                delivery = null;
                end = null;
                paths = new ArrayDeque<>();
                gases = new LinkedHashSet<>();
                visited = Collections.newSetFromMap(new IdentityHashMap<>());
                watch(inlet);
                if (outlet.settlementPressure(now, inlet, direction, gas) == pressure) {
                    addRelay(new Hop(null, inlet, null));
                }

                return true;
            }

            Hop hop = delivery;
            GasStack candidate = gas;
            if (hop != null && candidate != null) {
                delivery = null;
                Hop next = hop.next;
                GasTransferEdge edge = hop.edge;
                if (next == null || edge == null || outlet.settlementPressure(now, inlet, direction, candidate) != pressure) {
                    return true;
                }

                LocalGasNode near = edge.other(hop.from);
                if (near == null || near.contents() != next.from.contents()) {
                    return true;
                }

                long version = outlet.version();
                LocalGasNode source = direction == GasBoundaryFlow.FILL ? near : hop.from;
                LocalGasNode target = direction == GasBoundaryFlow.FILL ? hop.from : near;
                if (edge.relayBoundaryUnit(now, source, target, candidate, direction, pressure, () -> !reset && outlet.current(version)) && next.next != null) {
                    delivery = next;
                }

                return true;
            }

            Hop path = paths.peekFirst();
            if (path == null) {
                if (!gases.isEmpty()) {
                    gas = gases.removeFirst();
                    visited = Collections.newSetFromMap(new IdentityHashMap<>());
                    if (outlet.settlementPressure(now, inlet, direction, gas) == pressure) {
                        addRelay(new Hop(null, inlet, null));
                    }

                    return true;
                }

                reset = rescan;
                return reset;
            }

            if (end == null) {
                Span span = path.from.span();
                end = span == null ? path.from : span.first();
                last = span == null ? end : span.last();
                edgeIndex = 0;
            }

            LocalGasNode downstream = end;
            if (canRelay(downstream) && edgeIndex < downstream.edges.size()) {
                inspectContact(downstream.edges.get(edgeIndex++), downstream, path);
                return true;
            }

            if (downstream != last) {
                end = last;
                edgeIndex = 0;
                return true;
            }

            paths.removeFirst();
            end = null;
            return true;
        }

        private boolean canRelay(LocalGasNode node) {
            GasPressureCompartment stock = node.contents();
            GasStack held = stock.getGasStack();
            return direction.canRelay(stock.getStoredAmount(), stock.getVolume(), pressure) && (held.isEmpty() || gas != null && GasStack.isSameGasSameComponents(held, gas));
        }

        private void watch(LocalGasNode node) {
            if (watched.containsKey(node)) {
                return;
            }

            watched.put(node, node.contents().getGasStack());
            observers.computeIfAbsent(node, ignored -> new LinkedHashSet<>()).add(this);
        }

        private void addRelay(Hop path) {
            LocalGasNode pipe = path.from;
            Span span = pipe.span();
            LocalGasNode first = span == null ? pipe : span.first();
            if (!visited.add(first)) {
                return;
            }

            watch(first);
            if (span != null && span.last() != first) {
                watch(span.last());
            }

            if (!canRelay(first)) {
                return;
            }

            paths.addLast(path);
        }

        private void inspectContact(ScheduledEdge scheduled, LocalGasNode downstream, Hop path) {
            if (!(scheduled instanceof GasTransferEdge edge)) {
                return;
            }

            LocalGasNode upstream = edge.other(downstream);
            if (upstream == null || upstream.owner == null && upstream.storagePosition == null) {
                return;
            }

            if (upstream.inventory.getPressureModel() != PressureModel.VARIABLE || !edge.admitsRelay(direction == GasBoundaryFlow.FILL ? downstream : upstream, gas)) {
                return;
            }

            GasPressureCompartment stock = upstream.contents();
            watch(PipeFairnessFrontier.representative(upstream));
            long amount = stock.getStoredAmount();
            long volume = stock.getVolume();
            if (direction.canRelay(amount, volume, pressure)) {
                if (upstream.owner != null) {
                    addRelay(new Hop(edge, upstream, path));
                }

                return;
            }

            if (!direction.hasTail(amount, volume, downstream.contents().getVolume(), pressure)) {
                return;
            }

            GasStack held = stock.getGasStack();
            if (gas == null) {
                gases.add(held.copyWithAmount(1));
                return;
            }

            if ((!held.isEmpty() || direction == GasBoundaryFlow.DRAIN) && !GasStack.isSameGasSameComponents(held, gas)) {
                return;
            }

            delivery = new Hop(edge, upstream, path);
        }
    }

    private record Hop(@Nullable GasTransferEdge edge, LocalGasNode from, @Nullable Hop next) {
    }
}
