package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment.PressureModel;
import net.ty.createcraftedbeginning.gas.network.segment.PipeTransferPath.Link;
import net.ty.createcraftedbeginning.gas.network.segment.ReducingBendRoute.Leg;
import net.ty.createcraftedbeginning.gas.network.segment.ReducingExchange.End;
import net.ty.createcraftedbeginning.gas.network.segment.ReducingExchange.Step;
import net.ty.createcraftedbeginning.gas.storage.GasTank;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferEndpoint;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService.TransferCustody;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static net.ty.createcraftedbeginning.gas.network.segment.BoundRoute.runBoth;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class ReducingBendExchange implements Step {
    private final ReducingBendRoute route;
    private final List<Link> links;
    private final BendFlow flow;
    private final List<ReducingPipeStock> stocks = new ArrayList<>();
    private final End inlet;
    private final End outlet;
    private final GasStack gas;
    private final long now;
    private boolean moved;

    ReducingBendExchange(ReducingBendRoute route, BendFlow flow, End inlet, End outlet, GasStack gas, long now) {
        this.route = route;
        links = route.links;
        this.flow = flow;
        this.inlet = inlet;
        this.outlet = outlet;
        this.gas = gas;
        this.now = now;
    }

    private static void retain(Link link, TransferCustody custody) {
        LocalGasNode from = Objects.requireNonNull(link.from());
        BlockPos to = Objects.requireNonNull(Objects.requireNonNull(link.to()).position());
        Objects.requireNonNull(from.owner).retainTransfer(Objects.requireNonNull(from.position()), to, custody);
    }

    @Override
    public void advance(double backpressure) {
        long allowance = flow.advance(gas, outlet.port(), backpressure);
        long delivered = 0;
        for (int edge : flow.order()) {
            if (!route.current()) {
                return;
            }

            if (edge == 0) {
                supply();
            }
            else if (edge == stocks.size()) {
                delivered = deliver(allowance);
            }
            else {
                balance(edge);
            }
        }

        if (current()) {
            settleUnit(delivered == 0 && allowance > 0);
            if (delivered == 0 && outlet.link().edge().deliveryTick == now) {
                delivered = 1;
            }
        }

        if (delivered < allowance) {
            flow.unfilled(allowance - delivered);
        }

        if (!flow.hasWork() || !moved && allowance > 0 && delivered == 0) {
            flow.reset();
            return;
        }

        inlet.link().edge().scheduleRecheck(now);
    }

    boolean run() {
        GasPressureTransferEndpoint target = outlet.port();
        double backpressure = target.getFillPressurePa(gas);
        if (backpressure > route.ceiling || !capture() || !current()) {
            return false;
        }

        if (backpressure == route.ceiling) {
            if (target.getPressureModel() == PressureModel.FIXED || !stocks.getLast().outletFull()) {
                return false;
            }

            ReducingExchange.claim(links, now);
            flow.reset();
            return true;
        }

        return target.simulateFillAmount(gas, 1, route.ceiling) != 0 && inlet.allowsIntake(now) && ReducingExchange.run(links, now, flow, this, backpressure);
    }

    private boolean capture() {
        long ceiling = GasPressureLimits.SAFE_PRESSURE_PA;
        boolean limited = inlet.port().getDrainPressurePa(gas) > route.ceiling;
        for (int index = 0; index < route.legs.size(); index++) {
            Leg leg = route.legs.get(index);
            ReducingPipeStock stock = new ReducingPipeStock(leg.positive(), leg.start());
            for (int i = leg.start(); i < leg.end(); i++) {
                Link link = links.get(i);
                if (link.edge() instanceof GasTransferEdge transfer) {
                    ceiling = Math.min(ceiling, transfer.passageCeilingPa());
                }

                LocalGasNode node = Objects.requireNonNull(link.to());
                GasTank tank = (GasTank) node.contents();
                if (tank != Objects.requireNonNull(links.get(i + 1).from()).contents() || !stock.include(tank, ceiling, gas)) {
                    return false;
                }

                limited = limited || GasPressure.pressureExact(tank.getStoredAmount(), tank.getVolume()) > route.ceiling;
            }

            stocks.add(stock);
        }

        return limited;
    }

    private boolean current() {
        return route.current() && ReducingExchange.current(inlet, outlet, links, gas);
    }

    private void supply() {
        ReducingPipeStock first = stocks.getFirst();
        GasPressureTransferEndpoint source = inlet.port();
        double pressure = source.getDrainPressurePa(gas);
        long amount = first.intake(source, pressure);
        if (first.amount() == 0) {
            amount = Math.min(amount, GasPressure.amount(route.legs.getFirst().volume(), route.ceiling));
        }

        if (amount <= 0) {
            return;
        }

        amount = source.simulateDrainAmount(gas, amount);
        if (amount <= 0 || !first.forward(amount)) {
            return;
        }

        moved |= inlet.transfer(links, first, gas, now, first.endpoint(gas, first.amount()), amount, GasPressure.floor(pressure), this::current) > 0;
    }

    private long deliver(long allowance) {
        ReducingPipeStock last = stocks.getLast();
        if (allowance <= 0 || last.amount() == 0) {
            return 0;
        }

        GasPressureTransferEndpoint buffer = last.endpoint(gas, Math.min(last.amount(), last.workingAmount()));
        long amount = GasPressureTransferService.transferPassive(buffer, outlet.port(), allowance, GasAction.SIMULATE).transferableAmount();
        if (amount <= 0 || !last.forward(-amount)) {
            return 0;
        }

        return outlet.transfer(links, last, gas, now, buffer, amount, GasPressure.floor(buffer.getDrainPressurePa(gas)), this::current);
    }

    private long intake(int edge) {
        ReducingPipeStock right = stocks.get(edge);
        if (edge == 0) {
            GasPressureTransferEndpoint source = inlet.port();
            return right.intake(source, source.getDrainPressurePa(gas));
        }

        ReducingPipeStock left = stocks.get(edge - 1);
        return right.intake(Math.min(left.amount(), left.workingAmount()), route.legs.get(edge - 1).volume());
    }

    private void balance(int edge) {
        long amount = intake(edge);
        if (amount == 0) {
            return;
        }

        ReducingPipeStock left = stocks.get(edge - 1);
        ReducingPipeStock right = stocks.get(edge);
        if (!left.forward(-amount) || !right.forward(amount)) {
            return;
        }

        Link link = links.get(route.legs.get(edge).start());
        GasPressureTransferEndpoint source = left.endpoint(gas, Math.min(left.amount(), left.workingAmount()));
        GasPressureTransferEndpoint target = right.endpoint(gas, right.amount());
        GasPressureTransferService.transferPathAtomically(source, target, gas, amount, GasPressure.floor(source.getDrainPressurePa(gas)), null, 0,
            (drained, staged) -> route.current() && link.valid(gas),
            custody -> custody.settleAndRetain(filled -> publish(edge, link, filled), retained -> retain(link, retained)),
            (sent, filled) -> publish(edge, link, filled));
    }

    private void publish(int edge, Link link, long amount) {
        moved = true;
        runBoth(() -> stocks.get(edge - 1).publish(links, now, gas, -amount),
            () -> runBoth(() -> stocks.get(edge).publish(links, now, gas, amount),
                () -> ((GasTransferEdge) link.edge()).recordDelivery(now, Objects.requireNonNull(link.to()), gas, amount)));
    }

    private void settleUnit(boolean canDeliver) {
        int pay = -1;
        int destination = links.size() - 1;
        int leg = 0;
        for (int i = 0; i < destination; i++) {
            LocalGasNode node = Objects.requireNonNull(links.get(i).to());
            double pressure = node.pressure();
            if (pressure < route.ceiling) {
                destination = i;
                break;
            }

            if (pressure > route.ceiling) {
                pay = i;
            }

            if (route.legs.get(leg).end() != i + 1) {
                continue;
            }

            leg++;
        }

        int legCount = route.legs.size();
        if (leg == legCount && !canDeliver || leg < legCount && intake(leg) > 0) {
            return;
        }

        GasPressureTransferEndpoint source = pay < 0 ? inlet.port() : Objects.requireNonNull(links.get(pay).to()).access();
        double pressure = source.getDrainPressurePa(gas);
        if (pressure <= route.ceiling) {
            return;
        }

        double after = source.getPressureModel() == PressureModel.FIXED ? pressure
            : GasPressure.pressureExact(source.getStoredAmount() - 1, source.getVolume());
        for (int i = pay + 1; i < destination; i++) {
            Link link = links.get(i);
            GasTransferEdge transfer = (GasTransferEdge) link.edge();
            after = Math.min(after, transfer.passageCeilingPa());
            GasTank tank = (GasTank) Objects.requireNonNull(link.to()).contents();
            if (GasPressure.pressureExact(tank.getStoredAmount() + 1, tank.getVolume()) > after) {
                continue;
            }

            destination = i;
            break;
        }

        moved |= PipeTransferPath.settleUnit(links.subList(pay + 1, destination + 1), now, this::current, false);
    }
}
