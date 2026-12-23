package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.ICapabilityInvalidationListener;
import net.ty.createcraftedbeginning.api.atmosphere.AtmosphereState;
import net.ty.createcraftedbeginning.api.gas.GasCapabilities;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.handler.GasHandler;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureBoundary;
import net.ty.createcraftedbeginning.gas.network.GasNetworkChunks;
import net.ty.createcraftedbeginning.gas.network.custody.UnresolvedGasCustody;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.BoundaryQuota;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.FlowDirection;
import net.ty.createcraftedbeginning.gas.network.segment.PipePressurePlan.OutletBudget;
import net.ty.createcraftedbeginning.gas.network.segment.routing.GasDevicePath;
import net.ty.createcraftedbeginning.gas.network.segment.routing.GasDevicePath.SinkQuote;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferEndpoint;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService.TransferCustody;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.LongConsumer;
import java.util.function.ObjLongConsumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PressureSinkConnection {
    private static final double CONTACT_RESISTANCE = 0.02;
    private static final double REFERENCE_FLOW_GU_PER_TICK = 1000;

    private final ServerLevel level;
    private final LocalGasNode source;
    private final BlockPos sourcePos;
    private final BlockPos sinkPos;
    private final Direction sinkFace;
    private final @Nullable GasDevicePath path;
    private final SinkCapabilityWatch capabilityWatch;
    private @Nullable SinkSample previousSample;
    private GasStack offeredGas = GasStack.EMPTY;
    private long deliveryTick = Long.MIN_VALUE;
    private long delivered;

    PressureSinkConnection(ServerLevel level, LocalGasNode source, BlockPos sourcePos, BlockPos sinkPos, Direction sinkFace, @Nullable GasDevicePath path, SinkCapabilityWatch capabilityWatch) {
        this.level = level;
        this.source = source;
        this.sourcePos = sourcePos.immutable();
        this.sinkPos = sinkPos.immutable();
        this.sinkFace = sinkFace;
        this.path = path;
        this.capabilityWatch = capabilityWatch;
    }

    static @Nullable GasHandler resolveHandler(ServerLevel level, BlockPos sinkPos, Direction sinkFace) {
        if (!GasNetworkChunks.isLoaded(level, sinkPos)) {
            return null;
        }

        return level.getCapability(GasCapabilities.BLOCK, sinkPos, sinkFace);
    }

    static @Nullable GasPressureBoundary resolveBoundary(@Nullable GasHandler handler) {
        if (!(handler instanceof GasPressureBoundary sink) || sink.getTanks() != 1) {
            return null;
        }

        return sink;
    }

    boolean sampleChanged() {
        if (!capabilityWatch.isCurrent()) {
            return false;
        }

        GasStack held = source.contents().getGasStack();
        SinkSample current = readSinkSample(held.isEmpty() ? offeredGas : held);
        SinkSample previous = previousSample;
        boolean changed = previous == null ? current != null : !previous.matches(current);
        previousSample = current;
        return changed;
    }

    @Nullable PipeTerminal terminal(long now, @Nullable GasStack gas) {
        if (gas == null || !capabilityWatch.isCurrent() || routeRejects(gas)) {
            return null;
        }

        offeredGas = gas.copyWithAmount(1);
        SinkSample sample = readSinkSample(gas);
        if (sample == null) {
            return null;
        }

        long charged = deliveryTick == now ? delivered : 0;
        GasPressureTransferEndpoint port = GasPressureTransferEndpoint.pressureBoundary(sample.boundary);
        BooleanSupplier current = () -> capabilityWatch.isCurrent() && matchesSinkSample(sample, gas) && !routeRejects(gas) && (deliveryTick == now ? delivered : 0) == charged && capabilityWatch.isCurrent();
        return new PipeTerminal(port, path, current, new OutletBudget(sample::capacityAt, charged), (moved, amount, pressure) -> {
            recordDelivery(now, amount);
            if (path == null) {
                return;
            }

            path.recordConfirmedFlow(path.devices(), now, moved, amount);
        }, sinkPos, sample.boundary);
    }

    void transfer(long now, GasPressureTransferEndpoint inventory, BooleanSupplier connected, BoundaryQuota quota, @Nullable ObjLongConsumer<GasStack> afterDelivery) {
        if (!capabilityWatch.isCurrent()) {
            return;
        }

        long availableGu = Long.MAX_VALUE;
        GasStack gas = inventory.getGasStack();
        SinkSample sample = readSinkSample(gas);
        previousSample = sample;
        if (sample == null) {
            return;
        }

        SinkQuote quote = new QuotedSink(sample, gas, inventory.getDrainPressurePa(gas), deliveryTick == now ? delivered : 0, () -> matchesSinkSample(sample, gas));
        BooleanSupplier current = () -> capabilityWatch.isCurrent() && connected.getAsBoolean() && capabilityWatch.isCurrent();
        LongConsumer receipt = amount -> {
            recordDelivery(now, amount);
            quota.record(FlowDirection.OUT, gas, amount);
            if (afterDelivery == null) {
                return;
            }

            afterDelivery.accept(gas, amount);
        };
        Consumer<TransferCustody> retain = custody -> custody.settleAndRetain(receipt, entry -> UnresolvedGasCustody.retainTransfer(level, sourcePos, sinkPos, entry));
        GasPressureTransferEndpoint target = GasPressureTransferEndpoint.pressureBoundary(sample.boundary);
        if (quota.balancesOutput()) {
            if (!current.getAsBoolean() || routeRejects(gas)) {
                quota.rejectOutput(sample.boundary, gas);
                return;
            }

            long possible = quote.passiveLimit(availableGu);
            long accepted = target.simulateFillAmount(gas, possible, GasPressure.floor(inventory.getDrainPressurePa(gas)));
            if (possible > 0 && accepted <= 0) {
                quota.rejectOutput(sample.boundary, gas);
                return;
            }

            availableGu = quota.admitOutput(sample.boundary, gas, accepted, accepted < possible);
            if (availableGu <= 0) {
                return;
            }
        }

        if (path != null) {
            path.transferToSink(now, inventory, target, availableGu, sinkFace.getOpposite(), current, retain, receipt, quote, quota::retryNextTick);
            return;
        }

        long transferLimitGu = quote.passiveLimit(availableGu);
        if (transferLimitGu <= 0) {
            return;
        }

        long confirmedGu = GasPressureTransferService.transferFilteredAtomically(inventory, target, transferLimitGu, current, candidate -> quote.matchesSink(candidate) && current.getAsBoolean(), retain);
        if (confirmedGu <= 0) {
            return;
        }

        receipt.accept(confirmedGu);
    }

    @Nullable Object fairDemand(GasStack gas) {
        if (!capabilityWatch.isCurrent() || routeRejects(gas)) {
            return null;
        }

        SinkSample sample = readSinkSample(gas);
        if (sample == null) {
            return null;
        }

        return sample.boundary;
    }

    boolean drawsAtmosphere(long now, AtmosphereState atmosphere, GasStack gas, GasPressureTransferEndpoint source) {
        if (!capabilityWatch.isCurrent() || routeRejects(gas)) {
            return false;
        }

        SinkSample sample = readSinkSample(gas);
        if (sample == null) {
            return false;
        }

        GasPressureTransferEndpoint receiver = GasPressureTransferEndpoint.pressureBoundary(sample.boundary);
        if (path != null && path.driveOutput() != null) {
            return path.drawsAtmosphere(now, sinkFace.getOpposite(), atmosphere, gas, receiver);
        }

        return sample.capacityAt(atmosphere.pressurePa()) > 0 && PipeAtmosphericDemand.canFill(source, receiver);
    }

    private void recordDelivery(long now, long amount) {
        if (deliveryTick != now) {
            deliveryTick = now;
            delivered = 0;
        }

        delivered += amount;
    }

    private boolean routeRejects(GasStack gas) {
        return path != null && !path.accepts(path.devices(), gas);
    }

    private @Nullable SinkSample readSinkSample(GasStack gas) {
        GasPressureBoundary sink = resolveBoundary(resolveHandler(level, sinkPos, sinkFace));
        if (sink == null || gas.isEmpty() || !sink.isGasValid(0, gas)) {
            return null;
        }

        long sinkPressurePa = Math.max(GasPressure.VACUUM_PA, sink.getFillPressurePa(0, gas));
        double resistance = sink.getFillFlowResistanceFactor(0, gas);
        if (!Double.isFinite(resistance) || resistance < 0) {
            return null;
        }

        return new SinkSample(sink, sinkPressurePa, resistance);
    }

    private boolean matchesSinkSample(SinkSample sample, GasStack gas) {
        GasPressureBoundary sink = resolveBoundary(resolveHandler(level, sinkPos, sinkFace));
        if (!sample.matches(sink, gas)) {
            previousSample = null;
            return false;
        }

        return true;
    }

    private record QuotedSink(SinkSample sample, GasStack gas, double sourcePressurePa, long charged, BooleanSupplier matchesSample) implements SinkQuote {
        @Override
        public boolean matchesSink(GasStack candidate) {
            return GasStack.isSameGasSameComponents(gas, candidate) && matchesSample.getAsBoolean();
        }

        @Override
        public long passiveLimit(long availableGu) {
            return sample.limitAt(sourcePressurePa, availableGu, charged);
        }

        @Override
        public long assistedLimit(long pressureRisePa, long outletCeilingPa, long availableGu) {
            return sample.limitAt(Math.min(outletCeilingPa, sourcePressurePa + pressureRisePa), availableGu, charged);
        }
    }

    static final class SinkCapabilityWatch implements ICapabilityInvalidationListener {
        private final BlockPos pos;
        private final @Nullable Consumer<BlockPos> rebind;
        private boolean current = true;

        SinkCapabilityWatch(ServerLevel level, BlockPos pos, @Nullable Consumer<BlockPos> rebind) {
            this.pos = pos.immutable();
            this.rebind = rebind;
            level.registerCapabilityListener(this.pos, this);
        }

        @Override
        public boolean onInvalidate() {
            if (!current) {
                return false;
            }

            retire();
            if (rebind != null) {
                rebind.accept(pos);
            }

            return false;
        }

        boolean isCurrent() {
            return current;
        }

        void retire() {
            current = false;
        }
    }

    private record SinkSample(GasPressureBoundary boundary, long sinkPressurePa, double resistance) {
        boolean matches(@Nullable SinkSample other) {
            return other != null && boundary == other.boundary && sinkPressurePa == other.sinkPressurePa && resistance == other.resistance;
        }

        boolean matches(@Nullable GasPressureBoundary current, GasStack gas) {
            return current != null && current == boundary && current.isGasValid(0, gas) && Math.max(GasPressure.VACUUM_PA, current.getFillPressurePa(0, gas)) == sinkPressurePa && current.getFillFlowResistanceFactor(0, gas) == resistance;
        }

        long limitAt(double deliveryPressurePa, long availableGu, long charged) {
            return Math.min(availableGu, Math.max(0, capacityAt(deliveryPressurePa) - charged));
        }

        long capacityAt(double deliveryPressurePa) {
            double pressureHeadPa = deliveryPressurePa - sinkPressurePa;
            if (pressureHeadPa <= 0) {
                return 0;
            }

            return (long) (pressureHeadPa * REFERENCE_FLOW_GU_PER_TICK / (GasPressure.REFERENCE_PRESSURE_PA * (CONTACT_RESISTANCE + resistance)));
        }
    }
}
