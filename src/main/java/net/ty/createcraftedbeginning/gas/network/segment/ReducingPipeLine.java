package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment.PressureModel;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.ScheduledEdge;
import net.ty.createcraftedbeginning.gas.network.segment.PipeTransferPath.Link;
import net.ty.createcraftedbeginning.gas.network.segment.ReducingExchange.End;
import net.ty.createcraftedbeginning.gas.network.segment.ReducingExchange.Step;
import net.ty.createcraftedbeginning.gas.storage.GasTank;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferEndpoint;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static net.ty.createcraftedbeginning.gas.network.segment.GatedPipeLine.farEnd;
import static net.ty.createcraftedbeginning.gas.network.segment.GatedPipeLine.passage;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class ReducingPipeLine implements Step {
    private final List<Link> links = new ArrayList<>();
    private final long now;
    private final boolean positive;
    private final ReducingPipeStock stock;
    private final End inlet;
    private final End outlet;
    private final GasStack gas;
    private long intake;

    private ReducingPipeLine(long now, boolean positive, End inlet, End outlet, GasStack gas) {
        this.now = now;
        this.positive = positive;
        this.inlet = inlet;
        this.outlet = outlet;
        this.gas = gas;
        stock = new ReducingPipeStock(positive);
        links.add(inlet.link());
    }

    static boolean exchange(ScheduledEdge trigger, LocalGasNode pipe, long now) {
        if (trigger.reducingTick == now) {
            return true;
        }

        if (pipe.owner == null) {
            return false;
        }

        DimensionGasWorkQueue queue = trigger.workQueue();
        if (!queue.hasReducers()) {
            return false;
        }

        PassivePipePath path = queue.passivePath(pipe);
        if (path != null) {
            if (path.reducer != null) {
                return path.reducer.exchange(trigger, now);
            }

            if (path.series != null && !path.series.hasReducers()) {
                return false;
            }
        }

        if (pipe.owner.storage.junction() || trigger instanceof GasTransferEdge transfer && transfer.passageCeilingPa() == Long.MAX_VALUE && !transfer.directStorage()) {
            return false;
        }

        LocalGasNode low = farEnd(pipe, false);
        boolean forward = true;
        boolean found = false;
        for (GasTransferEdge edge = passage(low, false); edge != null; edge = passage(low, false)) {
            if (edge.hasDrive()) {
                return false;
            }

            if (edge.passageCeilingPa() != Long.MAX_VALUE) {
                forward = !edge.permitsPassageFrom(low);
                found = true;
            }

            low = farEnd(Objects.requireNonNull(edge.other(low)), false);
        }

        LocalGasNode high = farEnd(pipe, true);
        for (GasTransferEdge edge = passage(high, true); edge != null; edge = passage(high, true)) {
            if (edge.hasDrive()) {
                return false;
            }

            if (edge.passageCeilingPa() != Long.MAX_VALUE) {
                forward = edge.permitsPassageFrom(high);
                found = true;
            }

            high = farEnd(Objects.requireNonNull(edge.other(high)), true);
        }

        if (!found) {
            return false;
        }

        LocalGasNode first = forward ? low : high;
        End inlet = End.find(first, now, null);
        if (inlet == null) {
            return false;
        }

        GasStack gas = inlet.port().getGasStack().copyWithAmount(1);
        if (gas.isEmpty()) {
            return false;
        }

        End outlet = End.find(forward ? high : low, now, gas);
        if (outlet == null || inlet.port().identifiesSameCompartment(outlet.port())) {
            return false;
        }

        ReducingPipeLine line = new ReducingPipeLine(now, forward, inlet, outlet, gas);
        boolean handled = line.connect(first);
        if (handled && outlet.link().edge().deliveryTick == now) {
            trigger.markForRecheck(now);
        }

        return handled;
    }

    @Override
    public void advance(double supply) {
        boolean supplied = intake > 0 && inlet.transfer(links, stock, gas, now, stock.endpoint(gas, stock.amount()), intake, GasPressure.floor(supply), this::current) > 0;
        if (stock.amount() > 0 && current()) {
            deliver(stock.workingAmount());
        }

        ScheduledEdge end = outlet.link().edge();
        if (!supplied || end.deliveryTick == now) {
            return;
        }

        end.scheduleRecheck(now);
    }

    private boolean connect(LocalGasNode node) {
        long ceiling = GasPressureLimits.SAFE_PRESSURE_PA;
        while (true) {
            if (!stock.include((GasTank) node.contents(), ceiling, gas)) {
                return false;
            }

            LocalGasNode far = farEnd(node, positive);
            GasTransferEdge edge = passage(far, positive);
            if (edge == null) {
                links.add(outlet.link());
                return exchange(ceiling);
            }

            if (!edge.permitsPassageFrom(far) || !edge.passageAvailable()) {
                return false;
            }

            ceiling = Math.min(ceiling, edge.passageCeilingPa());
            if (ceiling == 0) {
                return false;
            }

            node = Objects.requireNonNull(edge.other(far));
            links.add(new Link(edge, far, node, edge.version()));
        }
    }

    private boolean exchange(long ceiling) {
        GasPressureTransferEndpoint source = inlet.port();
        GasPressureTransferEndpoint target = outlet.port();
        double supply = source.getDrainPressurePa(gas);
        double backpressure = target.getFillPressurePa(gas);
        long working = stock.workingAmount();
        boolean continuing = inlet.link().edge().reducingTick == now - 1 && outlet.link().edge().deliveryTick == now - 1;
        if (supply <= ceiling && stock.amount() <= working && (!continuing || supply <= backpressure)) {
            return false;
        }

        boolean variable = target.getPressureModel() == PressureModel.VARIABLE;
        if (variable && backpressure == ceiling && stock.outletFull() && current()) {
            ReducingExchange.claim(links, now);
            return true;
        }

        if (backpressure >= ceiling || variable && target.getStoredAmount() >= GasPressure.amount(target.getVolume(), ceiling)
            || target.simulateFillAmount(gas, 1, ceiling) == 0) {
            return false;
        }

        intake = stock.intake(source, supply);
        if (stock.amount() == 0) {
            intake = Math.min(intake, working);
        }

        if (intake > 0) {
            if (!inlet.allowsIntake(now)) {
                return false;
            }

            intake = source.simulateDrainAmount(gas, intake);
        }

        return stock.forward(intake) && current() && ReducingExchange.run(links, now, null, this, supply);
    }

    private void deliver(long working) {
        long visible = Math.min(stock.amount(), working);
        GasPressureTransferEndpoint buffer = stock.endpoint(gas, visible);
        long amount = GasPressureTransferService.transferPassive(buffer, outlet.port(), Long.MAX_VALUE, GasAction.SIMULATE).transferableAmount();
        if (amount == 0) {
            if (visible < working) {
                return;
            }

            if (stock.amount() == working) {
                PipeTransferPath.settleUnit(links, now, this::current, true);
                return;
            }

            amount = 1;
        }

        if (!stock.forward(-amount)) {
            return;
        }

        outlet.transfer(links, stock, gas, now, buffer, amount, GasPressure.floor(buffer.getDrainPressurePa(gas)), this::current);
    }

    private boolean current() {
        return ReducingExchange.current(inlet, outlet, links, gas);
    }
}
