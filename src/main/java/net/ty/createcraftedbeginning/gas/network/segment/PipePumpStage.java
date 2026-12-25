package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.api.atmosphere.AtmosphereState;
import net.ty.createcraftedbeginning.api.events.GasCollisionEvent;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment.PressureModel;
import net.ty.createcraftedbeginning.content.airtights.airtightpump.AbstractAirtightPumpBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightpump.AirtightPumpBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightregulatorpump.AirtightRegulatorPumpBlockEntity;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.ScheduledEdge;
import net.ty.createcraftedbeginning.gas.network.segment.PipeTransferPath.Link;
import net.ty.createcraftedbeginning.gas.network.segment.StraightPipeSpans.Span;
import net.ty.createcraftedbeginning.gas.network.segment.routing.GasDevicePath;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferEndpoint;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PipePumpStage {
    private final GasTransferEdge edge;
    private final AbstractAirtightPumpBlockEntity pump;
    private final Direction flow;
    private final LocalGasNode inlet;
    private final LocalGasNode outlet;
    private final GasDevicePath path;
    private long strokeTick = Long.MIN_VALUE;

    PipePumpStage(GasTransferEdge edge, AbstractAirtightPumpBlockEntity pump, Direction flow, LocalGasNode inlet, LocalGasNode outlet, GasDevicePath path) {
        this.edge = edge;
        this.pump = pump;
        this.flow = flow;
        this.inlet = inlet;
        this.outlet = outlet;
        this.path = path;
    }

    static void relieve(GasBoundaryEdge relief, long now) {
        LocalGasNode outlet = relief.pipe();
        Link source = contact(outlet, true);
        if (source == null || source.from() == null || source.from().contents().getPressureModel() != PressureModel.VARIABLE) {
            return;
        }

        Link exhaust = new Link(relief, outlet, null, relief.version());
        if (!PipeTransferPath.pump(List.of(source, exhaust), now) || !relief.isSchedulable()) {
            return;
        }

        relief.wake();
    }

    private static LocalGasNode farEnd(LocalGasNode node) {
        Span span = node.span();
        if (span == null) {
            return node;
        }

        if (span.first() == node) {
            return span.last();
        }

        return span.first();
    }

    private static @Nullable PipePumpStage peer(LocalGasNode pipe, PipePumpStage stage, boolean after) {
        if (pipe.owner == null || pipe.owner.storage.junction()) {
            return null;
        }

        LocalGasNode far = farEnd(pipe);
        PipePumpStage peer = null;
        for (ScheduledEdge scheduled : far.edges) {
            if (!(scheduled instanceof GasTransferEdge link) || !link.isSchedulable() || !link.isRouteLive()) {
                continue;
            }

            PipePumpStage other = link.pumpStage();
            if (other == null || other == stage || other.flow != stage.flow || (after ? other.inlet : other.outlet) != far) {
                continue;
            }

            if (peer != null) {
                return null;
            }

            peer = other;
        }

        return peer;
    }

    private static @Nullable Link contact(LocalGasNode side, boolean intake) {
        LocalGasNode end = farEnd(side);
        for (ScheduledEdge candidate : end.edges) {
            if (!candidate.isSchedulable() || !candidate.isRouteLive()) {
                continue;
            }

            LocalGasNode other = null;
            if (candidate instanceof GasTransferEdge transfer) {
                other = transfer.other(end);
                if (other == null || other.storagePosition == null || intake && other.contents().getGasStack().isEmpty() || !transfer.permitsRoute(intake ? other : end)) {
                    continue;
                }
            }
            else if (!(candidate instanceof GasBoundaryEdge boundary) || !boundary.holdsPort(end) || !boundary.permitsRoute(intake)) {
                continue;
            }

            if (intake) {
                return new Link(candidate, other, end, candidate.version());
            }

            return new Link(candidate, end, other, candidate.version());
        }

        return null;
    }

    private static boolean joint(long now, PipePumpStage first, PipePumpStage last) {
        Link source = contact(first.inlet, true);
        Link target = contact(last.outlet, false);
        if (first.awaitingIntake(source, target, now)) {
            return true;
        }

        List<Link> links = new ArrayList<>();
        if (source != null) {
            links.add(source);
        }

        int storedInlet = -1;
        PipePumpStage stage = first;
        while (true) {
            if (stage != first && stage.inlet.contents().getStoredAmount() > 0) {
                storedInlet = links.size();
            }

            links.add(new Link(stage.edge, stage.inlet, stage.outlet, stage.edge.version()));
            if (stage == last) {
                break;
            }

            stage = peer(stage.outlet, stage, true);
            if (stage == null) {
                return false;
            }
        }

        if (target != null) {
            links.add(target);
        }

        Link elbow = source == null ? first.inletElbow() : null;
        boolean delivered = last.deliver(links, target, now, () -> true);
        if (elbow != null && first.remaining(now) > 0 && (first == last || last.remaining(now) > 0)) {
            LocalGasNode bend = Objects.requireNonNull(elbow.from());
            links.addFirst(elbow);
            boolean extra = last.deliver(links, target, now, () -> bend.owner != null && bend.owner.isIntakeElbow(first.flow));
            links.removeFirst();
            if (extra) {
                return true;
            }
        }

        if (delivered) {
            if (source != null && source.from() != null && source.from().contents().getStoredAmount() == 0 && first.remaining(now) > 0 && first.inlet.contents().getStoredAmount() > 0) {
                PipeTransferPath.pump(links.subList(1, links.size()), now);
            }

            return true;
        }

        if (source != null && target != null && PipeTransferPath.pump(links.subList(1, links.size()), now)) {
            return true;
        }

        if (storedInlet >= 0 && PipeTransferPath.pump(links.subList(storedInlet, links.size()), now)) {
            return true;
        }

        if (last.directExhaust(target)) {
            return false;
        }

        if (source != null && target != null && PipeTransferPath.pump(links.subList(0, links.size() - 1), now)) {
            return true;
        }

        if (source != null) {
            links.removeFirst();
        }

        if (target != null) {
            links.removeLast();
        }

        return (source != null || target != null) && PipeTransferPath.pump(links, now);
    }

    boolean drawsFrom(GasTransferEdge contact) {
        return contact.other(inlet) != null;
    }

    boolean regulated() {
        return pump instanceof AirtightRegulatorPumpBlockEntity;
    }

    void record(long now, GasStack gas, long amount) {
        if (pump instanceof AirtightRegulatorPumpBlockEntity regulator) {
            regulator.recordFlow(now, amount);
        }
        else {
            ((AirtightPumpBlockEntity) pump).recordDelivery(now, amount);
        }

        edge.wake();
        path.recordConfirmedFlow(path.devices(), now, gas, amount);
    }

    boolean drawsAtmosphere(long supply) {
        if (outlet.contents().getVolume() != LocalGasExchange.HALF_PIPE_LITERS) {
            return false;
        }

        Link target = contact(outlet, false);
        if (target == null || !(target.edge() instanceof GasBoundaryEdge boundary)) {
            return false;
        }

        long backpressure = boundary.passiveBackpressure();
        if (pump instanceof AirtightRegulatorPumpBlockEntity regulator) {
            return backpressure >= 0 && Math.min(regulator.getOutletSetPressurePa(), supply + regulator.getMaxPressureRisePa()) > backpressure;
        }

        return backpressure >= 0 && supply + ((AirtightPumpBlockEntity) pump).getPumpMaxPressureBoostPa() > backpressure;
    }

    boolean feedsStage() {
        if (outlet.contents().getVolume() != LocalGasExchange.LITERS_PER_PIPE) {
            return false;
        }

        PipePumpStage next = peer(outlet, this, true);
        return next != null && next.edge.connection().getAsBoolean();
    }

    boolean acceptsOutput(GasStack gas) {
        GasTransferEdge passage = flow.getAxisDirection() == AxisDirection.POSITIVE ? outlet.positivePassage : outlet.negativePassage;
        if (passage == null) {
            return true;
        }

        LocalGasNode peer = passage.other(outlet);
        return peer == null || peer.accepts(gas);
    }

    boolean continueThroughOutlet(GasStack gas, boolean local) {
        if (feedsStage()) {
            return true;
        }

        if (outlet.contents().getVolume() != LocalGasExchange.HALF_PIPE_LITERS) {
            return false;
        }

        Link target = contact(outlet, false);
        if (target == null) {
            return false;
        }

        LocalGasNode receiver = target.to();
        if (receiver == null) {
            return regulated() || directExhaust(target);
        }

        if (!local || regulated() && receiver.contents().getPressureModel() == PressureModel.FIXED) {
            return true;
        }

        GasStack held = receiver.contents().getGasStack();
        return !held.isEmpty() && !GasStack.isSameGasSameComponents(held, gas);
    }

    void assist(long now) {
        if (!ready(now)) {
            return;
        }

        if (pump instanceof AirtightRegulatorPumpBlockEntity regulator && collides(regulator, now)) {
            strokeTick = now;
            return;
        }

        PipePumpStage first = this;
        PipePumpStage last = this;
        strokeTick = now;
        while (true) {
            PipePumpStage before = first.adjacent(now, false);
            if (before == null) {
                break;
            }

            first = before;
            first.strokeTick = now;
        }

        while (true) {
            PipePumpStage after = last.adjacent(now, true);
            if (after == null) {
                break;
            }

            last = after;
            last.strokeTick = now;
        }

        if (joint(now, first, last) || !first.edge.isSchedulable()) {
            return;
        }

        first.edge.workQueue().settlement.offer(first.edge, first.inlet, first.outlet);
    }

    private boolean deliver(List<Link> links, @Nullable Link target, long now, BooleanSupplier connected) {
        if (!PipeTransferPath.pump(links, now, connected)) {
            return false;
        }

        if (regulated() && target != null && target.to() != null && target.to().ordinaryTank && remaining(now) > 0) {
            PipeTransferPath.pump(links.subList(0, links.size() - 1), now, connected);
        }

        return true;
    }

    private @Nullable Link inletElbow() {
        if (inlet.contents().getVolume() != LocalGasExchange.HALF_PIPE_LITERS) {
            return null;
        }

        for (ScheduledEdge candidate : inlet.edges) {
            if (!(candidate instanceof GasTransferEdge transfer) || transfer == edge || !transfer.isSchedulable()) {
                continue;
            }

            LocalGasNode bend = transfer.other(inlet);
            if (bend == null || bend.owner == null || !bend.owner.storage.junction() || !transfer.permitsRoute(bend)) {
                continue;
            }

            GasStack gas = bend.contents().getGasStack();
            GasStack held = inlet.contents().getGasStack();
            if (gas.isEmpty() || !held.isEmpty() && !GasStack.isSameGasSameComponents(held, gas)) {
                return null;
            }

            return new Link(transfer, bend, inlet, transfer.version());
        }

        return null;
    }

    private boolean collides(AirtightRegulatorPumpBlockEntity regulator, long now) {
        GasStack held = outlet.contents().getGasStack();
        if (held.isEmpty()) {
            return false;
        }

        GasStack gas = inlet.contents().getGasStack();
        if (gas.isEmpty() || GasStack.isSameGasSameComponents(held, gas)) {
            return false;
        }

        Level level = regulator.getLevel();
        if (level == null || !acceptsOutput(gas)) {
            return true;
        }

        BlockPos origin = regulator.getBlockPos();
        BlockPos contact = outlet.contents().getVolume() == LocalGasExchange.HALF_PIPE_LITERS ? origin : origin.relative(flow);
        GasPressureTransferEndpoint port = outlet.access().atPipeContact((stored, incoming) -> GasCollisionEvent.handleCollision(level, contact, stored, incoming));
        GasPressureTransferService.resolveRegulatedCollision(inlet.access(), port, regulator.remainingFlow(now), regulator.getMaxPressureRisePa(), regulator.getOutletSetPressurePa(), edge.connection());
        return true;
    }

    private boolean directExhaust(@Nullable Link target) {
        return target != null && target.edge() instanceof GasBoundaryEdge boundary && boundary.isOpenPipeMouth() && outlet.contents().getVolume() == LocalGasExchange.HALF_PIPE_LITERS;
    }

    private boolean awaitingIntake(@Nullable Link source, @Nullable Link target, long now) {
        if (source == null || !(source.edge() instanceof GasBoundaryEdge boundary) || !boundary.isOpenPipeMouth() || target == null || target.to() == null) {
            return false;
        }

        if (inlet.contents().getStoredAmount() > 0 || pump instanceof AirtightPumpBlockEntity mechanical && mechanical.getDeliveredThisTick(now) > 0) {
            return false;
        }

        AtmosphereState sample = boundary.sampleIntake();
        return sample != null && GasPressure.amount(inlet.contents().getVolume(), sample.pressurePa()) > 0;
    }

    private boolean ready(long now) {
        return strokeTick != now && edge.isSchedulable() && edge.connection().getAsBoolean() && remaining(now) > 0;
    }

    private @Nullable PipePumpStage adjacent(long now, boolean after) {
        LocalGasNode node = after ? outlet : inlet;
        if (node.contents().getVolume() != LocalGasExchange.LITERS_PER_PIPE) {
            return null;
        }

        PipePumpStage next = peer(node, this, after);
        if (next == null || !next.ready(now)) {
            return null;
        }

        return next;
    }

    private long remaining(long now) {
        if (pump instanceof AirtightRegulatorPumpBlockEntity regulator) {
            return regulator.remainingFlow(now);
        }

        AirtightPumpBlockEntity mechanical = (AirtightPumpBlockEntity) pump;
        return Math.max(0, mechanical.getPumpFlowRateLimit() - mechanical.getDeliveredThisTick(now));
    }
}
