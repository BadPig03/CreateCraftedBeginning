package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.atmosphere.AtmosphereState;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment.PressureModel;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.ScheduledEdge;
import net.ty.createcraftedbeginning.gas.network.segment.StraightPipeSpans.Span;
import net.ty.createcraftedbeginning.gas.network.segment.atmosphere.AtmosphericSource;
import net.ty.createcraftedbeginning.gas.storage.GasTank.PipeTank;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferEndpoint;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PipeAtmosphericDemand {
    private static final int SEARCH_CHECKS_PER_TICK = 64;
    private static final int REMAINDER_CHECKS_PER_TICK = 32;
    private final Map<GasBoundaryEdge, Search> mouths = new IdentityHashMap<>();
    private final Map<LocalGasNode, Set<Search>> observers = new IdentityHashMap<>();
    private final ArrayDeque<Search> searches = new ArrayDeque<>();
    private final LinkedHashSet<Contact> remainders = new LinkedHashSet<>();
    private final Set<GasPressureCompartment> filledThisTick = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Consumer<ScheduledEdge> wake;

    PipeAtmosphericDemand(Consumer<ScheduledEdge> wake) {
        this.wake = wake;
    }

    static boolean canFill(GasPressureTransferEndpoint source, GasPressureTransferEndpoint receiver) {
        return GasPressureTransferService.transferPassive(source, receiver, 1, GasAction.SIMULATE).transferableAmount() == 1;
    }

    boolean allows(GasBoundaryEdge mouth, AtmosphereState atmosphere, long now) {
        if (atmosphere.pressurePa() <= GasPressure.VACUUM_PA || atmosphere.gas().isEmpty()) {
            return false;
        }

        LocalGasNode pipe = mouth.pipe();
        if (pipe.owner == null) {
            return pipe.storagePosition != null && canFill(AtmosphericSource.at(atmosphere, atmosphere.pressurePa()), pipe.access());
        }

        Search search = mouths.get(mouth);
        if (search == null || !search.atmosphere.equals(atmosphere)) {
            retire(mouth);
            search = new Search(mouth, atmosphere);
            mouths.put(mouth, search);
            search.enqueue();
            return false;
        }

        return search.hasDemand(now);
    }

    boolean hasWork() {
        return !searches.isEmpty() || !remainders.isEmpty();
    }

    int tick(long now) {
        filledThisTick.clear();
        int checks;
        for (checks = 0; checks < SEARCH_CHECKS_PER_TICK && !searches.isEmpty(); checks++) {
            Search search = searches.removeFirst();
            if (!search.advance(now)) {
                continue;
            }

            search.enqueue();
        }

        int remainderChecks;
        for (remainderChecks = 0; remainderChecks < REMAINDER_CHECKS_PER_TICK && !remainders.isEmpty(); remainderChecks++) {
            refill(remainders.removeFirst(), now);
        }

        return checks + remainderChecks;
    }

    void retire(GasBoundaryEdge mouth) {
        Search previous = mouths.remove(mouth);
        if (previous == null) {
            return;
        }

        previous.invalidate();
    }

    void topologyChanged(LocalGasNode node) {
        invalidateObservers(node);
        LocalGasNode first = PipeFairnessFrontier.representative(node);
        if (node != first) {
            invalidateObservers(first);
        }
    }

    void inventoryChanged(LocalGasNode node, long now) {
        updateObservers(node, now);
        LocalGasNode first = PipeFairnessFrontier.representative(node);
        if (node != first) {
            updateObservers(first, now);
        }
    }

    void offerRemainder(GasTransferEdge edge, LocalGasNode source, LocalGasNode target) {
        if (source.owner == null || target.owner == null && target.storagePosition == null) {
            return;
        }

        Set<Search> watching = observers.get(PipeFairnessFrontier.representative(source));
        if (watching == null || watching.isEmpty()) {
            return;
        }

        Contact contact = new Contact(edge, source, target);
        for (Search search : watching) {
            if (!search.dirty && (contact.equals(search.demandPath.get(edge)) || search.canRefillBranch(contact))) {
                remainders.add(contact);
                return;
            }
        }
    }

    private void invalidateObservers(LocalGasNode node) {
        Set<Search> watching = observers.get(node);
        if (watching == null) {
            return;
        }

        for (Search search : watching) {
            search.invalidate();
        }
    }

    private void updateObservers(LocalGasNode node, long now) {
        Set<Search> watching = observers.get(node);
        if (watching == null) {
            return;
        }

        GasStack held = node.contents().getGasStack();
        for (Search search : watching) {
            search.inventoryChanged(node, held, now);
        }
    }

    private void refill(Contact contact, long now) {
        LocalGasNode representative = PipeFairnessFrontier.representative(contact.from);
        Set<Search> watching = observers.get(representative);
        if (watching == null) {
            return;
        }

        GasPressureCompartment stock = contact.to.contents();
        if (filledThisTick.contains(stock)) {
            return;
        }

        for (Search search : watching) {
            if (!search.refill(contact, stock, now)) {
                continue;
            }

            filledThisTick.add(stock);
            return;
        }
    }

    private final class Search {
        private final GasBoundaryEdge mouth;
        private final AtmosphereState atmosphere;
        private final GasStack gas;
        private final GasPressureTransferEndpoint source;
        private final LinkedHashMap<LocalGasNode, Watch> watched = new LinkedHashMap<>();
        private final Map<LocalGasNode, Visit> visited = new IdentityHashMap<>();
        private final Map<GasTransferEdge, Contact> demandPath = new IdentityHashMap<>();
        private final ArrayDeque<Visit> visits = new ArrayDeque<>();
        private @Nullable Demand demand;
        private @Nullable Visit pathToWake;
        private @Nullable Visit settledReceiver;
        private @Nullable GasPressureCompartment filling;
        private boolean blockedRemainder;
        private boolean settling;
        private boolean dirty = true;
        private boolean queued;

        private Search(GasBoundaryEdge mouth, AtmosphereState atmosphere) {
            this.mouth = mouth;
            this.atmosphere = atmosphere;
            gas = new GasStack(atmosphere.gas(), 1);
            source = AtmosphericSource.at(atmosphere, atmosphere.pressurePa());
        }

        private boolean accepts(GasStack held) {
            return held.isEmpty() || GasStack.isSameGasSameComponents(held, gas);
        }

        private boolean accepts(GasPressureCompartment stock) {
            if (stock instanceof PipeTank pipe) {
                return pipe.isEmpty() || pipe.matchesGas(gas);
            }

            return accepts(stock.getGasStack());
        }

        private boolean matchesGas(GasPressureCompartment stock) {
            if (stock instanceof PipeTank pipe) {
                return pipe.matchesGas(gas);
            }

            return GasStack.isSameGasSameComponents(stock.getGasStack(), gas);
        }

        private boolean hasDemand(long now) {
            Demand current = demand;
            if (dirty || current == null) {
                return false;
            }

            if (current.draws(now) && !dirty) {
                return true;
            }

            invalidate();
            return false;
        }

        private void invalidate() {
            dirty = true;
            demand = null;
            enqueue();
        }

        private void enqueue() {
            if (queued) {
                return;
            }

            searches.addLast(this);
            queued = true;
        }

        private boolean advance(long now) {
            queued = false;
            if (dirty) {
                if (!watched.isEmpty()) {
                    LocalGasNode old = watched.sequencedKeySet().removeFirst();
                    Set<Search> watching = observers.get(old);
                    watching.remove(this);
                    if (watching.isEmpty()) {
                        observers.remove(old);
                    }

                    return true;
                }

                if (mouths.get(mouth) != this) {
                    return false;
                }

                if (!atmosphere.equals(mouth.sampleIntake())) {
                    mouths.remove(mouth, this);
                    return false;
                }

                visited.clear();
                visits.clear();
                demandPath.clear();
                pathToWake = null;
                settledReceiver = null;
                blockedRemainder = false;
                settling = false;
                dirty = false;
                add(mouth.pipe(), null, null);
            }

            Visit link = pathToWake;
            if (link != null) {
                pathToWake = link.parent;
                Contact incoming = link.incoming;
                if (incoming != null) {
                    demandPath.put(incoming.edge, incoming);
                    wake.accept(incoming.edge);
                }

                return pathToWake != null;
            }

            Visit visit = visits.peekFirst();
            if (visit == null) {
                return false;
            }

            if (visit.index >= visit.end.edges.size()) {
                if (visit.end == visit.last) {
                    visits.removeFirst();
                    if (!visits.isEmpty()) {
                        return true;
                    }

                    if (settling || settledReceiver == null) {
                        return false;
                    }

                    settling = true;
                    visited.clear();
                    LocalGasNode inlet = mouth.pipe();
                    if (isLastInletUnit(inlet.contents())) {
                        fillBranch(now, new Visit(inlet, inlet, null, null));
                    }

                    if (!dirty && !cannotRelayAtmosphericGas(inlet.contents())) {
                        add(inlet, null, null);
                    }

                    return dirty || !visits.isEmpty();
                }

                visit.end = visit.last;
                visit.index = 0;
                return true;
            }

            ScheduledEdge edge = visit.end.edges.get(visit.index++);
            if (edge instanceof GasTransferEdge contact) {
                LocalGasNode peer = contact.atmospherePeer(visit.end, gas);
                if (peer != null) {
                    if (!contact.hasDrive() && peer.owner != null) {
                        advanceBranch(now, visit, contact, peer);
                    }
                    else if (!settling && (contact.hasDrive() || peer.storagePosition != null)) {
                        testDemand(contact, visit, peer, now);
                    }
                }
            }
            else if (!settling && edge instanceof GasBoundaryEdge receiver && receiver.acceptsAtmosphericDemand()) {
                testDemand(receiver, visit, visit.end, now);
            }

            return dirty || pathToWake != null || demand == null && !visits.isEmpty();
        }

        private void add(LocalGasNode node, @Nullable Visit parent, @Nullable Contact incoming) {
            Span span = node.span();
            LocalGasNode first = span == null ? node : span.first();
            if (visited.containsKey(first)) {
                return;
            }

            registerVisit(first, span, parent, incoming);
        }

        private void registerVisit(LocalGasNode first, @Nullable Span span, @Nullable Visit parent, @Nullable Contact incoming) {
            LocalGasNode last = span == null ? first : span.last();
            GasPressureCompartment stock = first.contents();
            boolean compatible = accepts(stock);
            Watch firstWatch = watch(first);
            firstWatch.compatible = compatible;
            firstWatch.amount = stock.getStoredAmount();
            if (last != first) {
                Watch lastWatch = watch(last);
                lastWatch.compatible = compatible;
                lastWatch.amount = firstWatch.amount;
            }

            Visit visit = new Visit(first, last, parent, incoming);
            visited.put(first, visit);
            if (compatible) {
                visits.addLast(visit);
            }
        }

        private Watch watch(LocalGasNode node) {
            return watched.computeIfAbsent(node, key -> {
                observers.computeIfAbsent(key, ignored -> new LinkedHashSet<>()).add(this);
                return new Watch();
            });
        }

        private void testDemand(ScheduledEdge edge, Visit route, LocalGasNode receiver, long now) {
            Watch target = watch(receiver);
            Demand candidate = new Demand(edge, route, target);
            target.addReceiver(candidate);
            if (settledReceiver == null && edge instanceof GasTransferEdge contact && !contact.hasDrive() && isSettledStorage(receiver)) {
                settledReceiver = new Visit(receiver, receiver, route, new Contact(contact, candidate.from, receiver));
            }

            if (!candidate.draws(now) || dirty) {
                return;
            }

            demand = candidate;
            pathToWake = route;
            wake.accept(mouth);
            wake.accept(edge);
            if (edge instanceof GasTransferEdge outlet && !outlet.hasDrive()) {
                demandPath.put(outlet, new Contact(outlet, candidate.from, receiver));
            }
        }

        private void inventoryChanged(LocalGasNode node, GasStack held, long now) {
            if (dirty) {
                return;
            }

            Watch watch = watched.get(node);
            if (watch.compatible != null && watch.compatible != accepts(held)) {
                invalidate();
                return;
            }

            GasPressureCompartment stock = node.contents();
            long previous = watch.amount;
            long amount = stock.getStoredAmount();
            watch.amount = amount;
            Demand current = demand;
            if (current != null) {
                if (current.receiverWatch == watch && !current.draws(now)) {
                    invalidate();
                    return;
                }

                if (blockedRemainder && watch.compatible != null && previous != amount && !cannotRelayAtmosphericGas(stock)) {
                    Visit relay = visited.get(PipeFairnessFrontier.representative(node));
                    if (relay != null && (relay.incoming == null || demandPath.containsKey(relay.incoming.edge))) {
                        blockedRemainder = false;
                        wake.accept(current.edge);
                        pathToWake = current.route;
                        enqueue();
                    }
                }

                return;
            }

            if (settling && watch.compatible != null && previous != amount && stock != filling) {
                long ambient = GasPressure.amount(stock.getVolume(), atmosphere.pressurePa());
                if (previous == ambient || amount == ambient || stock == mouth.pipe().contents() && isLastInletUnit(stock)) {
                    invalidate();
                    return;
                }
            }

            for (Demand candidate = watch.firstReceiver; candidate != null; candidate = candidate.nextReceiver) {
                if (!candidate.draws(now) && !candidate.settlementChanged(node)) {
                    continue;
                }

                invalidate();
                return;
            }
        }

        private boolean isSettledStorage(LocalGasNode node) {
            GasPressureCompartment stock = node.contents();
            return node.storagePosition != null && stock.getPressureModel() == PressureModel.VARIABLE && !cannotRelayAtmosphericGas(stock) && node.access().simulateFillAmount(gas, 1, atmosphere.pressurePa()) == 1;
        }

        private boolean isLastInletUnit(GasPressureCompartment stock) {
            return matchesGas(stock) && GasPressure.amount(stock.getVolume(), atmosphere.pressurePa()) - stock.getStoredAmount() == 1;
        }

        private boolean canRefillBranch(Contact contact) {
            if (!settling || contact.to.owner == null || contact.edge.hasDrive() || !visited.containsKey(PipeFairnessFrontier.representative(contact.from))) {
                return false;
            }

            GasPressureCompartment stock = contact.to.contents();
            return matchesGas(stock) && !cannotRefillRemainder(contact.from.contents(), stock);
        }

        private void advanceBranch(long now, Visit from, GasTransferEdge edge, LocalGasNode target) {
            Span span = target.span();
            LocalGasNode first = span == null ? target : span.first();
            if (visited.containsKey(first)) {
                return;
            }

            Contact contact = new Contact(edge, from.end, target);
            if (!settling) {
                registerVisit(first, span, from, contact);
                return;
            }

            GasPressureCompartment stock = target.contents();
            if (cannotRelayAtmosphericGas(stock)) {
                if (!canRefillBranch(contact) || !fillBranch(now, new Visit(target, target, from, contact)) || dirty) {
                    return;
                }

                if (cannotRelayAtmosphericGas(stock)) {
                    from.index--;
                    return;
                }
            }

            add(target, from, contact);
        }

        private boolean fillBranch(long now, Visit branch) {
            LocalGasNode target = branch.first;
            GasPressureCompartment stock = target.contents();
            filling = stock;
            try {
                return mouth.refillRemainder(now, target, atmosphere, () -> {
                    Visit receiver = settledReceiver;
                    if (dirty || receiver == null || !pathAllows(receiver, false) || !isSettledStorage(receiver.first) || target.contents() != stock) {
                        return false;
                    }

                    Contact contact = branch.incoming;
                    Visit parent = branch.parent;
                    if (parent == null || contact == null) {
                        return !dirty && isLastInletUnit(stock);
                    }

                    return contact.isOpen(gas) && pathAllows(parent, true) && matchesGas(stock) && !cannotRefillRemainder(contact.from.contents(), stock) && !dirty;
                }, (transferred, amount) -> branch.recordDelivery(now, transferred, amount)) > 0;
            }
            finally {
                filling = null;
            }
        }

        private boolean refill(Contact contact, GasPressureCompartment stock, long now) {
            if (dirty) {
                return false;
            }

            Visit from = visited.get(PipeFairnessFrontier.representative(contact.from));
            if (from == null) {
                return false;
            }

            if (settling) {
                if (!canRefillBranch(contact) || !fillBranch(now, new Visit(contact.to, contact.to, from, contact))) {
                    return false;
                }

                if (!dirty && !cannotRelayAtmosphericGas(stock)) {
                    add(contact.to, from, contact);
                    enqueue();
                }

                return true;
            }

            return contact.equals(demandPath.get(contact.edge)) && !cannotRefillRemainder(contact.from.contents(), stock) && canSettle(contact, stock, from, now) && mouth.refillRemainder(now, contact.to, atmosphere, () -> canSettle(contact, stock, from, now), (transferred, amount) -> {
                contact.edge.recordDelivery(now, contact.to, transferred, amount);
                from.recordDelivery(now, transferred, amount);
            }) > 0;
        }

        private boolean canSettle(Contact contact, GasPressureCompartment stock, Visit from, long now) {
            if (!hasDemand(now) || filledThisTick.contains(stock) || contact.to.contents() != stock || contact.edge.atmospherePeer(contact.from, gas) != contact.to || cannotRefillRemainder(contact.from.contents(), stock)) {
                return false;
            }

            if (!pathAllows(from, true)) {
                blockedRemainder = true;
                return false;
            }

            return true;
        }

        private boolean pathAllows(Visit from, boolean requireAmbient) {
            for (Visit link = from; link != null; link = link.parent) {
                Contact incoming = link.incoming;
                if (incoming != null && !incoming.isOpen(gas)) {
                    return false;
                }

                GasPressureCompartment stock = link.first.contents();
                if (!accepts(stock) || requireAmbient && cannotRelayAtmosphericGas(stock)) {
                    return false;
                }
            }

            return !dirty;
        }

        private boolean cannotRelayAtmosphericGas(GasPressureCompartment stock) {
            return stock.getStoredAmount() != GasPressure.amount(stock.getVolume(), atmosphere.pressurePa()) || !matchesGas(stock);
        }

        private boolean cannotRefillRemainder(GasPressureCompartment from, GasPressureCompartment to) {
            if (from == to || to.getPressureModel() != PressureModel.VARIABLE || cannotRelayAtmosphericGas(from)) {
                return true;
            }

            long targetVolume = to.getVolume();
            long targetAmount = to.getStoredAmount();
            if (targetAmount >= GasPressure.amount(targetVolume, atmosphere.pressurePa()) || !accepts(to)) {
                return true;
            }

            long sourceVolume = from.getVolume();
            double ideal = ((double) from.getStoredAmount() * targetVolume - (double) targetAmount * sourceVolume) / ((double) sourceVolume + targetVolume);
            return !(Math.abs(ideal) < 1);
        }

        private static final class Watch {
            private @Nullable Boolean compatible;
            private long amount;
            private @Nullable Demand firstReceiver;
            private @Nullable Demand lastReceiver;

            private void addReceiver(Demand candidate) {
                if (lastReceiver == null) {
                    firstReceiver = candidate;
                }
                else {
                    lastReceiver.nextReceiver = candidate;
                }

                lastReceiver = candidate;
            }
        }

        private final class Demand {
            private final ScheduledEdge edge;
            private final Visit route;
            private final LocalGasNode from;
            private final Watch receiverWatch;
            private @Nullable Demand nextReceiver;

            private Demand(ScheduledEdge edge, Visit route, Watch receiverWatch) {
                this.edge = edge;
                this.route = route;
                this.receiverWatch = receiverWatch;
                from = route.end;
            }

            private boolean draws(long now) {
                return edge.drawsAtmosphere(now, from, atmosphere, gas, source);
            }

            private boolean settlementChanged(LocalGasNode receiver) {
                if (!(edge instanceof GasTransferEdge contact) || contact.hasDrive()) {
                    return false;
                }

                Visit current = settledReceiver;
                if (current == null) {
                    return contact.atmospherePeer(from, gas) == receiver && isSettledStorage(receiver);
                }

                return current.incoming != null && current.incoming.edge == edge && (!current.incoming.isOpen(gas) || !isSettledStorage(receiver));
            }
        }
    }

    private record Contact(GasTransferEdge edge, LocalGasNode from, LocalGasNode to) {
        private boolean isOpen(GasStack gas) {
            return edge.atmospherePeer(from, gas) == to;
        }
    }

    private static final class Visit {
        private final LocalGasNode first;
        private final LocalGasNode last;
        private final @Nullable Visit parent;
        private final @Nullable Contact incoming;
        private LocalGasNode end;
        private int index;

        private Visit(LocalGasNode first, LocalGasNode last, @Nullable Visit parent, @Nullable Contact incoming) {
            this.first = first;
            this.last = last;
            this.parent = parent;
            this.incoming = incoming;
            end = first;
        }

        private void recordDelivery(long now, GasStack gas, long amount) {
            for (Visit link = this; link != null && link.incoming != null; link = link.parent) {
                Contact contact = link.incoming;
                contact.edge.recordDelivery(now, contact.to, gas, amount);
            }
        }
    }
}
