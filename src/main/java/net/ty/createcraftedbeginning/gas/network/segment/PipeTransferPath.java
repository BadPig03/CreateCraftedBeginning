package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment.PressureModel;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.ScheduledEdge;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.ScheduledEdge.ExchangeAttempt;
import net.ty.createcraftedbeginning.gas.network.segment.PipeOutletFairness.Service;
import net.ty.createcraftedbeginning.gas.network.segment.PipePressurePlan.Contact;
import net.ty.createcraftedbeginning.gas.network.segment.PipePressurePlan.Quote;
import net.ty.createcraftedbeginning.gas.network.segment.PipePressurePlan.Stock;
import net.ty.createcraftedbeginning.gas.network.segment.routing.GasDevicePath;
import net.ty.createcraftedbeginning.gas.network.segment.routing.GasDevicePath.PathQuote;
import net.ty.createcraftedbeginning.gas.network.segment.routing.GasRouteDevice;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferEndpoint;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService.TransferCustody;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.BooleanSupplier;

import static net.ty.createcraftedbeginning.gas.network.segment.BoundRoute.runBoth;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PipeTransferPath {
    private final List<Link> links;
    private final long now;
    private final BooleanSupplier connected;
    private final boolean pumping;
    private final List<Passage> passages = new ArrayList<>();
    private final List<Inventory> inventories = new ArrayList<>();
    private final List<Share> shares = new ArrayList<>();
    private final Set<Object> compartments = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<Object> devices = Collections.newSetFromMap(new IdentityHashMap<>());
    private @Nullable PipeTerminal inlet;
    private @Nullable PipeTerminal outlet;
    private GasStack gas = GasStack.EMPTY;
    private boolean relay;
    private boolean waitingForBudget;
    private boolean limitedByShare;
    private boolean transferred;

    private PipeTransferPath(List<Link> links, long now, BooleanSupplier connected, boolean pumping) {
        this.links = links;
        this.now = now;
        this.connected = connected;
        this.pumping = pumping;
    }

    static @Nullable PipeTransferPath prepare(List<Link> links, long now, BooleanSupplier connected, boolean pumping) {
        if (!links.getFirst().canSettle(now, pumping)) {
            return null;
        }

        return new PipeTransferPath(links, now, connected, pumping);
    }

    static boolean pump(List<Link> links, long now) {
        return pump(links, now, () -> true);
    }

    static boolean pump(List<Link> links, long now, BooleanSupplier connected) {
        if (!connected.getAsBoolean()) {
            return false;
        }

        PipeTransferPath path = prepare(links, now, connected, true);
        return path != null && path.settle();
    }

    static boolean settleUnit(List<Link> links, long now, BooleanSupplier connected, boolean allowReserve) {
        PipeTransferPath path = new PipeTransferPath(links, now, connected, false);
        return path.commit(true, allowReserve);
    }

    private static long tankShare(Stock tank, Stock side, long change) {
        long total = tank.amount() + side.amount() + change;
        long balanced = Math.round((double) total * side.volume() / (tank.volume() + side.volume()));
        long share = change - (balanced - side.amount());
        if (change < 0) {
            return Math.clamp(-share, 1L, -change);
        }

        return Math.clamp(share, 1L, change);
    }

    boolean settle() {
        Set<PipePageRuntime> pages = Collections.newSetFromMap(new IdentityHashMap<>());
        links.getFirst().protect(pages);
        for (int i = 1; i < links.size(); i++) {
            Link link = links.get(i);
            if (!link.canSettle(now, pumping)) {
                return false;
            }

            link.protect(pages);
        }

        Link end = links.getLast();
        if (!pumping && end.from != null) {
            if (end.to != null && end.to.storagePosition != null || end.edge instanceof GasBoundaryEdge boundary && boundary.isOpenPipeMouth()) {
                if (ReducingPipeLine.exchange(end.edge, end.from, now)) {
                    return false;
                }
            }
            else {
                ReducingBendRoute route = end.edge.workQueue().reducingBend(end.from);
                if (route != null && route.exchange(end.edge, now)) {
                    return false;
                }
            }
        }

        ExchangeAttempt attempt = links.getFirst().edge.new ExchangeAttempt();
        Throwable failure = null;
        try {
            attempt.holdRoute(pages);
            return commit(false, true);
        }
        catch (RuntimeException | Error problem) {
            failure = problem;
            throw problem;
        }
        finally {
            attempt.finish(failure);
        }
    }

    boolean canRelay() {
        return relay;
    }

    @Nullable LocalGasNode depletedTank() {
        LocalGasNode source = links.getFirst().from;
        if (!transferred || source == null || !source.ordinaryTank || source.contents().getStoredAmount() != 0) {
            return null;
        }

        return source;
    }

    boolean limitedByShare() {
        return limitedByShare;
    }

    boolean needsTurn() {
        if (!waitingForBudget) {
            return false;
        }

        for (Link link : links) {
            if (link.edge.deliveryTick != now || link.edge.deliveredTo != link.to) {
                return true;
            }
        }

        return false;
    }

    private boolean commit(boolean finalUnit, boolean allowReserve) {
        Link start = links.getFirst();
        Link end = links.getLast();
        GasPressureTransferEndpoint source;
        if (start.from == null) {
            inlet = start.requireBoundary().terminal(now, null);
            if (inlet == null) {
                return false;
            }

            source = inlet.port();
        }
        else {
            source = start.from.access();
        }

        gas = source.getGasStack().copyWithAmount(1);
        if (gas.isEmpty() || !capture(source, start.from, true)) {
            return false;
        }

        PipePumpStage stage = end.edge instanceof GasTransferEdge transfer ? transfer.pumpStage() : null;
        if (stage != null && stage.continueThroughOutlet(gas, pumping)) {
            relay = true;
            return false;
        }

        GasPressureTransferEndpoint target;
        if (end.to == null) {
            outlet = end.requireBoundary().terminal(now, gas);
            if (outlet == null) {
                return false;
            }

            target = outlet.port();
        }
        else {
            target = end.to.access();
        }

        boolean straightDelivery = pumping && end.to != null && end.to.storagePosition != null && target.getPressureModel() == PressureModel.VARIABLE;
        boolean straightRelief = pumping && end.edge instanceof GasBoundaryEdge boundary && boundary.isPumpedRelief();
        List<Contact> contacts = new ArrayList<>(links.size());
        for (int i = 0; i < links.size(); i++) {
            Link link = links.get(i);
            if (!link.valid(gas)) {
                return false;
            }

            PipeTerminal terminal = null;
            GasDevicePath path;
            if (link.edge instanceof GasTransferEdge transfer) {
                path = transfer.settlementPath();
            }
            else {
                terminal = link.from == null ? inlet : outlet;
                if (terminal == null) {
                    return false;
                }

                path = terminal.path();
            }

            PathQuote drive = null;
            if (path != null) {
                for (GasRouteDevice device : path.devices()) {
                    if (!devices.add(device.entity())) {
                        return false;
                    }
                }

                if (path.driveOutput() != null) {
                    drive = path.quotePath(now, gas);
                    if (drive == null) {
                        return false;
                    }
                }
            }

            long ceiling = GasPressureLimits.HARD_PRESSURE_PA;
            Stock pipe = null;
            if (i + 1 < links.size()) {
                LocalGasNode next = links.get(i + 1).from;
                LocalGasNode node = link.to;
                if (node == null || node.owner == null || next == null || node.contents() != next.contents() || !capture(node.access(), node, false)) {
                    return false;
                }

                pipe = inventories.getLast().stock;
                if (pipe.fixed()) {
                    return false;
                }

                if (straightRelief || pumpChamber(i, pipe)) {
                    pipe = null;
                }
                else if (straightDelivery && (i == 0 && !link.pumps() || i + 2 == links.size() && !end.pumps())) {
                    ceiling = pipe.maximumPa();
                    pipe = null;
                }
            }

            if (drive == null) {
                contacts.add(new Contact(ceiling, pipe));
            }
            else {
                boolean pump = link.pumps();
                boolean natural = drive.allowsNaturalFlow();
                contacts.add(new Contact(drive.pressureRisePa(), Math.min(drive.ceiling(), ceiling), drive.rated(), drive.remaining(), natural && !pump, pipe, natural && pump));
            }

            passages.add(new Passage(link, drive, terminal));
        }

        if (source.identifiesSameCompartment(target) || !capture(target, end.to, false)) {
            return false;
        }

        PipePressurePlan plan = new PipePressurePlan(inventories.getFirst().stock, inventories.getLast().stock, contacts, outlet == null ? PipeTerminal.UNLIMITED : outlet.budget());
        Quote quote = plan.quote();
        relay = plan.canRelay();
        if (quote == null) {
            return false;
        }

        if (quote.amount() == 0) {
            waitingForBudget = source.simulateDrainAmount(gas, 1) > 0 && target.simulateFillAmount(gas, 1, quote.pressurePa()) > 0;
            return waitingForBudget;
        }

        boolean joint = quote.reserve() >= 0;
        if (joint && !allowReserve) {
            return false;
        }

        long requested = finalUnit ? 1 : requestedAmount(quote, straightDelivery, straightRelief);
        long available = source.simulateDrainAmount(gas, joint ? 2 : requested);
        if (available <= 0 || joint && available != 2) {
            return false;
        }

        long amount = target.simulateFillAmount(gas, Math.min(requested, available), quote.pressurePa());
        if (amount <= 0) {
            return false;
        }

        long admitted = admit(amount, quote.reserve());
        limitedByShare = admitted < amount;
        if (admitted <= 0) {
            return true;
        }

        GasPressureTransferEndpoint reserve = joint ? inventories.get(quote.reserve() + 1).port : null;
        long confirmed = GasPressureTransferService.transferPathAtomically(source, target, gas, admitted, quote.pressurePa(), reserve, quote.reservePressurePa(),
            (drained, staged) -> current(drained, staged ? quote.reserve() + 1 : -1),
            custody -> custody.settleAndRetain(filled -> publish(quote, filled), this::retain),
            (sent, filled) -> publish(quote, filled));
        if (confirmed > 0) {
            transferred = true;
            return true;
        }

        for (Share share : shares) {
            share.service.withdraw(share.receiver);
        }

        return false;
    }

    private long requestedAmount(Quote quote, boolean straightDelivery, boolean straightRelief) {
        long amount = quote.amount();
        if (quote.reserve() >= 0 || amount <= 1) {
            return amount;
        }

        if (straightRelief && outlet != null) {
            LocalGasNode source = links.getFirst().from;
            long remaining = outlet.budget().capacity().applyAsLong(quote.pressurePa()) - outlet.budget().charged();
            if (source == null || !source.ordinaryTank || amount != remaining) {
                return amount;
            }

            return tankShare(inventories.getFirst().stock, inventories.get(1).stock, -amount);
        }

        LocalGasNode target = links.getLast().to;
        if (!straightDelivery || target == null || !target.ordinaryTank || passages.size() < 2) {
            return amount;
        }

        Passage stage = passages.get(passages.size() - 2);
        if (stage.drive == null || stage.drive.allowsNaturalFlow() || !stage.link.pumps() || amount != stage.drive.remaining()) {
            return amount;
        }

        return tankShare(inventories.getLast().stock, inventories.get(inventories.size() - 2).stock, amount);
    }

    private boolean pumpChamber(int index, Stock stock) {
        boolean enters = links.get(index).pumps();
        boolean leaves = links.get(index + 1).pumps();
        if (enters && leaves) {
            return stock.volume() == LocalGasExchange.LITERS_PER_PIPE;
        }

        return (enters || leaves) && stock.volume() == LocalGasExchange.HALF_PIPE_LITERS;
    }

    private boolean capture(GasPressureTransferEndpoint port, @Nullable LocalGasNode node, boolean supply) {
        if (node != null && !compartments.add(node.contents().getCompartmentIdentity())) {
            return false;
        }

        Stock stock;
        if (port.getPressureModel() == PressureModel.FIXED) {
            long pressure = GasPressure.floor(supply ? port.getDrainPressurePa(gas) : port.getFillPressurePa(gas));
            stock = new Stock(0, 0, 0, pressure);
        }
        else {
            GasStack held = port.getGasStack();
            long volume = port.getVolume();
            if (volume <= 0 || !held.isEmpty() && !GasStack.isSameGasSameComponents(held, gas)) {
                return false;
            }

            stock = new Stock(port.getStoredAmount(), volume, port.getMaxAmount(), port.getMaxPressurePa());
        }

        inventories.add(new Inventory(node, port, stock));
        return true;
    }

    private long admit(long amount, int reserve) {
        for (int i = 0; i < links.size(); i++) {
            Link link = links.get(i);
            LocalGasNode from = link.from;
            if (from == null || !link.edge.isFairOutlet(from)) {
                continue;
            }

            Object receiver;
            if (link.to != null) {
                receiver = link.to.inventory.getCompartmentIdentity();
            }
            else {
                receiver = outlet == null ? null : outlet.receiver();
            }

            if (receiver == null) {
                continue;
            }

            Service service = link.edge.workQueue().service(from, link.to, gas, now);
            if (service == null) {
                continue;
            }

            long extra = i <= reserve ? 1 : 0;
            amount = service.allowance(receiver, now, amount + extra) - extra;
            if (amount <= 0) {
                return 0;
            }

            shares.add(new Share(service, receiver, extra));
        }

        return amount;
    }

    private boolean current(long drained, int staged) {
        if (!connected.getAsBoolean()) {
            return false;
        }

        for (Passage passage : passages) {
            if (!passage.link.valid(gas) || passage.terminal != null && !passage.terminal.current().getAsBoolean()) {
                return false;
            }
        }

        if (!inventories.getFirst().matches(gas, -drained, true)) {
            return false;
        }

        for (int i = 1; i < inventories.size(); i++) {
            if (!inventories.get(i).matches(gas, i == staged ? 1 : 0, false)) {
                return false;
            }
        }

        for (Passage passage : passages) {
            if (passage.drive != null && !passage.drive.current(now)) {
                return false;
            }
        }

        return connected.getAsBoolean();
    }

    private void publish(Quote quote, long amount) {
        Throwable failure = null;
        for (Share share : shares) {
            try {
                share.service.confirm(share.receiver, now, amount + share.extra, false);
            }
            catch (RuntimeException | Error problem) {
                failure = ScheduledEdge.retainFailure(failure, problem);
            }
        }

        boolean drained = !inventories.getFirst().stock.fixed();
        boolean stored = !inventories.getLast().stock.fixed();
        for (int i = 0; i < passages.size(); i++) {
            Passage passage = passages.get(i);
            long crossed = i <= quote.reserve() ? amount + 1 : amount;
            try {
                passage.publish(now, gas, crossed, quote.pressurePa(), drained && i == 0, i == quote.reserve() || stored && i == passages.size() - 1);
            }
            catch (RuntimeException | Error problem) {
                failure = ScheduledEdge.retainFailure(failure, problem);
            }
        }

        ScheduledEdge.throwIfFailed(failure);
    }

    private void retain(TransferCustody custody) {
        Link start = links.getFirst();
        Link end = links.getLast();
        BlockPos source = inlet == null ? Objects.requireNonNull(start.from).position() : inlet.position();
        BlockPos target = outlet == null ? Objects.requireNonNull(end.to).position() : outlet.position();
        LocalGasNode first = Objects.requireNonNull(start.to);
        PipePageRuntime page = Objects.requireNonNull(first.owner);
        page.retainTransfer(Objects.requireNonNull(source), Objects.requireNonNull(target), custody);
    }

    record Link(ScheduledEdge edge, @Nullable LocalGasNode from, @Nullable LocalGasNode to, long version) {
        private static void protect(Set<PipePageRuntime> pages, @Nullable LocalGasNode node) {
            if (node == null) {
                return;
            }

            PipePageRuntime page = node.owner;
            if (page == null) {
                return;
            }

            pages.add(page);
            PipePageRuntime first = node.representative().owner;
            if (first == null) {
                return;
            }

            pages.add(first);
        }

        Link reversed() {
            return new Link(edge, to, from, version);
        }

        boolean pumps() {
            return edge instanceof GasTransferEdge transfer && transfer.chamberPump();
        }

        int cost() {
            if (edge instanceof GasTransferEdge transfer) {
                GasDevicePath path = transfer.settlementPath();
                if (path == null) {
                    return 2;
                }

                return 2 + path.devices().size();
            }

            return 2 + requireBoundary().deviceCount();
        }

        void protect(Set<PipePageRuntime> pages) {
            protect(pages, from);
            protect(pages, to);
        }

        boolean valid(GasStack gas) {
            if (edge instanceof GasTransferEdge transfer) {
                return from != null && transfer.permitsRoute(from) && transfer.admitsRelay(from, gas, version);
            }

            return edge instanceof GasBoundaryEdge boundary && (to == null || to.accepts(gas)) && boundary.permitsRoute(from == null) && boundary.currentRoute(version);
        }

        private boolean canSettle(long now, boolean pumping) {
            return edge.current(version) && (pumping || edge.reducingTick != now);
        }

        private GasBoundaryEdge requireBoundary() {
            if (!(edge instanceof GasBoundaryEdge boundary)) {
                throw new IllegalStateException("Expected a gas boundary edge, got %s.".formatted(edge.getClass().getSimpleName()));
            }

            return boundary;
        }
    }

    private record Passage(Link link, @Nullable PathQuote drive, @Nullable PipeTerminal terminal) {
        private void publish(long now, GasStack gas, long amount, long pressure, boolean drained, boolean stored) {
            if (drive != null || terminal != null && terminal.budget() != PipeTerminal.UNLIMITED) {
                link.edge.markForRecheck(now);
            }

            if (drive == null || link.pumps()) {
                record(now, gas, amount, pressure, drained, stored);
                return;
            }

            runBoth(() -> drive.recordDelivery(now, amount), () -> record(now, gas, amount, pressure, drained, stored));
        }

        private void record(long now, GasStack gas, long amount, long pressure, boolean drained, boolean stored) {
            if (terminal != null) {
                GasBoundaryEdge boundary = link.requireBoundary();
                runBoth(() -> terminal.receipt().record(gas, amount, pressure), () -> boundary.confirmRoute(now, link.from == null, gas, amount, link.from == null ? stored : drained));
                return;
            }

            ((GasTransferEdge) link.edge).recordDelivery(now, Objects.requireNonNull(link.to), gas, amount, drained, stored);
        }
    }

    private record Inventory(@Nullable LocalGasNode node, GasPressureTransferEndpoint port, Stock stock) {
        private boolean matches(GasStack gas, long change, boolean supply) {
            if (node != null && node.access() != port || stock.fixed() != (port.getPressureModel() == PressureModel.FIXED)) {
                return false;
            }

            if (stock.fixed()) {
                if (supply) {
                    return stock.maximumPa() == port.getDrainPressurePa(gas);
                }

                return stock.maximumPa() == port.getFillPressurePa(gas);
            }

            if (port.getVolume() != stock.volume() || port.getMaxAmount() != stock.capacity() || port.getMaxPressurePa() != stock.maximumPa() || port.getStoredAmount() != stock.amount() + change) {
                return false;
            }

            GasStack held = port.getGasStack();
            return held.isEmpty() || GasStack.isSameGasSameComponents(held, gas);
        }
    }

    private record Share(Service service, Object receiver, long extra) {
    }
}
