package net.ty.createcraftedbeginning.gas.network.segment;

import it.unimi.dsi.fastutil.Hash;
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment.PressureModel;
import net.ty.createcraftedbeginning.gas.network.segment.GasTransferEdge.Relay;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.ScheduledEdge;
import net.ty.createcraftedbeginning.gas.network.segment.PipePressurePlan.Stock;
import net.ty.createcraftedbeginning.gas.network.segment.PipeTransferPath.Link;
import net.ty.createcraftedbeginning.gas.network.segment.StraightPipeSpans.Span;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PipeBoundarySettlement {
    private static final int WORK_PER_TICK = 32;
    private static final int INTAKE_TURN_STEPS = WORK_PER_TICK / 2;
    private final Map<ScheduledEdge, Search> outlets = new IdentityHashMap<>();
    private final Map<ScheduledEdge, Search> sources = new IdentityHashMap<>();
    private final PipeSearchObservers<Search> observers = new PipeSearchObservers<>();
    private final LinkedHashSet<Search> waiting = new LinkedHashSet<>();
    private final ReferenceLinkedOpenHashSet<Search> pending = new ReferenceLinkedOpenHashSet<>(Hash.DEFAULT_INITIAL_SIZE, Hash.FAST_LOAD_FACTOR);
    private final LinkedHashSet<Search> retry = new LinkedHashSet<>();
    private final ReferenceLinkedOpenHashSet<Search> rechecks = new ReferenceLinkedOpenHashSet<>(Hash.DEFAULT_INITIAL_SIZE, Hash.FAST_LOAD_FACTOR);

    void offer(GasTransferEdge edge, LocalGasNode from, LocalGasNode to) {
        offer(edge, from, to, from.owner == null);
    }

    void offer(GasBoundaryEdge edge, LocalGasNode pipe, boolean intake) {
        offer(edge, intake ? null : pipe, intake ? pipe : null, intake);
    }

    void retire(ScheduledEdge edge) {
        retire(outlets.remove(edge));
        retire(sources.remove(edge));
    }

    boolean hasWork() {
        return !waiting.isEmpty() || !pending.isEmpty() || !retry.isEmpty() || !rechecks.isEmpty();
    }

    int resume(long now) {
        int limit = pending.isEmpty() && retry.isEmpty() && rechecks.isEmpty() ? WORK_PER_TICK : WORK_PER_TICK / 2;
        int charged = 0;
        while (!waiting.isEmpty() && charged < limit) {
            advance(waiting.getFirst(), now);
            charged++;
        }

        return charged;
    }

    int tick(long now, int charged) {
        if (!retry.isEmpty()) {
            pending.addAll(retry);
            retry.clear();
        }

        boolean preferPending = true;
        while (charged < WORK_PER_TICK) {
            boolean hasPending = !pending.isEmpty();
            if ((!preferPending || !hasPending) && !rechecks.isEmpty() && rechecks.first().deferredTick != now) {
                advance(rechecks.removeFirst(), now);
                preferPending = true;
            }
            else if (hasPending) {
                advance(pending.removeFirst(), now);
                preferPending = false;
            }
            else {
                break;
            }

            charged++;
        }

        return charged;
    }

    void changed(LocalGasNode node, boolean topology) {
        if (observers.isEmpty()) {
            return;
        }

        notifyObservers(node, topology);
        LocalGasNode first = node.representative();
        if (first == node) {
            return;
        }

        notifyObservers(first, topology);
    }

    private void advance(Search search, long now) {
        try {
            if (!search.step(now)) {
                search.intakeSteps = 0;
                return;
            }

            if (waiting.contains(search)) {
                search.intakeSteps = 0;
                waiting.addLast(search);
                return;
            }

            if (search.intakeSteps > 0) {
                search.intakeSteps--;
                pending.addAndMoveToFirst(search);
                return;
            }

            pending.add(search);
        }
        catch (RuntimeException | Error failure) {
            search.invalidate();
            pending.add(search);
            throw failure;
        }
    }

    private void offer(ScheduledEdge edge, @Nullable LocalGasNode from, @Nullable LocalGasNode to, boolean supply) {
        Map<ScheduledEdge, Search> index = supply ? sources : outlets;
        Search existing = index.get(edge);
        if (existing != null && existing.root.version() == edge.version()) {
            return;
        }

        retire(existing);
        Search search = new Search(new Link(edge, from, to, edge.version()));
        index.put(edge, search);
        pending.add(search);
    }

    private void retire(@Nullable Search search) {
        if (search == null) {
            return;
        }

        search.retired = true;
        search.invalidate();
        retry.remove(search);
        pending.add(search);
    }

    private void notifyObservers(LocalGasNode node, boolean topology) {
        GasStack held = null;
        Search firstIntake = null;
        for (Search search : observers.at(node)) {
            if (search.reset) {
                continue;
            }

            if (topology) {
                search.invalidate();
            }
            else {
                if (search.noSupply && !search.canSupply(node)) {
                    continue;
                }

                if (node.owner != null) {
                    if (held == null) {
                        held = node.contents().getGasStack();
                    }

                    GasStack previous = search.watched.put(node, held);
                    if (!search.noSupply && previous != null && GasStack.matches(previous, held)) {
                        continue;
                    }
                }

                Route sole = search.shortcut;
                if (sole != null && node == sole.terminal()) {
                    search.requested = sole;
                }
                else {
                    search.rescan = true;
                }
            }

            if (!topology && search.intakeTank == node) {
                if (search.emptiedTank && node.contents().getStoredAmount() > 0) {
                    search.emptiedTank = false;
                    if (firstIntake != null && firstIntake.intakeSteps == 0) {
                        firstIntake.intakeSteps = INTAKE_TURN_STEPS - 1;
                    }
                }

                if (firstIntake == null) {
                    firstIntake = search;
                }
            }

            if (waiting.contains(search) || retry.contains(search) || rechecks.contains(search)) {
                continue;
            }

            pending.add(search);
        }
    }

    private enum ReliefStep {
        SEARCH,
        CONTINUE,
        DEFER
    }

    private final class Search {
        private static final int MAX_RELIEF_CONTACTS = 2;
        private final Link root;
        private final LinkedHashMap<LocalGasNode, GasStack> watched = new LinkedHashMap<>();
        private final ArrayDeque<Walk> frontier = new ArrayDeque<>();
        private boolean reset = true;
        private boolean retired;
        private boolean rescan;
        private @Nullable LocalGasNode intakeTank;
        private boolean emptiedTank;
        private int intakeSteps;
        private boolean turnUsed;
        private boolean wrapAround;
        private boolean noSupply;
        private long backpressure;
        private long supply;
        private @Nullable Route shortcut;
        private @Nullable Route requested;
        private boolean multiple;
        private int nextReliefSlot;
        private int reliefContacts;
        private boolean reliefInspected;
        private @Nullable ScheduledEdge reliefContact;
        private long inspectionTick;
        private long deferredTick;

        private Search(Link root) {
            this.root = root;
        }

        private void invalidate() {
            reset = true;
            bindIntake(null);
            waiting.remove(this);
            rechecks.remove(this);
        }

        private void bindIntake(@Nullable LocalGasNode tank) {
            intakeTank = tank;
            emptiedTank = false;
            intakeSteps = 0;
        }

        private boolean step(long now) {
            if (reset) {
                if (observers.removeFirst(this, watched)) {
                    return true;
                }

                frontier.clear();
                nextReliefSlot = 0;
                reliefInspected = false;
                reliefContact = null;
                if (retired) {
                    return false;
                }

                reset = false;
                rescan = true;
                turnUsed = false;
                wrapAround = false;
                requested = null;
                shortcut = null;
            }

            Walk walk = frontier.peekFirst();
            if (walk == null) {
                if (turnUsed && !wrapAround) {
                    turnUsed = false;
                    rescan |= requested == null;
                    retry.add(this);
                    return false;
                }

                wrapAround = false;
                Route candidate = requested;
                requested = null;
                if (candidate != null && !rescan && current()) {
                    frontier.add(new Walk(candidate, false));
                    return true;
                }

                if (!rescan || !current()) {
                    return false;
                }

                ReliefStep relief = inspectRelief(now);
                if (relief == ReliefStep.CONTINUE) {
                    return true;
                }

                if (relief == ReliefStep.DEFER) {
                    pending.remove(this);
                    deferredTick = now;
                    rechecks.add(this);
                    return false;
                }

                rescan = false;
                shortcut = null;
                multiple = false;
                readBoundary();
                watch(root.from());
                watch(root.to());
                frontier.add(new Walk(new Route(root, null, false, 1, root.cost(), supply >= 0), true));
                return true;
            }

            if (!current()) {
                invalidate();
                return true;
            }

            if (!walk.advance(now)) {
                frontier.removeFirst();
            }

            return !retry.contains(this);
        }

        private ReliefStep inspectRelief(long now) {
            if (reliefInspected) {
                ScheduledEdge contact = reliefContact;
                if (contact == null || contact.reducingTick != now) {
                    return ReliefStep.SEARCH;
                }

                return ReliefStep.DEFER;
            }

            LocalGasNode node = root.from();
            if (root.to() != null || node == null || node.owner == null || !(root.edge() instanceof GasBoundaryEdge outlet) || !outlet.isPassiveRelief()) {
                return ReliefStep.SEARCH;
            }

            int index = nextReliefSlot;
            if (index == 0) {
                watch(node);
                inspectionTick = now;
                reliefContacts = 0;
            }

            Span span = node.span();
            LocalGasNode first = span == null ? node : span.first();
            LocalGasNode last = span == null ? node : span.last();
            int split = first.edges.size();
            int slots = first == last ? split : split + last.edges.size();
            if (index >= slots) {
                reliefInspected = true;
                reliefContact = null;
                return ReliefStep.SEARCH;
            }

            ScheduledEdge edge = index < split ? first.edges.get(index) : last.edges.get(index - split);
            if (edge != outlet && !(edge instanceof GasTransferEdge transfer && transfer.joined())) {
                reliefContacts++;
                if (reliefContacts > MAX_RELIEF_CONTACTS) {
                    reliefInspected = true;
                    reliefContact = null;
                    return ReliefStep.SEARCH;
                }

                if (edge.reducingTick != now) {
                    nextReliefSlot = 0;
                    reliefContact = null;
                    return ReliefStep.SEARCH;
                }

                reliefContact = edge;
            }

            nextReliefSlot = index + 1;
            if (nextReliefSlot < slots) {
                return ReliefStep.CONTINUE;
            }

            reliefInspected = true;
            if (reliefContact == null) {
                return ReliefStep.SEARCH;
            }

            if (inspectionTick != now) {
                return ReliefStep.CONTINUE;
            }

            return ReliefStep.DEFER;
        }

        private void readBoundary() {
            backpressure = -1;
            supply = -1;
            ScheduledEdge edge = root.edge();
            if (edge instanceof GasBoundaryEdge boundary && root.to() == null) {
                backpressure = boundary.passiveBackpressure();
            }
            else if (edge instanceof GasTransferEdge transfer && !transfer.hasDrive()) {
                LocalGasNode from = root.from();
                LocalGasNode to = root.to();
                GasPressureCompartment source = from == null ? null : from.contents();
                if (source != null && source.getPressureModel() == PressureModel.FIXED) {
                    supply = source.getPressurePa();
                }
                else if (to != null) {
                    GasPressureCompartment target = to.contents();
                    if (target.getPressureModel() == PressureModel.FIXED) {
                        backpressure = target.getPressurePa();
                    }
                }
            }

            noSupply = backpressure >= 0;
        }

        private boolean current() {
            if (reset) {
                return false;
            }

            ScheduledEdge edge = root.edge();
            return edge.current(root.version()) && edge.isRouteLive();
        }

        private boolean canSupply(@Nullable LocalGasNode node) {
            if (node == null) {
                return backpressure < 0;
            }

            GasPressureCompartment stock = node.contents();
            if (backpressure >= 0) {
                return stock.getPressureModel() == PressureModel.VARIABLE && stock.getStoredAmount() > GasPressure.minimumAmountForPressure(stock.getVolume(), backpressure);
            }

            return !stock.getGasStack().isEmpty();
        }

        private void watch(@Nullable LocalGasNode node) {
            if (node == null) {
                return;
            }

            LocalGasNode first = node.representative();
            if (watched.containsKey(first)) {
                return;
            }

            GasStack held = first.owner == null ? GasStack.EMPTY : first.contents().getGasStack();
            observers.register(this, watched, first, held);
        }

        private final class Walk {
            private final Route route;
            private final boolean reverse;
            private final @Nullable LocalGasNode node;
            private @Nullable LocalGasNode end;
            private @Nullable LocalGasNode last;
            private @Nullable Set<Arrival> arrivals;
            private long low;
            private long high;
            private int index;
            private int credit;
            private boolean entered;
            private boolean retried;

            private Walk(Route route, boolean reverse) {
                this.route = route;
                this.reverse = reverse;
                if (reverse) {
                    node = route.link.from();
                    return;
                }

                node = route.reverse ? root.to() : route.link.to();
            }

            private boolean advance(long now) {
                if (!entered) {
                    boolean fixedRelay = !reverse && route.passive && supply >= 0 && node != null && node.owner != null;
                    if (fixedRelay) {
                        GasPressureCompartment stock = node.contents();
                        fixedRelay = Stock.canRelay(stock.getStoredAmount(), stock.getVolume(), Math.min(supply, stock.getMaxPressurePa()));
                        if (!fixedRelay && route.length == 1) {
                            return false;
                        }
                    }

                    if (!reverse && !fixedRelay && route.length > 1) {
                        credit++;
                        if (credit < route.work) {
                            return true;
                        }

                        boolean resumed = waiting.remove(Search.this);
                        PipeTransferPath path = PipeTransferPath.prepare(route.links(), now, Search.this::current, false);
                        if (path == null) {
                            return false;
                        }

                        if (path.settle()) {
                            if (!reset && root.pumps()) {
                                LocalGasNode source = path.depletedTank();
                                if (source != null) {
                                    observers.moveLast(source, Search.this);
                                    emptiedTank = intakeTank == source;
                                }
                            }

                            if (!reset && !resumed && path.needsTurn()) {
                                credit = 0;
                                if (turnUsed) {
                                    turnUsed = false;
                                    wrapAround = true;
                                    rescan = true;
                                }

                                pending.remove(Search.this);
                                if (!retried) {
                                    retried = true;
                                    retry.add(Search.this);
                                    return true;
                                }

                                waiting.add(Search.this);
                                return true;
                            }

                            turnUsed = true;
                            if (path.limitedByShare()) {
                                rescan = true;
                            }
                            else if (route == shortcut) {
                                requested = route;
                            }
                        }

                        if (reset || !path.canRelay()) {
                            return false;
                        }
                    }

                    entered = true;
                    if (node != null && node.owner != null) {
                        Span span = node.span();
                        end = span == null ? node : span.first();
                        last = span == null ? end : span.last();
                    }

                    if (reverse && canSupply(node)) {
                        noSupply = false;
                        frontier.addFirst(new Walk(route, false));
                        return true;
                    }
                }

                LocalGasNode contact = end;
                if (contact == null) {
                    return false;
                }

                if (index >= contact.edges.size()) {
                    if (contact == last) {
                        return false;
                    }

                    end = last;
                    index = 0;
                    return true;
                }

                ScheduledEdge edge = contact.edges.get(index++);
                if (edge == root.edge() || !edge.isSchedulable()) {
                    return true;
                }

                if (edge instanceof GasTransferEdge link) {
                    extend(link, contact);
                }
                else if (edge instanceof GasBoundaryEdge boundary && boundary.permitsRoute(reverse)) {
                    frontier.addFirst(branch(boundary, contact, null, false));
                }

                return true;
            }

            private void extend(GasTransferEdge link, LocalGasNode contact) {
                LocalGasNode peer = link.other(contact);
                if (peer == null) {
                    return;
                }

                boolean driven = link.hasDrive();
                LocalGasNode from = reverse ? peer : contact;
                if (reverse && driven || !link.permitsRoute(from) || route.contains(peer)) {
                    return;
                }

                boolean passive = route.passive && !driven;
                if (peer.owner == null || driven) {
                    frontier.addFirst(branch(link, contact, peer, passive));
                    return;
                }

                GasPressureCompartment here = contact.contents();
                GasPressureCompartment there = peer.contents();
                GasStack gas = here.getGasStack();
                if (here.getVolume() != there.getVolume() || here.getMaxPressurePa() != there.getMaxPressurePa() || !GasStack.isSameGasSameComponents(gas, there.getGasStack())) {
                    frontier.addFirst(branch(link, contact, peer, passive));
                    return;
                }

                Relay relay = link.relayMode(from, reverse ? contact : peer, gas);
                if (relay == Relay.BLOCKED) {
                    watch(peer);
                    return;
                }

                if (relay == Relay.SEPARATE) {
                    frontier.addFirst(branch(link, contact, peer, passive));
                    return;
                }

                if (arrivals == null) {
                    arrivals = new HashSet<>();
                    low = here.getStoredAmount();
                    high = low;
                }

                if (high - low > 1 || !arrivals.add(new Arrival(peer.representative(), low, high))) {
                    return;
                }

                Walk child = branch(link, contact, peer, passive);
                long amount = there.getStoredAmount();
                child.arrivals = arrivals;
                child.low = Math.min(low, amount);
                child.high = Math.max(high, amount);
                frontier.addLast(child);
            }

            private Walk branch(ScheduledEdge edge, LocalGasNode contact, @Nullable LocalGasNode peer, boolean passive) {
                watch(peer);
                if (reverse && peer != null && peer.ordinaryTank && peer != intakeTank && root.pumps()) {
                    bindIntake(peer);
                }

                Link next = new Link(edge, reverse ? peer : contact, reverse ? contact : peer, edge.version());
                Route branch = new Route(next, route, reverse, route.length + 1, route.work + next.cost(), passive);
                if (peer != null && peer.owner == null && !multiple && (reverse && backpressure >= 0 || !reverse && passive)) {
                    multiple = shortcut != null;
                    shortcut = multiple ? null : branch;
                    if (multiple) {
                        requested = null;
                    }
                }

                return new Walk(branch, reverse);
            }
        }
    }

    private record Arrival(LocalGasNode node, long low, long high) {
    }

    private record Route(Link link, @Nullable Route previous, boolean reverse, int length, int work, boolean passive) {
        private @Nullable LocalGasNode terminal() {
            if (reverse) {
                return link.from();
            }

            return link.to();
        }

        private boolean contains(LocalGasNode node) {
            Object identity = node.contents().getCompartmentIdentity();
            for (Route cursor = this; cursor != null; cursor = cursor.previous) {
                LocalGasNode from = cursor.link.from();
                LocalGasNode to = cursor.link.to();
                if (from != null && from.contents().getCompartmentIdentity() == identity || to != null && to.contents().getCompartmentIdentity() == identity) {
                    return true;
                }
            }

            return false;
        }

        private List<Link> links() {
            ArrayDeque<Link> ordered = new ArrayDeque<>(length);
            Route cursor = this;
            while (cursor != null && !cursor.reverse) {
                ordered.addFirst(cursor.link);
                cursor = cursor.previous;
            }

            List<Link> result = new ArrayList<>(length);
            while (cursor != null && cursor.reverse) {
                result.add(cursor.link);
                cursor = cursor.previous;
            }

            if (cursor != null) {
                result.add(cursor.link);
            }

            result.addAll(ordered);
            return result;
        }
    }
}
