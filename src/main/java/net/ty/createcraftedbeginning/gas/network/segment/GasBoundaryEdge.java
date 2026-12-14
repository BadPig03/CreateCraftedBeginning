package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.ty.createcraftedbeginning.api.atmosphere.AtmosphereState;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.AtmosphericOutletDemand;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.BoundaryQuota;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.BoundaryTransfer;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.DriveOutputPressure;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.FlowDirection;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.ScheduledEdge;
import net.ty.createcraftedbeginning.gas.network.segment.PipeFairnessFrontier.Region;
import net.ty.createcraftedbeginning.gas.network.segment.PipeOutletFairness.Service;
import net.ty.createcraftedbeginning.gas.network.segment.StraightPipeInflow.PipeEnd;
import net.ty.createcraftedbeginning.gas.transfer.GasBoundaryFlow;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferEndpoint;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.BooleanSupplier;
import java.util.function.LongPredicate;
import java.util.function.ObjLongConsumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasBoundaryEdge extends ScheduledEdge {
    private final LocalGasNode target;
    private final LongPredicate shouldWake;
    private final BoundaryTransfer transfer;
    private final BooleanSupplier available;
    private final boolean auxiliary;
    private @Nullable PipeEnd pipeEnd;
    private @Nullable PressureSinkConnection pressureSink;
    private @Nullable DriveOutputPressure driveOutputPressure;
    private @Nullable DriveOutputPressure drainFloor;
    private @Nullable AtmosphericPipeMouth atmosphericMouth;
    private @Nullable AtmosphericOutletDemand atmosphericOutlet;

    GasBoundaryEdge(LocalGasExchange owner, LocalGasNode target, LongPredicate shouldWake, BoundaryTransfer transfer, BooleanSupplier available, boolean auxiliary, @Nullable BooleanSupplier routeLive) {
        super(owner, routeLive);
        this.auxiliary = auxiliary;
        this.target = target;
        this.shouldWake = shouldWake;
        this.transfer = transfer;
        this.available = available;
    }

    @Override
    boolean holdsPort(LocalGasNode node) {
        return !auxiliary && isRouteLive();
    }

    @Override
    void fairnessTopologyChanged() {
        if (pressureSink == null) {
            return;
        }

        workQueue().topologyChanged(target);
    }

    @Override
    boolean isFairOutlet(LocalGasNode pipe) {
        return pipe == target && !auxiliary && pressureSink != null
            && current(version()) && isRouteLive() && available.getAsBoolean();
    }

    @Override
    @Nullable Object fairDemand(Region region, LocalGasNode pipe, GasStack gas) {
        PressureSinkConnection sink = pressureSink;
        if (sink == null || !isFairOutlet(pipe)) {
            return null;
        }

        return sink.fairDemand(gas);
    }

    @Override
    void controlChanged(boolean open) {
        super.controlChanged(open);
        if (pressureSink == null && atmosphericMouth == null && atmosphericOutlet == null && driveOutputPressure == null && drainFloor == null) {
            return;
        }

        workQueue().topologyChanged(target);
    }

    @Override
    boolean drawsAtmosphere(long now, LocalGasNode from, AtmosphereState sample, GasStack gas, GasPressureTransferEndpoint source) {
        long version = version();
        if (from != target || !current(version) || !available.getAsBoolean() || !current(version)) {
            return false;
        }

        PressureSinkConnection sink = pressureSink;
        if (sink != null) {
            return sink.drawsAtmosphere(now, sample, gas, source) && current(version);
        }

        AtmosphericOutletDemand outlet = atmosphericOutlet;
        return outlet != null && outlet.draws(now, sample, gas) && current(version);
    }

    @Override
    void disconnect() {
        super.disconnect();
        DimensionGasWorkQueue queue = workQueue();
        queue.settlement.retire(this);
        queue.retireAtmosphericIntake(this);
        queue.topologyChanged(target);
        removeFromNeighbors(target);
    }

    @Override
    void validateRetryBindings() {
        target.span();
    }

    @Override
    void exchange(long now) {
        DimensionGasWorkQueue queue = workQueue();
        long version = version();
        ExchangeAttempt attempt = new ExchangeAttempt();
        Throwable exchangeFailure = null;
        try {
            attempt.holdPages(target, null);
            if (drainFloor != null && target.owner != null) {
                queue.settlement.offer(this, target, GasBoundaryFlow.DRAIN, drainFloor.quote(now, null));
            }

            transfer.exchange(now, target.inletAt(pipeEnd), () -> current(version) && available.getAsBoolean() && current(version), new BoundaryQuota() {
                private @Nullable Service service;
                private @Nullable Object receiver;
                private long receiverCapacity;

                @Override
                public void offerDrivePressure(double pressurePa) {
                    if (driveOutputPressure == null || target.owner == null) {
                        return;
                    }

                    queue.settlement.offer(GasBoundaryEdge.this, target, GasBoundaryFlow.FILL, pressurePa);
                }

                @Override
                public void offerExhaustPressure(long pressurePa) {
                    if (atmosphericMouth == null || target.owner == null) {
                        return;
                    }

                    queue.settlement.offer(GasBoundaryEdge.this, target, GasBoundaryFlow.DRAIN, pressurePa);
                }

                @Override
                public boolean allowsAtmosphericIntake(AtmosphereState sample) {
                    return current(version) && available.getAsBoolean() && current(version) && queue.allowsAtmosphericIntake(GasBoundaryEdge.this, sample, now);
                }

                @Override
                public long admitOutput(Object identity, GasStack gas, long possible, boolean receiverLimited) {
                    if (pressureSink == null || possible <= 0) {
                        return possible;
                    }

                    service = queue.service(target, null, gas, now);
                    if (service == null) {
                        return possible;
                    }

                    receiver = identity;
                    if (receiverLimited) {
                        receiverCapacity = possible;
                    }

                    long allowed = service.allowance(identity, now, possible);
                    if (allowed < possible) {
                        retryNextTick();
                    }

                    return allowed;
                }

                @Override
                public boolean balancesOutput() {
                    return pressureSink != null;
                }

                @Override
                public void rejectOutput(Object identity, GasStack gas) {
                    if (pressureSink == null) {
                        return;
                    }

                    queue.withdrawOutlet(target, identity, gas);
                }

                @Override
                public void record(FlowDirection direction, GasStack gas, long amount) {
                    if (direction == FlowDirection.OUT && service != null && receiver != null) {
                        service.confirm(receiver, now, amount, receiverCapacity > 0 && amount >= receiverCapacity);
                    }

                    recordDelivery(now, direction, gas, amount);
                }

                @Override
                public void retryNextTick() {
                    if (!current(version) || queue.isWaitingForAllowance(GasBoundaryEdge.this)) {
                        return;
                    }

                    queue.offer(GasBoundaryEdge.this, false);
                }
            });
        }
        catch (RuntimeException | Error failure) {
            exchangeFailure = failure;
            throw failure;
        }
        finally {
            attempt.finish(exchangeFailure);
        }
    }

    @Override
    double settlementPressure(long now, LocalGasNode pipe, GasBoundaryFlow direction, @Nullable GasStack gas) {
        if (pipe != target || !current(version()) || !available.getAsBoolean()) {
            return -1;
        }

        DriveOutputPressure quote = direction == GasBoundaryFlow.FILL ? driveOutputPressure : drainFloor;
        if (quote != null) {
            return quote.quote(now, gas);
        }

        if (atmosphericMouth == null) {
            return -1;
        }

        if (direction == GasBoundaryFlow.DRAIN) {
            return atmosphericMouth.exhaustPressure(gas);
        }

        AtmosphereState sample = sampleIntake();
        if (sample == null || gas == null || !GasStack.isSameGasSameComponents(gas, new GasStack(sample.gas(), 1))) {
            return -1;
        }

        return sample.pressurePa();
    }

    LocalGasNode pipe() {
        return target;
    }

    void admitFairPressureSink(PressureSinkConnection sink) {
        pressureSink = sink;
        fairnessTopologyChanged();
    }

    void admitAtmosphericMouth(AtmosphericPipeMouth mouth) {
        atmosphericMouth = mouth;
    }

    boolean isOpenPipeMouth() {
        return atmosphericMouth instanceof OpenPipeAtmosphere;
    }

    long pipeSupplyPressure(AtmosphereState sample) {
        return Math.min(sample.pressurePa(), target.contents().getMaxPressurePa());
    }

    long refillForTank(long now, GasStack deliveredGas, long delivered, BooleanSupplier tankConnected) {
        if (!(atmosphericMouth instanceof OpenPipeAtmosphere mouth) || pipeEnd == null) {
            return 0;
        }

        long version = version();
        AtmosphereState sample = sampleIntake();
        if (sample == null || !GasStack.isSameGasSameComponents(deliveredGas, new GasStack(sample.gas(), 1))) {
            return 0;
        }

        long supplyPressurePa = pipeSupplyPressure(sample);
        long remaining = GasPressure.amount(LocalGasExchange.LITERS_PER_PIPE, supplyPressurePa) - delivered;
        if (remaining <= 0 || !workQueue().allowsAtmosphericIntake(this, sample, now)) {
            return 0;
        }

        return mouth.refill(now, target.inletAt(pipeEnd), pipeEnd.cell(), sample, supplyPressurePa, remaining, () -> current(version) && available.getAsBoolean() && tankConnected.getAsBoolean() && current(version), (gas, amount) -> recordDelivery(now, FlowDirection.IN, gas, amount));
    }

    void bindDriveOutputPressure(DriveOutputPressure pressure) {
        driveOutputPressure = pressure;
    }

    void bindDrainFloor(DriveOutputPressure floor) {
        drainFloor = floor;
    }

    boolean isPassiveMouth() {
        return atmosphericMouth != null;
    }

    void admitAtmosphericOutlet(AtmosphericOutletDemand outlet) {
        atmosphericOutlet = outlet;
    }

    boolean acceptsAtmosphericDemand() {
        return pressureSink != null || atmosphericOutlet != null;
    }

    @Nullable AtmosphereState sampleIntake() {
        AtmosphericPipeMouth mouth = atmosphericMouth;
        long version = version();
        if (mouth == null || !current(version) || !available.getAsBoolean()) {
            return null;
        }

        AtmosphereState sample = mouth.sampleIntake();
        if (!current(version)) {
            return null;
        }

        return sample;
    }

    long refillRemainder(long now, LocalGasNode recipient, AtmosphereState sample, BooleanSupplier pathCurrent, ObjLongConsumer<GasStack> receipt) {
        AtmosphericPipeMouth mouth = atmosphericMouth;
        long version = version();
        if (mouth == null || !current(version) || !available.getAsBoolean()) {
            return 0;
        }

        PipePageRuntime page = recipient.owner;
        BlockPos destination = recipient.storagePosition;
        if (page != null) {
            destination = recipient.start == null ? page.storage.origin : recipient.start;
        }

        if (destination == null) {
            return 0;
        }

        ExchangeAttempt attempt = new ExchangeAttempt();
        Throwable exchangeFailure = null;
        try {
            attempt.holdPages(target, recipient);
            return mouth.refillRemainder(now, recipient.access(), destination, sample, pipeSupplyPressure(sample), () -> current(version) && available.getAsBoolean() && current(version) && pathCurrent.getAsBoolean(), (gas, amount) -> GasPressureTransferService.settleConfirmedDelivery(amount, filled -> recordDelivery(now, FlowDirection.IN, gas, filled), filled -> receipt.accept(gas, filled)));
        }
        catch (RuntimeException | Error failure) {
            exchangeFailure = failure;
            throw failure;
        }
        finally {
            attempt.finish(exchangeFailure);
        }
    }

    void sampleAndWake(long now) {
        DimensionGasWorkQueue queue = workQueue();
        if (pressureSink != null || atmosphericOutlet != null) {
            queue.sampleAtmosphericReceiver(target, now);
        }

        if (!shouldWake.test(now) || !current(version()) || queue.isWaitingForAllowance(this)) {
            return;
        }

        queue.offer(this, false);
    }

    void observePipeEnd(@Nullable PipeEnd end) {
        pipeEnd = end;
    }

    private void recordDelivery(long now, FlowDirection direction, GasStack gas, long filled) {
        if (filled <= 0) {
            return;
        }

        target.recordFlow(pipeEnd, now, direction == FlowDirection.IN, gas, filled);
        owner().inventoryChanged(target);
    }
}
