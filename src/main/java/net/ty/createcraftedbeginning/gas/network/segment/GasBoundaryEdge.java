package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.ty.createcraftedbeginning.api.atmosphere.AtmosphereState;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.AtmosphericOutletDemand;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.BoundaryQuota;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.BoundaryTransfer;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.FlowDirection;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.ScheduledEdge;
import net.ty.createcraftedbeginning.gas.network.segment.PipeFairnessFrontier.Region;
import net.ty.createcraftedbeginning.gas.network.segment.PipeOutletFairness.Service;
import net.ty.createcraftedbeginning.gas.network.segment.PipeTerminal.Provider;
import net.ty.createcraftedbeginning.gas.network.segment.StraightPipeInflow.PipeEnd;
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
    private boolean pumpedRelief;
    private @Nullable PipeEnd pipeEnd;
    private @Nullable PressureSinkConnection pressureSink;
    private @Nullable Provider terminal;
    private boolean intake;
    private int deviceCount;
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
        if (pressureSink == null && atmosphericMouth == null && atmosphericOutlet == null && terminal == null) {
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
        if (isOpenPipeMouth() && ReducingPipeLine.exchange(this, target, now)) {
            return;
        }

        if (pumpedRelief && available.getAsBoolean()) {
            long before = version();
            PipePumpStage.relieve(this, now);
            if (!current(before)) {
                return;
            }
        }

        DimensionGasWorkQueue queue = workQueue();
        long version = version();
        ExchangeAttempt attempt = new ExchangeAttempt();
        Throwable exchangeFailure = null;
        try {
            GatedPipeLine line = isOpenPipeMouth() ? GatedPipeLine.find(target, pipeEnd) : null;
            if (line == null) {
                attempt.holdPages(target, null);
            }
            else {
                attempt.holdRoute(line.pages());
            }

            if (target.owner != null && (atmosphericMouth != null || terminal != null)) {
                queue.settlement.offer(this, target, intake);
            }

            transfer.exchange(now, target.inletAt(pipeEnd), () -> current(version) && available.getAsBoolean() && current(version), new BoundaryQuota() {
                private @Nullable Service service;
                private @Nullable Object receiver;
                private long receiverCapacity;
                private boolean joint;

                @Override
                public GasPressureTransferEndpoint atmosphericPort(GasPressureTransferEndpoint local, boolean intake, GasStack gas) {
                    if (line == null || !line.accepts(intake, gas)) {
                        return local;
                    }

                    joint = true;
                    return line.endpoint();
                }

                @Override
                public boolean allowsAtmosphericIntake(AtmosphereState sample) {
                    return current(version) && available.getAsBoolean() && acceptsSample(sample) && current(version) && queue.allowsAtmosphericIntake(GasBoundaryEdge.this, sample, now);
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

                    if (joint && line != null) {
                        line.confirm(now, gas, amount, direction == FlowDirection.IN);
                    }

                    recordDelivery(now, direction, gas, amount);
                }

                @Override
                public void retryNextTick() {
                    if (!current(version)) {
                        return;
                    }

                    wake();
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

    long passiveBackpressure() {
        if (atmosphericMouth == null) {
            return -1;
        }

        return atmosphericMouth.exhaustPressure(null);
    }

    boolean isPassiveRelief() {
        return auxiliary && !pumpedRelief;
    }

    boolean isPumpedRelief() {
        return pumpedRelief;
    }

    void enablePumpedRelief() {
        pumpedRelief = true;
    }

    boolean permitsRoute(boolean supply) {
        return (atmosphericMouth != null || terminal != null && intake == supply) && isSchedulable() && isRouteLive();
    }

    boolean currentRoute(long version) {
        return current(version) && isRouteLive() && available.getAsBoolean() && current(version);
    }

    @Nullable PipeTerminal terminal(long now, @Nullable GasStack gas) {
        if (terminal != null) {
            return terminal.quote(now, gas);
        }

        if (atmosphericMouth instanceof OpenPipeAtmosphere open) {
            return open.terminal(now, gas);
        }

        return null;
    }

    void confirmRoute(long now, boolean incoming, GasStack gas, long amount, boolean stored) {
        deliveryTick = now;
        deliveredTo = incoming ? target : null;
        target.recordFlow(pipeEnd, now, incoming, gas, amount);
        if (!stored) {
            return;
        }

        owner().inventoryChanged(target);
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
        if (membership == null) {
            return;
        }

        membership.setRotationBlocked(!(mouth instanceof OpenPipeAtmosphere));
    }

    boolean isOpenPipeMouth() {
        return atmosphericMouth instanceof OpenPipeAtmosphere;
    }

    long pipeSupplyPressure(AtmosphereState sample) {
        return Math.min(sample.pressurePa(), target.contents().getMaxPressurePa());
    }

    long refillForTank(long now, GasStack deliveredGas, long delivered, BooleanSupplier tankConnected, @Nullable GatedPipeLine line) {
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

        GasPressureTransferEndpoint port = line == null ? target.inletAt(pipeEnd) : line.endpoint();
        return mouth.refill(now, port, pipeEnd.cell(), sample, supplyPressurePa, remaining, () -> current(version) && available.getAsBoolean() && tankConnected.getAsBoolean() && current(version), (gas, amount) -> {
            if (line != null) {
                line.confirm(now, gas, 0, false);
            }

            recordDelivery(now, FlowDirection.IN, gas, amount);
        });
    }

    void bindTerminal(Provider provider, boolean supply, int devices) {
        terminal = provider;
        intake = supply;
        deviceCount = devices;
    }

    int deviceCount() {
        return deviceCount;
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
        if (sample != null && !acceptsSample(sample)) {
            return null;
        }

        if (!current(version)) {
            return null;
        }

        return sample;
    }

    long refillRemainder(long now, LocalGasNode recipient, AtmosphereState sample, boolean wakeTransit, BooleanSupplier pathCurrent, ObjLongConsumer<GasStack> receipt) {
        AtmosphericPipeMouth mouth = atmosphericMouth;
        long version = version();
        if (reducingTick == now || mouth == null || !current(version) || !available.getAsBoolean()) {
            return 0;
        }

        BlockPos destination = recipient.position();
        if (destination == null) {
            return 0;
        }

        ExchangeAttempt attempt = new ExchangeAttempt();
        Throwable exchangeFailure = null;
        try {
            attempt.holdPages(target, recipient);
            return mouth.refillRemainder(now, recipient.access(), destination, sample, pipeSupplyPressure(sample), () -> current(version) && available.getAsBoolean() && current(version) && pathCurrent.getAsBoolean(), (gas, amount) -> GasPressureTransferService.settleConfirmedDelivery(amount, filled -> confirmRoute(now, true, gas, filled, wakeTransit), filled -> receipt.accept(gas, filled)));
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

        queue.settlement.changed(target, true);
        wake();
    }

    void observePipeEnd(@Nullable PipeEnd end) {
        pipeEnd = end;
    }

    private boolean acceptsSample(AtmosphereState sample) {
        return target.smartGate() == null || target.accepts(new GasStack(sample.gas(), 1));
    }

    private void recordDelivery(long now, FlowDirection direction, GasStack gas, long filled) {
        if (filled <= 0) {
            return;
        }

        confirmRoute(now, direction == FlowDirection.IN, gas, filled, true);
    }
}
