package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.atmosphere.AtmosphereState;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment.PressureModel;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.ScheduledEdge;
import net.ty.createcraftedbeginning.gas.network.segment.StraightPipeSpans.Span;
import net.ty.createcraftedbeginning.gas.network.segment.routing.GasDevicePath.TailDrive;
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

    private static double reference(GasBoundaryFlow direction, GasPressureCompartment stock, double pressure) {
        if (direction == GasBoundaryFlow.FILL) {
            return Math.min(stock.getMaxPressurePa(), pressure);
        }

        return pressure;
    }

    void offer(ScheduledEdge edge, LocalGasNode pipe, GasBoundaryFlow direction, double offeredPressure) {
        GasPressureCompartment root = pipe.contents();
        double pressure = reference(direction, root, offeredPressure);
        Map<ScheduledEdge, Search> searches = direction == GasBoundaryFlow.FILL ? sources : outlets;
        Search old = searches.get(edge);
        if (old != null && old.pressure != pressure) {
            searches.remove(edge);
            queueRetirement(old);
        }

        boolean intake = direction == GasBoundaryFlow.FILL && edge instanceof GasBoundaryEdge mouth && mouth.isPassiveMouth();
        if (pressure < 0 || !intake && !direction.canRelay(root.getStoredAmount(), root.getVolume(), pressure)) {
            return;
        }

        if (old != null && old.pressure == pressure) {
            if (old.version != edge.version()) {
                old.version = edge.version();
                old.rescan = true;
                pending.add(old);
            }

            return;
        }

        Search search = new Search(edge, pipe, direction, pressure, searches, intake);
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
        private final double pressure;
        private final boolean intake;
        private final boolean fixedBoundary;
        private final @Nullable LocalGasNode finiteReceiver;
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

        private Search(ScheduledEdge outlet, LocalGasNode inlet, GasBoundaryFlow direction, double pressure, Map<ScheduledEdge, Search> searches, boolean intake) {
            this.outlet = outlet;
            this.inlet = inlet;
            this.direction = direction;
            this.pressure = pressure;
            version = outlet.version();
            this.searches = searches;
            this.intake = intake;
            if (outlet instanceof GasTransferEdge edge) {
                fixedBoundary = edge.hasFixedBoundary(direction);
                finiteReceiver = !fixedBoundary && direction == GasBoundaryFlow.DRAIN ? edge.other(inlet) : null;
            }
            else {
                fixedBoundary = true;
                finiteReceiver = null;
            }
        }

        private int workBound() {
            if (reset) {
                return 1;
            }

            if (delivery != null) {
                if (intake && delivery.driven && delivery.next != null && !delivery.next.driven) {
                    return 2 * ATOMIC_RELAY_WORK;
                }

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

                rescan = false;
                reset = false;
                delivery = null;
                end = null;
                paths = new ArrayDeque<>();
                gases = new LinkedHashSet<>();
                visited = Collections.newSetFromMap(new IdentityHashMap<>());
                GasStack local = watch(inlet);
                if (finiteReceiver != null) {
                    GasStack received = watch(finiteReceiver);
                    if (local.isEmpty()) {
                        local = received;
                    }
                }

                gas = local.isEmpty() ? null : local.copyWithAmount(1);
                if (isBoundaryOpen(now, gas)) {
                    addRelay(new Hop(null, inlet, null, pressure, false));
                }

                return true;
            }

            Hop hop = delivery;
            GasStack candidate = gas;
            if (hop != null && candidate != null) {
                delivery = null;
                Hop next = hop.next;
                GasTransferEdge edge = hop.edge;
                if (next == null || edge == null || !outlet.current(version)) {
                    return true;
                }

                LocalGasNode near = edge.other(hop.from);
                if (near == null || near.contents() != next.from.contents() || edge.hasDrive() && !matchesRelay(now, edge, near, hop, next, candidate)) {
                    return true;
                }

                LocalGasNode source = direction == GasBoundaryFlow.FILL ? near : hop.from;
                LocalGasNode target = direction == GasBoundaryFlow.FILL ? hop.from : near;
                if (!edge.relayBoundaryUnit(now, source, target, candidate, direction, next.pressure, hop.pressure, () -> pathCurrent(now, next, candidate))) {
                    return true;
                }

                if (intake && !next.driven && edge.hasDrive()) {
                    refillIntake(now, next, candidate);
                }
                else if (next.next != null) {
                    delivery = next;
                }

                return true;
            }

            Hop path = paths.peekFirst();
            if (path == null) {
                if (!gases.isEmpty()) {
                    gas = gases.removeFirst();
                    visited = Collections.newSetFromMap(new IdentityHashMap<>());
                    if (isBoundaryOpen(now, gas)) {
                        addRelay(new Hop(null, inlet, null, pressure, false));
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
            if (canRelay(downstream, path.pressure) && edgeIndex < downstream.edges.size()) {
                inspectContact(now, downstream.edges.get(edgeIndex++), downstream, path);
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

        private boolean isBoundaryOpen(long now, @Nullable GasStack candidate) {
            double current = outlet.settlementPressure(now, inlet, direction, candidate);
            return !reset && outlet.current(version) && reference(direction, inlet.contents(), current) == pressure;
        }

        private boolean pathCurrent(long now, Hop hop, GasStack candidate) {
            if (reset || !outlet.current(version)) {
                return false;
            }

            if (!hop.driven && !intake) {
                return isBoundaryOpen(now, candidate);
            }

            for (Hop link = hop; link.next != null; link = link.next) {
                GasTransferEdge edge = link.edge;
                if (edge == null) {
                    return false;
                }

                LocalGasNode near = edge.other(link.from);
                Hop next = link.next;
                if (near == null || near.contents() != next.from.contents() || !canRelay(next.from, next.pressure) || !matchesRelay(now, edge, near, link, next, candidate)) {
                    return false;
                }
            }

            return isBoundaryOpen(now, candidate);
        }

        private void refillIntake(long now, Hop pipe, GasStack candidate) {
            GasBoundaryEdge mouth = (GasBoundaryEdge) outlet;
            AtmosphereState sample = mouth.sampleIntake();
            GasPressureCompartment stock = pipe.from.contents();
            if (sample == null || stock.getStoredAmount() + 1 != direction.amount(stock.getVolume(), pipe.pressure) || !pathCurrent(now, pipe, candidate)) {
                return;
            }

            mouth.refillRemainder(now, pipe.from, sample, () -> pathCurrent(now, pipe, candidate), (gas, count) -> {
                for (Hop link = pipe; link != null && link.edge != null; link = link.next) {
                    link.edge.recordDelivery(now, link.from, gas, count);
                }
            });
        }

        private boolean canRelay(LocalGasNode node, double pressure) {
            GasPressureCompartment stock = node.contents();
            GasStack held = stock.getGasStack();
            return direction.canRelay(stock.getStoredAmount(), stock.getVolume(), pressure) && (held.isEmpty() || gas != null && GasStack.isSameGasSameComponents(held, gas));
        }

        private GasStack watch(LocalGasNode node) {
            GasStack previous = watched.get(node);
            if (previous != null) {
                return previous;
            }

            GasStack held = node.contents().getGasStack();
            watched.put(node, held);
            observers.computeIfAbsent(node, ignored -> new LinkedHashSet<>()).add(this);
            return held;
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

            if (!canRelay(first, path.pressure)) {
                return;
            }

            paths.addLast(path);
        }

        private boolean matchesRelay(long now, GasTransferEdge edge, LocalGasNode near, Hop hop, Hop next, GasStack candidate) {
            RelayPressure current = relayPressure(now, edge, near, hop.from, next.pressure, candidate);
            return current != null && current.targetPa == hop.pressure;
        }

        private @Nullable RelayPressure relayPressure(long now, GasTransferEdge edge, LocalGasNode near, LocalGasNode far, double localPressure, @Nullable GasStack candidate) {
            LocalGasNode source = direction == GasBoundaryFlow.FILL ? near : far;
            if (!edge.admitsRelay(source, candidate)) {
                return null;
            }

            if (!edge.hasDrive()) {
                return new RelayPressure(localPressure, 0);
            }

            if (!fixedBoundary) {
                return null;
            }

            TailDrive drive = edge.quoteRelay(now, source, candidate, direction);
            if (drive == null) {
                return null;
            }

            double targetPa = direction == GasBoundaryFlow.FILL ? reference(direction, far.contents(), drive.supplyPressure(localPressure)) : drive.drainFloor(localPressure);
            if (targetPa < 0) {
                return null;
            }

            return new RelayPressure(targetPa, drive.pressureRisePa());
        }

        private void inspectContact(long now, ScheduledEdge scheduled, LocalGasNode downstream, Hop path) {
            if (!(scheduled instanceof GasTransferEdge edge)) {
                return;
            }

            LocalGasNode upstream = edge.other(downstream);
            if (upstream == null || upstream.owner == null && upstream.storagePosition == null || upstream.inventory.getPressureModel() != PressureModel.VARIABLE) {
                return;
            }

            if (finiteReceiver != null && upstream.owner == null && upstream.access().identifiesSameCompartment(finiteReceiver.access())) {
                return;
            }

            RelayPressure quote = relayPressure(now, edge, downstream, upstream, path.pressure, gas);
            if (quote == null) {
                return;
            }

            double expected = quote.targetPa;
            GasPressureCompartment stock = upstream.contents();
            watch(PipeFairnessFrontier.representative(upstream));
            long amount = stock.getStoredAmount();
            long volume = stock.getVolume();
            boolean driven = path.driven || edge.hasDrive();
            boolean relay = direction.canRelay(amount, volume, expected);
            if (relay && upstream.owner == null) {
                return;
            }

            if (!relay) {
                GasPressureCompartment adjacent = downstream.contents();
                if (intake && !driven || !direction.hasTail(amount, volume, adjacent.getStoredAmount(), adjacent.getVolume(), expected, quote.risePa)) {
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
            }

            Hop next = new Hop(edge, upstream, path, expected, driven);
            if (relay) {
                addRelay(next);
                return;
            }

            delivery = next;
        }
    }

    private record RelayPressure(double targetPa, long risePa) {
    }

    private record Hop(@Nullable GasTransferEdge edge, LocalGasNode from, @Nullable Hop next, double pressure, boolean driven) {
    }
}
