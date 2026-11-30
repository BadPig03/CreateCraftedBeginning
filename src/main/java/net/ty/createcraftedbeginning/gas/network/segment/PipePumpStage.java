package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment.PressureModel;
import net.ty.createcraftedbeginning.content.airtights.airtightpump.AirtightPumpBlockEntity;
import net.ty.createcraftedbeginning.gas.network.custody.UnresolvedGasCustody;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.ScheduledEdge;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.ScheduledEdge.ExchangeAttempt;
import net.ty.createcraftedbeginning.gas.network.segment.StraightPipeSpans.Span;
import net.ty.createcraftedbeginning.gas.network.segment.routing.GasDevicePath;
import net.ty.createcraftedbeginning.gas.network.segment.routing.GasDevicePath.InventoryConnection;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferEndpoint;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.BooleanSupplier;
import java.util.function.ObjLongConsumer;

import static net.ty.createcraftedbeginning.gas.network.segment.BoundRoute.runBoth;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PipePumpStage {
    private final ServerLevel level;
    private final GasTransferEdge edge;
    private final AirtightPumpBlockEntity pump;
    private final Direction flow;
    private final LocalGasNode inlet;
    private final LocalGasNode outlet;
    private final BlockPos inletPos;
    private final BlockPos outletPos;
    private final GasDevicePath path;
    private long lastPairTick = Long.MIN_VALUE;

    PipePumpStage(ServerLevel level, GasTransferEdge edge, AirtightPumpBlockEntity pump, Direction flow, LocalGasNode inlet, LocalGasNode outlet, BlockPos inletPos, BlockPos outletPos, GasDevicePath path) {
        this.level = level;
        this.edge = edge;
        this.pump = pump;
        this.flow = flow;
        this.inlet = inlet;
        this.outlet = outlet;
        this.inletPos = inletPos;
        this.outletPos = outletPos;
        this.path = path;
    }

    private static double pressureStep(GasPressureTransferEndpoint port) {
        if (port.getPressureModel() == PressureModel.FIXED) {
            return 0;
        }

        return (double) GasPressure.REFERENCE_PRESSURE_PA / port.getVolume();
    }

    private static long wholeUnits(double head, double step) {
        if (head < 0) {
            return 0;
        }

        if (step == 0) {
            return Long.MAX_VALUE;
        }

        return (long) (head / step);
    }

    private static @Nullable PipePumpStage peer(LocalGasNode pipe, PipePumpStage stage, boolean after) {
        if (pipe.owner == null || pipe.owner.storage.junction()) {
            return null;
        }

        Span span = pipe.span();
        LocalGasNode far = pipe;
        if (span != null) {
            far = span.first() == pipe ? span.last() : span.first();
        }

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

    void exchangeSeries(long now) {
        if (lastPairTick == now || pump.getSpeed() == 0) {
            return;
        }

        PipePumpStage next = peer(outlet, this, true);
        if (next != null) {
            exchange(now, next);
            return;
        }

        PipePumpStage previous = peer(inlet, this, false);
        if (previous != null) {
            previous.exchange(now, this);
        }
    }

    private long remaining(long now) {
        return Math.max(0, pump.getPumpFlowRateLimit() - pump.getDeliveredThisTick(now));
    }

    private void exchange(long now, PipePumpStage next) {
        if (lastPairTick == now || next.lastPairTick == now || remaining(now) <= 0 || next.remaining(now) <= 0) {
            return;
        }

        GasPressureTransferEndpoint source = inlet.access();
        GasPressureTransferEndpoint middle = outlet.access();
        GasPressureTransferEndpoint sink = next.outlet.access();
        GasStack gas = source.getGasStack();
        GasStack stored = middle.getGasStack();
        GasStack downstream = sink.getGasStack();
        if (gas.isEmpty() || !stored.isEmpty() && !GasStack.isSameGasSameComponents(gas, stored) || !downstream.isEmpty() && !GasStack.isSameGasSameComponents(gas, downstream) || source.identifiesSameCompartment(sink) || source.identifiesSameCompartment(middle) || sink.identifiesSameCompartment(middle)) {
            return;
        }

        InventoryConnection first = edge.connection();
        InventoryConnection second = next.edge.connection();
        if (!first.getAsBoolean() || !second.getAsBoolean()) {
            return;
        }

        lastPairTick = now;
        next.lastPairTick = now;
        ExchangeAttempt attempt = edge.new ExchangeAttempt();
        Throwable failure = null;
        try {
            attempt.holdPages(inlet, next.outlet, outlet);
            balance(now, next, source, middle, sink, gas, first, second);
        }
        catch (RuntimeException | Error exchangeFailure) {
            failure = exchangeFailure;
            throw exchangeFailure;
        }
        finally {
            attempt.finish(failure);
        }
    }

    private void balance(long now, PipePumpStage next, GasPressureTransferEndpoint source, GasPressureTransferEndpoint middle, GasPressureTransferEndpoint sink, GasStack gas, InventoryConnection first, InventoryConnection second) {
        long firstRise = pump.getPumpMaxPressureBoostPa();
        long secondRise = next.pump.getPumpMaxPressureBoostPa();
        double high = source.getDrainPressurePa(gas) + firstRise;
        double low = sink.getFillPressurePa(gas) - secondRise;
        if (high < low) {
            return;
        }

        double inletStep = pressureStep(source);
        double outletStep = pressureStep(sink);
        double middleStep = pressureStep(middle);
        double share = inletStep + outletStep == 0 ? 0.5 : inletStep / (inletStep + outletStep);
        double workingPressure = high - share * (high - low);
        double change = Math.min(middle.getMaxPressurePa(), workingPressure) - outlet.pressure();
        if (change > 0) {
            trim(now, wholeUnits(change, middleStep + (1 - share) * inletStep), first);
        }
        else if (change < 0) {
            next.trim(now, wholeUnits(-change, middleStep + share * outletStep), second);
        }

        if (!first.getAsBoolean() || !second.getAsBoolean() || !GasStack.isSameGasSameComponents(middle.getGasStack(), gas)) {
            return;
        }

        double pressure = outlet.pressure();
        long firstBudget = remaining(now);
        long secondBudget = next.remaining(now);
        long limit = Math.min(firstBudget, secondBudget);
        limit = Math.min(limit, wholeUnits(source.getDrainPressurePa(gas) + firstRise - pressure, inletStep));
        limit = Math.min(limit, wholeUnits(pressure + secondRise - sink.getFillPressurePa(gas), outletStep));
        if (limit <= 0) {
            return;
        }

        BooleanSupplier connected = () -> first.getAsBoolean() && second.getAsBoolean() && path.devices().getFirst().pumpOutputFace() == flow && next.path.devices().getFirst().pumpOutputFace() == flow && pump.getPumpMaxPressureBoostPa() == firstRise && next.pump.getPumpMaxPressureBoostPa() == secondRise && remaining(now) == firstBudget && next.remaining(now) == secondBudget && outlet.pressure() == pressure && GasStack.isSameGasSameComponents(middle.getGasStack(), gas) && source.getDrainPressurePa(gas) + firstRise >= pressure;
        ObjLongConsumer<GasStack> receipt = (moved, amount) -> runBoth(() -> confirm(now, moved, amount), () -> next.confirm(now, moved, amount));
        long ceiling = GasPressure.floor(GasPressureLimits.clampToHardLimit(pressure + secondRise));
        GasPressureTransferService.transferDrivenWithLimitsAtomically(source, sink, 0, limit, firstRise + secondRise, ceiling, false, connected, candidate -> GasStack.isSameGasSameComponents(candidate, gas), custody -> custody.settleAndRetain(amount -> receipt.accept(custody.gas(), amount), entry -> UnresolvedGasCustody.retainTransfer(level, inletPos, next.outletPos, entry)), receipt);
    }

    private void trim(long now, long limit, InventoryConnection connection) {
        if (limit <= 0) {
            return;
        }

        ObjLongConsumer<GasStack> receipt = (gas, amount) -> edge.recordDelivery(now, outlet, gas, amount);
        path.transferToInventory(now, inlet.access(), outlet.access(), limit, flow, connection, custody -> UnresolvedGasCustody.retainTransfer(level, inletPos, outletPos, custody), receipt);
    }

    private void confirm(long now, GasStack gas, long amount) {
        runBoth(() -> pump.recordDelivery(now, amount), () -> edge.recordDelivery(now, outlet, gas, amount));
    }
}
