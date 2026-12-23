package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.atmosphere.AtmosphereState;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment.PressureModel;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.ScheduledEdge;
import net.ty.createcraftedbeginning.gas.network.segment.PipePressurePlan.Stock;
import net.ty.createcraftedbeginning.gas.network.segment.StraightPipeSpans.Span;
import net.ty.createcraftedbeginning.gas.network.segment.atmosphere.AtmosphericSource;
import net.ty.createcraftedbeginning.gas.network.segment.routing.GasDevicePath;
import net.ty.createcraftedbeginning.gas.network.segment.routing.GasDevicePath.PathQuote;
import net.ty.createcraftedbeginning.gas.storage.GasTank.PipeTank;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferEndpoint;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.NavigableSet;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PipeAtmosphericDemand {
    private static final int SEARCH_CHECKS_PER_TICK = 64;
    private static final int REMAINDER_CHECKS_PER_TICK = 32;
    private static final long MINIMUM_VOLUME_UNIT_PA = Math.ceilDiv(GasPressure.REFERENCE_PRESSURE_PA, LocalGasExchange.HALF_PIPE_LITERS);
    private final Map<GasBoundaryEdge, Search> mouths = new IdentityHashMap<>();
    private final PipeSearchObservers<Search> observers = new PipeSearchObservers<>();
    private final ArrayDeque<Search> searches = new ArrayDeque<>();
    private final ArrayDeque<Search> deferredPaths = new ArrayDeque<>();
    private final Set<Contact> remainders = new HashSet<>();
    private final NavigableSet<Search> readyMouths = new TreeSet<>(Comparator.comparingLong(search -> search.turn));
    private final Set<GasPressureCompartment> filledThisTick = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Consumer<ScheduledEdge> wake;
    private long turnSequence;
    private long exchangeRound;

    PipeAtmosphericDemand(Consumer<ScheduledEdge> wake) {
        this.wake = wake;
    }

    static boolean canFill(GasPressureTransferEndpoint source, GasPressureTransferEndpoint receiver) {
        return GasPressureTransferService.transferPassive(source, receiver, 1, GasAction.SIMULATE).transferableAmount() == 1;
    }

    static double equilibriumTransfer(long sourceAmount, long sourceVolume, long targetAmount, long targetVolume) {
        return ((double) sourceAmount * targetVolume - (double) targetAmount * sourceVolume) / ((double) sourceVolume + targetVolume);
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
            search.enqueue(searches);
            return false;
        }

        return search.allowsIntake(now);
    }

    boolean hasWork() {
        return !searches.isEmpty() || !deferredPaths.isEmpty() || !readyMouths.isEmpty();
    }

    int tick(long now) {
        filledThisTick.clear();
        while (!deferredPaths.isEmpty()) {
            searches.addLast(deferredPaths.removeFirst());
        }

        int checks;
        for (checks = 0; checks < SEARCH_CHECKS_PER_TICK && !searches.isEmpty(); checks++) {
            Search search = searches.removeFirst();
            if (!search.advance(now)) {
                continue;
            }

            search.enqueue(searches);
        }

        exchangeRound++;
        int remainderChecks;
        for (remainderChecks = 0; remainderChecks < REMAINDER_CHECKS_PER_TICK && !readyMouths.isEmpty(); remainderChecks++) {
            Search search = readyMouths.removeFirst();
            Contact contact = search.pendingRemainders.removeFirst();
            remainders.remove(contact);
            search.turn = ++turnSequence;
            if (!search.pendingRemainders.isEmpty()) {
                readyMouths.add(search);
            }

            refill(contact, now);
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
        LocalGasNode first = node.representative();
        if (node == first) {
            return;
        }

        invalidateObservers(first);
    }

    void inventoryChanged(LocalGasNode node, long now) {
        updateObservers(node, now);
        LocalGasNode first = node.representative();
        if (node == first) {
            return;
        }

        updateObservers(first, now);
    }

    boolean offerRemainder(GasTransferEdge edge, LocalGasNode source, LocalGasNode target) {
        if (source.owner == null || target.owner == null && target.storagePosition == null) {
            return false;
        }

        Set<Search> watching = observers.at(source.representative());
        if (watching.isEmpty()) {
            return false;
        }

        Contact contact = new Contact(edge, source, target);
        boolean unique = watching.size() == 1;
        for (Search search : watching) {
            if (!search.offerRemainder(contact, unique)) {
                continue;
            }

            return true;
        }

        return false;
    }

    private void invalidateObservers(LocalGasNode node) {
        for (Search search : observers.at(node)) {
            search.invalidate();
        }
    }

    private void updateObservers(LocalGasNode node, long now) {
        Set<Search> watching = observers.at(node);
        if (watching.isEmpty()) {
            return;
        }

        GasStack held = node.contents().getGasStack();
        for (Search search : watching) {
            search.inventoryChanged(node, held, now);
        }
    }

    private void refill(Contact contact, long now) {
        GasTransferEdge edge = contact.edge;
        boolean crossed = edge.crossedPassage(now);
        if (crossed && (edge.reducingTick == now || !edge.directional() || edge.hasDrive() || edge.deliveredTo != contact.to || edge.readyBatch != null)) {
            return;
        }

        Set<Search> watching = observers.at(contact.from.representative());
        if (watching.isEmpty()) {
            return;
        }

        GasPressureCompartment stock = contact.to.contents();
        if (filledThisTick.contains(stock)) {
            return;
        }

        for (Search search : watching) {
            if (search.dirty || edge.passageCeilingPa() < search.supply.pressurePa()) {
                continue;
            }

            if (crossed) {
                if (!search.needsPassageRecheck(contact, stock)) {
                    continue;
                }

                wake.accept(edge);
                return;
            }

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
        private final AtmosphereState supply;
        private final GasStack gas;
        private final GasPressureTransferEndpoint source;
        private final LinkedHashMap<LocalGasNode, Watch> watched = new LinkedHashMap<>();
        private final Map<LocalGasNode, Visit> visited = new IdentityHashMap<>();
        private final Map<GasTransferEdge, SupplyRoute> demandPath = new IdentityHashMap<>();
        private final ArrayDeque<Contact> pendingRemainders = new ArrayDeque<>(1);
        private long turn;
        private final LinkedHashSet<Demand> waiting = new LinkedHashSet<>();
        private final LinkedHashSet<Demand> blocked = new LinkedHashSet<>();
        private final ArrayDeque<Visit> visits = new ArrayDeque<>();
        private final ArrayDeque<Visit> priming = new ArrayDeque<>(1);
        private @Nullable Demand demand;
        private @Nullable Demand resuming;
        private @Nullable Visit resumeStep;
        private @Nullable Demand waking;
        private int retries;
        private @Nullable Visit settledReceiver;
        private @Nullable GasPressureCompartment filling;
        private boolean scanning;
        private boolean settling;
        private boolean canResume;
        private boolean simpleIntake;
        private @Nullable GasTransferEdge intakeValve;
        private boolean dirty = true;
        private boolean queued;

        private Search(GasBoundaryEdge mouth, AtmosphereState atmosphere) {
            this.mouth = mouth;
            this.atmosphere = atmosphere;
            gas = new GasStack(atmosphere.gas(), 1);
            long supplyPressurePa = mouth.pipeSupplyPressure(atmosphere);
            supply = supplyPressurePa == atmosphere.pressurePa() ? atmosphere : new AtmosphereState(atmosphere.gas(), supplyPressurePa);
            source = AtmosphericSource.at(supply, supplyPressurePa);
        }

        private boolean includeIntakePipe(LocalGasNode node) {
            PipePageRuntime page = node.owner;
            if (page == null || page.smartGate() != null || page.storage.junction() && !node.elbow) {
                return false;
            }

            if (!page.storage.valve()) {
                return true;
            }

            GasTransferEdge passage = GatedPipeLine.passage(node, !node.upperHalf);
            if (passage == null || !passage.passiveCheckValve() || intakeValve != null && intakeValve != passage) {
                return false;
            }

            intakeValve = passage;
            return true;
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

        private boolean allowsIntake(long now) {
            Demand current = demand;
            if (dirty || current == null) {
                return false;
            }

            if (!current.draws(now)) {
                endDemand();
                return false;
            }

            if (dirty || demand != current) {
                return false;
            }

            if (!scanning && !visits.isEmpty()) {
                scanning = true;
                enqueue(searches);
            }

            return true;
        }

        private void endDemand() {
            Visit receiver = settledReceiver;
            if (!canResume || dirty || receiver == null || !remainsSettled(receiver)) {
                invalidate();
                return;
            }

            clearDemand();
            settling = true;
        }

        private void clearDemand() {
            demand = null;
            resuming = null;
            resumeStep = null;
            waking = null;
            scanning = false;
            retries = 0;
            demandPath.clear();
            waiting.clear();
            blocked.clear();
        }

        private boolean remainsSettled(Visit receiver) {
            Contact outlet = receiver.incoming;
            return outlet != null && outlet.isOpen(gas) && !dirty && isSettledStorage(receiver.first) && !dirty;
        }

        private void invalidate() {
            dirty = true;
            demand = null;
            resuming = null;
            resumeStep = null;
            enqueue(searches);
        }

        private void enqueue(ArrayDeque<Search> queue) {
            if (queued) {
                return;
            }

            queue.addLast(this);
            queued = true;
        }

        private boolean advance(long now) {
            queued = false;
            Demand pending = resuming;
            if (pending != null) {
                try {
                    advanceRecovery(pending, now);
                }
                catch (RuntimeException | Error failure) {
                    invalidate();
                    throw failure;
                }

                return resuming != null;
            }

            if (dirty) {
                if (observers.removeFirst(this, watched)) {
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
                priming.clear();
                clearDemand();
                settledReceiver = null;
                settling = false;
                canResume = true;
                simpleIntake = mouth.isOpenPipeMouth();
                intakeValve = null;
                dirty = false;
                add(mouth.pipe(), null, null);
            }

            Demand owner = waking;
            if (owner != null) {
                Visit link = owner.wakeStep;
                if (link.parent == null) {
                    waking = null;
                }
                else {
                    owner.wakeStep = link.parent;
                }

                Contact incoming = link.incoming;
                if (incoming != null) {
                    if (link.driven == null) {
                        registerContact(incoming, owner);
                    }

                    wake.accept(incoming.edge);
                }

                return hasPendingWork();
            }

            if ((!scanning || visits.isEmpty()) && (retries > 0 || !waiting.isEmpty())) {
                Demand candidate;
                if (retries > 0) {
                    retries--;
                    candidate = blocked.removeFirst();
                }
                else {
                    candidate = waiting.removeFirst();
                }

                if (candidate.draws(now) && !dirty) {
                    activate(candidate);
                }

                return hasPendingWork();
            }

            Visit visit = visits.peekFirst();
            if (visit == null) {
                return false;
            }

            if (visit.index >= visit.end.edges.size()) {
                if (visit.end == visit.last) {
                    visits.removeFirst();
                    if (visits.isEmpty() && !priming.isEmpty()) {
                        visits.addLast(priming.removeFirst());
                    }

                    if (!visits.isEmpty()) {
                        return true;
                    }

                    if (demand != null || settling || settledReceiver == null) {
                        return hasPendingWork();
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
                advanceContact(now, visit, contact);
            }
            else if (!settling && edge instanceof GasBoundaryEdge receiver && receiver.acceptsAtmosphericDemand()) {
                testDemand(receiver, visit, visit.end, now);
            }

            return dirty || waking != null || !visits.isEmpty();
        }

        private boolean hasPendingWork() {
            return dirty || waking != null || retries > 0 || !waiting.isEmpty() || scanning && !visits.isEmpty();
        }

        private void advanceRecovery(Demand candidate, long now) {
            Visit link = resumeStep;
            if (link == null) {
                if (!atmosphere.equals(mouth.sampleIntake()) || dirty) {
                    invalidate();
                    return;
                }

                resumeStep = candidate.route;
                return;
            }

            Visit relay = visited.get(link.first);
            Contact incoming = link.incoming;
            if (relay == null || relay.last != link.last || !Objects.equals(relay.incoming, incoming)) {
                invalidate();
                return;
            }

            if (incoming != null && !incoming.isOpen(gas) || dirty || cannotRelayAtmosphericGas(link.first.contents())) {
                invalidate();
                return;
            }

            Visit parent = link.parent;
            if (parent != null) {
                resumeStep = parent;
                return;
            }

            Visit receiver = settledReceiver;
            if (receiver == null || !candidate.draws(now) || dirty) {
                endDemand();
                return;
            }

            resuming = null;
            resumeStep = null;
            activate(candidate);
            enqueue(deferredPaths);
        }

        private void add(LocalGasNode node, @Nullable Visit parent, @Nullable Contact incoming) {
            Span span = node.span();
            LocalGasNode first = span == null ? node : span.first();
            if (visited.containsKey(first)) {
                return;
            }

            registerVisit(first, span, parent, incoming, null);
        }

        private void registerVisit(LocalGasNode first, @Nullable Span span, @Nullable Visit parent, @Nullable Contact incoming, @Nullable Supply driven) {
            LocalGasNode last = span == null ? first : span.last();
            if (simpleIntake && (driven != null || !includeIntakePipe(first) || first != last && !includeIntakePipe(last))) {
                simpleIntake = false;
            }

            GasPressureCompartment stock = first.contents();
            boolean compatible = accepts(stock);
            Watch firstWatch = watch(first);
            boolean knownPipe = firstWatch.compatible != null;
            firstWatch.compatible = compatible;
            firstWatch.amount = stock.getStoredAmount();
            if (last != first) {
                Watch lastWatch = watch(last);
                lastWatch.compatible = compatible;
                lastWatch.amount = firstWatch.amount;
            }

            long pressurePa = driven == null ? supply.pressurePa() : driven.state.pressurePa();
            if (driven != null && knownPipe && (firstWatch.hasSupply(pressurePa) || parent != null && parent.contains(first))) {
                return;
            }

            long volume = stock.getVolume();
            if (!compatible || !firstWatch.trackSupply(pressurePa, volume, driven != null)) {
                canResume = false;
                return;
            }

            Visit visit = new Visit(first, last, parent, incoming, driven);
            if (driven == null) {
                visited.put(first, visit);
            }

            if (!Stock.canRelay(firstWatch.amount, volume, pressurePa)) {
                canResume = false;
                if (parent != null) {
                    priming.addLast(visit);
                    return;
                }
            }

            visits.addLast(visit);
        }

        private Watch watch(LocalGasNode node) {
            Watch existing = watched.get(node);
            if (existing != null) {
                return existing;
            }

            Watch watch = new Watch();
            observers.register(this, watched, node, watch);
            return watch;
        }

        private void testDemand(ScheduledEdge edge, Visit route, LocalGasNode receiver, long now) {
            Watch target = watch(receiver);
            Demand candidate = new Demand(edge, route, target, receiver);
            target.addReceiver(candidate);
            if (route.driven == null && settledReceiver == null && edge instanceof GasTransferEdge contact && !contact.hasDrive() && isSettledStorage(receiver)) {
                settledReceiver = new Visit(receiver, receiver, route, new Contact(contact, candidate.from, receiver));
            }
            else {
                canResume = false;
            }

            if (!candidate.draws(now) || dirty) {
                return;
            }

            canResume = false;
            activate(candidate);
        }

        private void activate(Demand candidate) {
            if (demand == null) {
                demand = candidate;
            }

            candidate.active = true;
            waking = candidate;
            candidate.wakeStep = candidate.route;
            wake.accept(mouth);
            ScheduledEdge edge = candidate.edge;
            wake.accept(edge);
            if (candidate.route.driven != null || !(edge instanceof GasTransferEdge outlet) || outlet.hasDrive()) {
                return;
            }

            registerContact(new Contact(outlet, candidate.from, candidate.receiver), candidate);
        }

        private @Nullable Demand routeFor(Contact contact) {
            SupplyRoute route = demandPath.get(contact.edge);
            if (route == null || !route.owner.active || !route.contact.equals(contact)) {
                return null;
            }

            return route.owner;
        }

        private boolean isPassiveTankRoute(@Nullable Demand owner) {
            return owner != null && owner == demand && owner.active && !dirty && !settling && simpleIntake && owner.route.driven == null
                && supply.pressurePa() == GasPressure.REFERENCE_PRESSURE_PA && owner.receiver.ordinaryTank
                && owner.edge instanceof GasTransferEdge end && end.directStorage();
        }

        private boolean offerRemainder(Contact contact, boolean unique) {
            if (dirty) {
                return false;
            }

            Demand owner = routeFor(contact);
            if (owner == null && !canRefillBranch(contact)) {
                return false;
            }

            if (unique && isPassiveTankRoute(owner) && deferRemainder(contact)) {
                return true;
            }

            queueRemainder(contact);
            return true;
        }

        private boolean deferRemainder(Contact contact) {
            Watch from = watched.get(contact.from.representative());
            if (from == null || from.passiveCeiling == Long.MAX_VALUE) {
                return false;
            }

            Watch to = watched.get(contact.to.representative());
            if (to == null) {
                return false;
            }

            Watch blockedAt;
            if (from.amount < from.passiveCeiling) {
                blockedAt = from;
            }
            else if (to.amount >= to.passiveCeiling) {
                blockedAt = to;
            }
            else {
                return false;
            }

            blockedAt.deferred = contact;
            blockedAt.deferredRound = exchangeRound;
            return true;
        }

        private void queueRemainder(Contact contact) {
            if (!remainders.add(contact)) {
                return;
            }

            pendingRemainders.addLast(contact);
            if (pendingRemainders.size() != 1) {
                return;
            }

            if (turn == 0) {
                turn = ++turnSequence;
            }

            readyMouths.add(this);
        }

        private void registerContact(Contact contact, Demand owner) {
            SupplyRoute route = demandPath.get(contact.edge);
            if (route == null || !route.owner.active) {
                demandPath.put(contact.edge, new SupplyRoute(contact, owner));
            }

            long pressurePa = supply.pressurePa();
            if (pressurePa >= MINIMUM_VOLUME_UNIT_PA) {
                return;
            }

            GasPressureCompartment from = contact.from.contents();
            if (from.getStoredAmount() != 0 || !isRelayAmount(0, from.getVolume()) || GasPressure.amount(contact.to.contents().getVolume(), pressurePa) == 0) {
                return;
            }

            queueRemainder(contact);
        }

        private void inventoryChanged(LocalGasNode node, GasStack held, long now) {
            if (dirty) {
                return;
            }

            Watch watch = watched.get(node);
            Boolean compatible = watch.compatible;
            if (compatible != null && compatible != accepts(held)) {
                invalidate();
                return;
            }

            GasPressureCompartment stock = node.contents();
            long previous = watch.amount;
            long amount = stock.getStoredAmount();
            watch.amount = amount;
            boolean pipeChanged = compatible != null && previous != amount;
            if (pipeChanged) {
                canResume = false;
                if (watch.reachabilityChanged(previous)) {
                    invalidate();
                    return;
                }

                Contact deferred = watch.deferred;
                if (deferred != null && watch.deferredRound == exchangeRound && previous < watch.passiveCeiling != amount < watch.passiveCeiling) {
                    watch.deferred = null;
                    if (isPassiveTankRoute(routeFor(deferred)) && !deferRemainder(deferred)) {
                        queueRemainder(deferred);
                    }
                }
            }

            if (resuming != null) {
                if (pipeChanged) {
                    invalidate();
                }

                return;
            }

            Demand current = demand;
            if (current != null) {
                if (current.receiverWatch == watch && !current.draws(now)) {
                    endDemand();
                    return;
                }

                if (!blocked.isEmpty() && pipeChanged && !cannotRelayAtmosphericGas(stock)) {
                    Visit relay = visited.get(node.representative());
                    if (relay != null && (relay.incoming == null || demandPath.containsKey(relay.incoming.edge))) {
                        retries = blocked.size();
                        enqueue(searches);
                    }
                }

                for (Demand candidate = watch.firstReceiver; candidate != null; candidate = candidate.nextReceiver) {
                    if (candidate == current) {
                        continue;
                    }

                    boolean draws = candidate.draws(now);
                    if (dirty) {
                        return;
                    }

                    if (!draws) {
                        candidate.active = false;
                        continue;
                    }

                    if (candidate.active) {
                        continue;
                    }

                    waiting.add(candidate);
                    enqueue(searches);
                }

                return;
            }

            if (settling && pipeChanged && stock != filling) {
                long volume = stock.getVolume();
                if (isRelayAmount(previous, volume) || isRelayAmount(amount, volume) || stock == mouth.pipe().contents() && isLastInletUnit(stock)) {
                    invalidate();
                    return;
                }
            }

            for (Demand candidate = watch.firstReceiver; candidate != null; candidate = candidate.nextReceiver) {
                boolean draws = candidate.draws(now);
                if (!draws && !candidate.settlementChanged(node)) {
                    continue;
                }

                Visit receiver = settledReceiver;
                if (draws && canResume && settling && !dirty && receiver != null && receiver.first == node && visits.isEmpty() && filling == null) {
                    settling = false;
                    resuming = candidate;
                    enqueue(searches);
                    return;
                }

                invalidate();
                return;
            }
        }

        private boolean isSettledStorage(LocalGasNode node) {
            GasPressureCompartment stock = node.contents();
            long pressurePa = supply.pressurePa();
            return node.storagePosition != null && stock.getPressureModel() == PressureModel.VARIABLE && stock.getStoredAmount() == GasPressure.amount(stock.getVolume(), pressurePa) && matchesGas(stock) && node.access().simulateFillAmount(gas, 1, pressurePa) == 1;
        }

        private boolean isLastInletUnit(GasPressureCompartment stock) {
            return matchesGas(stock) && GasPressure.amount(stock.getVolume(), supply.pressurePa()) - stock.getStoredAmount() == 1;
        }

        private boolean canRefillBranch(Contact contact) {
            if (!settling || contact.to.owner == null || contact.edge.hasDrive() || contact.edge.passageCeilingPa() < supply.pressurePa() || !visited.containsKey(contact.from.representative())) {
                return false;
            }

            GasPressureCompartment stock = contact.to.contents();
            return matchesGas(stock) && !cannotRefillRemainder(contact.from.contents(), stock);
        }

        private void advanceContact(long now, Visit from, GasTransferEdge edge) {
            LocalGasNode target = edge.atmospherePeer(from.end, gas);
            if (target == null) {
                canResume = false;
                return;
            }

            boolean driven = edge.hasDrive() || edge.passageCeilingPa() < supply.pressurePa();
            if (!settling && (driven || target.storagePosition != null)) {
                testDemand(edge, from, target, now);
            }

            if (dirty || target.owner == null || settling && driven) {
                return;
            }

            if (driven || from.driven != null) {
                advanceSupply(now, from, edge, target);
                return;
            }

            Span span = target.span();
            LocalGasNode first = span == null ? target : span.first();
            if (visited.containsKey(first)) {
                return;
            }

            Contact contact = new Contact(edge, from.end, target);
            if (!settling) {
                registerVisit(first, span, from, contact, null);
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

        private void advanceSupply(long now, Visit from, GasTransferEdge edge, LocalGasNode target) {
            Supply upstream = from.driven;
            long inletPa = upstream == null ? supply.pressurePa() : upstream.state.pressurePa();
            long pressurePa = Math.min(inletPa, edge.passageCeilingPa());
            if (edge.hasDrive()) {
                GasDevicePath path = edge.settlementPath();
                PathQuote quote = path == null ? null : path.quotePath(now, gas);
                if (quote == null || dirty) {
                    return;
                }

                pressurePa = Math.min(quote.ceiling(), inletPa + quote.pressureRisePa());
            }

            Span span = target.span();
            LocalGasNode first = span == null ? target : span.first();
            if (edge.pumpStage() == null || !edge.pumpStage().feedsStage()) {
                pressurePa = Math.min(pressurePa, first.contents().getMaxPressurePa());
            }

            if (pressurePa == 0) {
                return;
            }

            if (upstream == null || pressurePa != inletPa) {
                AtmosphereState state = new AtmosphereState(atmosphere.gas(), pressurePa);
                upstream = new Supply(state, AtmosphericSource.at(state, pressurePa));
            }

            registerVisit(first, span, from, new Contact(edge, from.end, target), upstream);
        }

        private boolean fillBranch(long now, Visit branch) {
            LocalGasNode target = branch.first;
            GasPressureCompartment stock = target.contents();
            filling = stock;
            try {
                return mouth.refillRemainder(now, target, atmosphere, true, () -> {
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
                }, (transferred, amount) -> branch.recordDelivery(now, transferred, amount, true)) > 0;
            }
            finally {
                filling = null;
            }
        }

        private boolean needsPassageRecheck(Contact contact, GasPressureCompartment stock) {
            if (settling) {
                return canRefillBranch(contact);
            }

            return routeFor(contact) != null && !cannotRefillRemainder(contact.from.contents(), stock);
        }

        private boolean refill(Contact contact, GasPressureCompartment stock, long now) {
            Visit from = visited.get(contact.from.representative());
            if (from == null) {
                return false;
            }

            if (settling) {
                if (!canRefillBranch(contact) || !fillBranch(now, new Visit(contact.to, contact.to, from, contact))) {
                    return false;
                }

                if (!dirty && !cannotRelayAtmosphericGas(stock)) {
                    add(contact.to, from, contact);
                    enqueue(searches);
                }

                return true;
            }

            Demand owner = routeFor(contact);
            if (owner == null || cannotRefillRemainder(contact.from.contents(), stock) || !canSettle(owner, contact, stock, from, now)) {
                return false;
            }

            boolean wakeTransit = !isPassiveTankRoute(owner);
            return mouth.refillRemainder(now, contact.to, atmosphere, wakeTransit, () -> canSettle(owner, contact, stock, from, now), (transferred, amount) -> {
                contact.edge.recordDelivery(now, contact.to, transferred, amount);
                from.recordDelivery(now, transferred, amount, wakeTransit);
            }) > 0;
        }

        private boolean canSettle(Demand owner, Contact contact, GasPressureCompartment stock, Visit from, long now) {
            if (dirty || !owner.active || !owner.draws(now) || dirty || filledThisTick.contains(stock) || contact.to.contents() != stock || contact.edge.atmospherePeer(contact.from, gas) != contact.to || cannotRefillRemainder(contact.from.contents(), stock)) {
                return false;
            }

            if (!pathAllows(from, true)) {
                blocked.add(owner);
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

        private boolean isRelayAmount(long amount, long volume) {
            long pressurePa = supply.pressurePa();
            return Stock.canRelay(amount, volume, pressurePa);
        }

        private boolean cannotRelayAtmosphericGas(GasPressureCompartment stock) {
            long amount = stock.getStoredAmount();
            return !isRelayAmount(amount, stock.getVolume()) || amount > 0 && !matchesGas(stock);
        }

        private boolean cannotRefillRemainder(GasPressureCompartment from, GasPressureCompartment to) {
            if (from == to || to.getPressureModel() != PressureModel.VARIABLE || cannotRelayAtmosphericGas(from)) {
                return true;
            }

            long targetVolume = to.getVolume();
            long targetAmount = to.getStoredAmount();
            if (targetAmount >= GasPressure.amount(targetVolume, supply.pressurePa()) || !accepts(to)) {
                return true;
            }

            long sourceVolume = from.getVolume();
            double ideal = equilibriumTransfer(from.getStoredAmount(), sourceVolume, targetAmount, targetVolume);
            return !(Math.abs(ideal) < 1);
        }

        private static final class Watch {
            private @Nullable Boolean compatible;
            private long amount;
            private long passiveCeiling = Long.MAX_VALUE;
            private @Nullable Contact deferred;
            private long deferredRound;
            private @Nullable Reach supplies;
            private @Nullable Demand firstReceiver;
            private @Nullable Demand lastReceiver;

            private boolean hasSupply(long pressurePa) {
                for (Reach reach = supplies; reach != null; reach = reach.next) {
                    if (reach.pressurePa == pressurePa) {
                        return true;
                    }
                }

                return false;
            }

            private boolean trackSupply(long pressurePa, long volume, boolean driven) {
                long ceiling = GasPressure.minimumAmountForPressure(volume, pressurePa);
                if (driven) {
                    supplies = new Reach(pressurePa, ceiling, supplies);
                }
                else {
                    passiveCeiling = ceiling;
                }

                return amount <= ceiling;
            }

            private boolean reachabilityChanged(long previous) {
                if (previous > passiveCeiling != amount > passiveCeiling) {
                    return true;
                }

                for (Reach reach = supplies; reach != null; reach = reach.next) {
                    if (previous > reach.ceiling == amount > reach.ceiling) {
                        continue;
                    }

                    return true;
                }

                return false;
            }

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

        private record Reach(long pressurePa, long ceiling, @Nullable Reach next) {
        }

        private record SupplyRoute(Contact contact, Demand owner) {
        }

        private final class Demand {
            private final ScheduledEdge edge;
            private final Visit route;
            private final LocalGasNode from;
            private final Watch receiverWatch;
            private final LocalGasNode receiver;
            private Visit wakeStep;
            private boolean active;
            private @Nullable Demand nextReceiver;

            private Demand(ScheduledEdge edge, Visit route, Watch receiverWatch, LocalGasNode receiver) {
                this.edge = edge;
                this.route = route;
                this.receiverWatch = receiverWatch;
                this.receiver = receiver;
                wakeStep = route;
                from = route.end;
            }

            private boolean draws(long now) {
                Supply driven = route.driven;
                if (driven != null) {
                    return edge.drawsAtmosphere(now, from, driven.state, gas, driven.source);
                }

                return edge.drawsAtmosphere(now, from, supply, gas, source);
            }

            private boolean settlementChanged(LocalGasNode receiver) {
                if (route.driven != null || !(edge instanceof GasTransferEdge contact) || contact.hasDrive()) {
                    return false;
                }

                Visit current = settledReceiver;
                if (current == null) {
                    return contact.atmospherePeer(from, gas) == receiver && isSettledStorage(receiver);
                }

                Contact outlet = current.incoming;
                return outlet != null && outlet.edge == edge && !remainsSettled(current);
            }
        }
    }

    private record Supply(AtmosphereState state, GasPressureTransferEndpoint source) {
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
        private final @Nullable Supply driven;
        private LocalGasNode end;
        private int index;

        private Visit(LocalGasNode first, LocalGasNode last, @Nullable Visit parent, @Nullable Contact incoming) {
            this(first, last, parent, incoming, null);
        }

        private Visit(LocalGasNode first, LocalGasNode last, @Nullable Visit parent, @Nullable Contact incoming, @Nullable Supply driven) {
            this.first = first;
            this.last = last;
            this.driven = driven;
            this.parent = parent;
            this.incoming = incoming;
            end = first;
        }

        private boolean contains(LocalGasNode node) {
            for (Visit link = this; link != null; link = link.parent) {
                if (link.first == node) {
                    return true;
                }
            }

            return false;
        }

        private void recordDelivery(long now, GasStack gas, long amount, boolean wakeTransit) {
            for (Visit link = this; link != null && link.incoming != null; link = link.parent) {
                Contact contact = link.incoming;
                contact.edge.recordDelivery(now, contact.to, gas, amount, wakeTransit, wakeTransit);
            }
        }
    }
}
