package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;
import net.ty.createcraftedbeginning.api.atmosphere.AtmosphereState;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.AtmosphericOutletDemand;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.Drive;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.FlowObservation;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.Recovery;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.ScheduledEdge;
import net.ty.createcraftedbeginning.gas.network.segment.PipeFairnessFrontier.Region;
import net.ty.createcraftedbeginning.gas.network.segment.PipeOutletFairness.Service;
import net.ty.createcraftedbeginning.gas.network.segment.PipePageConnections.PageContact;
import net.ty.createcraftedbeginning.gas.network.segment.StraightPipeInflow.PipeEnd;
import net.ty.createcraftedbeginning.gas.network.segment.routing.GasDevicePath;
import net.ty.createcraftedbeginning.gas.network.segment.routing.GasDevicePath.InventoryConnection;
import net.ty.createcraftedbeginning.gas.network.segment.routing.GasDevicePath.TailDrive;
import net.ty.createcraftedbeginning.gas.network.segment.scheduling.PipeTopologyForest.EdgeRegistration;
import net.ty.createcraftedbeginning.gas.storage.CreativeGasReservoir;
import net.ty.createcraftedbeginning.gas.transfer.GasBoundaryFlow;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferEndpoint;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService.PassiveAdmission;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService.PassiveConnection;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService.TransferCustody;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Objects;
import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.ObjLongConsumer;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasTransferEdge extends ScheduledEdge implements EdgeRegistration {
    private final LocalGasNode left;
    private final LocalGasNode right;
    private final BooleanSupplier available;
    private final Runnable receipt;
    private final @Nullable Recovery recovery;
    private final @Nullable Drive drive;
    private final @Nullable BiPredicate<LocalGasNode, GasStack> gate;
    private final boolean sharedRightPort;
    private final @Nullable StraightPipeSpans seamSpans;
    private boolean joined;
    private boolean transparent;
    private @Nullable GasDevicePath drivePath;
    private @Nullable PipePumpStage pumpStage;
    private @Nullable FlowObservation observation;
    private @Nullable PipeEnd leftPipeEnd;
    private @Nullable PipeEnd rightPipeEnd;
    private @Nullable AtmosphericOutletDemand atmosphericDriveDemand;
    private @Nullable GasBoundaryEdge directTankIntake;

    GasTransferEdge(LocalGasExchange owner, LocalGasNode left, LocalGasNode right, BooleanSupplier available, Runnable receipt, @Nullable Drive drive, @Nullable BiPredicate<LocalGasNode, GasStack> gate, @Nullable Recovery recovery, boolean sharedRightPort, @Nullable BooleanSupplier routeLive, @Nullable StraightPipeSpans seamSpans) {
        super(owner, routeLive);
        this.seamSpans = seamSpans;
        transparent = seamSpans != null;
        this.sharedRightPort = sharedRightPort;
        this.gate = gate;
        this.available = available;
        this.receipt = receipt;
        this.recovery = recovery;
        this.drive = drive;
        this.left = left;
        this.right = right;
    }

    @Override
    boolean holdsPort(LocalGasNode node) {
        return super.holdsPort(node) && (!sharedRightPort || right != node);
    }

    @Override
    void fairnessTopologyChanged() {
        DimensionGasWorkQueue queue = workQueue();
        queue.topologyChanged(left);
        queue.topologyChanged(right);
    }

    @Override
    @Nullable LocalGasNode fairPeer(LocalGasNode pipe) {
        if (!transparent || pipe.owner == null || !isFairConnectionAvailable()) {
            return null;
        }

        LocalGasNode peer = other(pipe);
        if (peer == null || peer.owner == null) {
            return null;
        }

        return peer;
    }

    @Override
    boolean isFairOutlet(LocalGasNode pipe) {
        LocalGasNode peer = other(pipe);
        return peer != null && pipe.owner != null && drive == null && seamSpans == null
            && (!transparent || peer.owner == null) && isFairConnectionAvailable();
    }

    @Override
    @Nullable Object fairDemand(Region region, LocalGasNode pipe, GasStack gas) {
        LocalGasNode peer = other(pipe);
        if (peer == null || !isFairOutlet(pipe) || region.includes(peer)) {
            return null;
        }

        GasStack localGas = pipe.contents().getGasStack();
        if (!localGas.isEmpty() && !GasStack.isSameGasSameComponents(gas, localGas)
            || peer.pressure() > pipe.pressure() && !peer.contents().getGasStack().isEmpty()) {
            return null;
        }

        if (!canReceive(pipe, peer, gas, GasPressureLimits.SAFE_PRESSURE_PA)) {
            return null;
        }

        return peer.inventory.getCompartmentIdentity();
    }

    @Override
    boolean current(long version) {
        return super.current(version) && isRouteLive();
    }

    @Override
    void controlChanged(boolean open) {
        super.controlChanged(open);
        if (gate == null && drive == null) {
            return;
        }

        fairnessTopologyChanged();
    }

    @Override
    boolean drawsAtmosphere(long now, LocalGasNode from, AtmosphereState sample, GasStack gas, GasPressureTransferEndpoint source) {
        LocalGasNode peer = atmospherePeer(from, gas);
        if (peer == null) {
            return false;
        }

        if (drive != null) {
            AtmosphericOutletDemand demand = atmosphericDriveDemand;
            return demand != null && demand.draws(now, sample, gas);
        }

        return peer.storagePosition != null && PipeAtmosphericDemand.canFill(source, peer.access());
    }

    @Override
    void disconnect() {
        workQueue().settlement.retire(this);
        super.disconnect();
        removeFromNeighbors(left);
        removeFromNeighbors(right);
        StraightPipeSpans spans = seamSpans;
        if (!joined || spans == null) {
            return;
        }

        joined = false;
        StraightPipeInflow.discardAt(left);
        spans.cutSeam(left, right);
    }

    @Override
    void validateRetryBindings() {
        if (seamSpans != null) {
            return;
        }

        left.span();
        right.span();
    }

    @Override
    void exchange(long now) {
        DimensionGasWorkQueue queue = workQueue();
        StraightPipeSpans spans = seamSpans;
        if (spans != null) {
            long seamVersion = version();
            try {
                join(spans);
            }
            catch (RuntimeException | Error failure) {
                if (current(seamVersion)) {
                    try {
                        queue.offer(this, false);
                    }
                    catch (RuntimeException | Error retryFailure) {
                        suppressFailure(failure, retryFailure);
                    }
                }

                throw failure;
            }

            if (joined || recovery == null || !available.getAsBoolean()) {
                return;
            }
        }

        PipePumpStage stage = pumpStage;
        if (stage != null) {
            stage.exchangeSeries(now);
            if (!isFairConnectionAvailable()) {
                return;
            }
        }

        if (left.owner != null && right.inventory instanceof CreativeGasReservoir tank && drive == null) {
            offerSettlement(left, tank);
        }
        else if (right.owner != null && left.inventory instanceof CreativeGasReservoir tank && drive == null) {
            offerSettlement(right, tank);
        }
        else if (drivePath != null && left.owner != null && (right.ordinaryTank || right.inventory instanceof CreativeGasReservoir)) {
            queue.settlement.offer(this, left, GasBoundaryFlow.DRAIN, settlementPressure(now, left, GasBoundaryFlow.DRAIN, null));
        }

        double leftPressure = left.pressure();
        double rightPressure = right.pressure();
        if (drive == null && leftPressure == rightPressure) {
            if (leftPressure > GasPressure.VACUUM_PA) {
                queue.offerRemainder(this, left, right);
                queue.offerRemainder(this, right, left);
            }

            return;
        }

        boolean forward = drive != null || leftPressure > rightPressure;
        LocalGasNode source = forward ? left : right;
        LocalGasNode target = forward ? right : left;
        if (target.owner != null && (!transparent || source.owner == null)) {
            queue.withdrawOutlet(target, source.inventory.getCompartmentIdentity(), source.contents().getGasStack());
        }

        EdgeConnection connection = new EdgeConnection(version());
        Recovery retainTransfer = Objects.requireNonNull(recovery, "A gas exchange edge transferring inventory must have a recovery handler.");
        ExchangeAttempt attempt = new ExchangeAttempt();
        Throwable exchangeFailure = null;
        try {
            OutletAdmission admission = outletAdmission(source, target, now);
            ObjLongConsumer<GasStack> confirmDelivery = (gas, amount) -> {
                if (admission != null) {
                    admission.confirm(amount);
                }

                recordDelivery(now, target, gas, amount);
            };
            Consumer<TransferCustody> retain = custody -> custody.settleAndRetain(amount -> confirmDelivery.accept(custody.gas(), amount), entry -> retainTransfer.retain(source, target, entry));
            attempt.holdPages(source, target);
            if (drive != null) {
                drive.transfer(now, source, target, connection, retain, confirmDelivery);
                return;
            }

            Predicate<GasStack> accepted = gate == null ? null : gas -> gate.test(source, gas) && connection.isCurrent();
            long confirmed = GasPressureTransferService.transferAtomically(source.access(), target.inletAt(target == left ? leftPipeEnd : rightPipeEnd), Long.MAX_VALUE, connection, accepted, retain, confirmDelivery, admission);
            if (admission != null && admission.admitted > confirmed) {
                admission.reject();
            }

            if (confirmed == 0 && connection.isCurrent()) {
                queue.offerRemainder(this, source, target);
                queue.offerRemainder(this, target, source);
            }

            if (confirmed == 0 || directTankIntake == null || target != left || !connection.isCurrent()) {
                return;
            }

            long refill = directTankIntake.refillForTank(now, target.contents().getGasStack(), confirmed, connection);
            if (refill <= 0) {
                return;
            }

            long additional = GasPressureTransferService.transferAtomically(source.access(), target.access(), refill, connection, accepted, retain, confirmDelivery, admission);
            if (admission != null && admission.admitted > additional) {
                admission.reject();
            }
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
        LocalGasNode peer = other(pipe);
        if (peer == null) {
            return -1;
        }

        GasDevicePath path = drivePath;
        if (path != null) {
            if (!isFairConnectionAvailable()) {
                return -1;
            }

            Direction output = path.driveOutput();
            if (direction == GasBoundaryFlow.FILL && pipe == right && output != null) {
                return path.refillPressure(now, output, left.access(), gas);
            }

            if (direction != GasBoundaryFlow.DRAIN || pipe != left) {
                return -1;
            }

            if (right.ordinaryTank) {
                return path.drainPressure(now, right.access(), gas);
            }

            TailDrive quote = path.tailDrive(now, gas);
            if (quote == null || !(right.inventory instanceof CreativeGasReservoir sink)) {
                return -1;
            }

            return quote.fixedOutletDrainFloor(sink.getFixedPressurePa());
        }

        boolean filling = direction == GasBoundaryFlow.FILL;
        if (!(peer.inventory instanceof CreativeGasReservoir tank) || !isFairConnectionAvailable() || gas != null && gate != null && !gate.test(filling ? peer : pipe, gas)) {
            return -1;
        }

        if (filling && (tank.getFixedPressurePa() == 0 || tank.getGasStack().isEmpty() || gas != null && peer.access().simulateDrainAmount(gas, 1) != 1)) {
            return -1;
        }

        return tank.getFixedPressurePa();
    }

    void setPumpStage(PipePumpStage stage) {
        pumpStage = stage;
    }

    @Nullable PipePumpStage pumpStage() {
        return pumpStage;
    }

    InventoryConnection connection() {
        return new EdgeConnection(version());
    }

    void allowFairPipeLink() {
        transparent = true;
        fairnessTopologyChanged();
    }

    void tryJoinSeam() {
        StraightPipeSpans spans = seamSpans;
        if (spans == null) {
            return;
        }

        join(spans);
    }

    void observe(FlowObservation observation) {
        this.observation = observation;
    }

    void bindDirectTankIntake() {
        if (!left.ordinaryTank || right.owner == null || right.cells() != 1 || right.edges.size() != 2) {
            return;
        }

        for (ScheduledEdge edge : right.edges) {
            if (!(edge instanceof GasBoundaryEdge boundary) || !boundary.isOpenPipeMouth()) {
                continue;
            }

            directTankIntake = boundary;
            return;
        }
    }

    void observePipeEnds(@Nullable PipeEnd left, @Nullable PipeEnd right) {
        if (leftPipeEnd != null || rightPipeEnd != null) {
            return;
        }

        leftPipeEnd = left;
        rightPipeEnd = right;
    }

    boolean hasDrive() {
        return drive != null;
    }

    void admitAtmosphericDrive(AtmosphericOutletDemand demand) {
        atmosphericDriveDemand = demand;
    }

    @Nullable LocalGasNode atmospherePeer(LocalGasNode from, GasStack gas) {
        LocalGasNode peer = other(from);
        long version = version();
        if (peer == null || seamSpans != null || drive != null && from != left || !current(version) || !available.getAsBoolean() || gate != null && !gate.test(from, gas) || !current(version)) {
            return null;
        }

        return peer;
    }

    void bindDrivePath(GasDevicePath path) {
        drivePath = path;
    }

    boolean hasFixedBoundary(GasBoundaryFlow direction) {
        LocalGasNode boundary = direction == GasBoundaryFlow.FILL ? left : right;
        return drive == null || boundary.inventory instanceof CreativeGasReservoir;
    }

    @Nullable TailDrive quoteRelay(long now, LocalGasNode source, @Nullable GasStack gas, GasBoundaryFlow direction) {
        GasDevicePath path = drivePath;
        if (path == null || source != left) {
            return null;
        }

        TailDrive quote = path.tailDrive(now, gas);
        if (quote == null || direction == GasBoundaryFlow.FILL) {
            return quote;
        }

        GasPressureCompartment receiver = right.contents();
        long stored = receiver.getStoredAmount();
        if (stored >= receiver.getMaxAmount() || !quote.allowsDelivery(stored + 1, receiver.getVolume())) {
            return null;
        }

        return quote;
    }

    boolean admitsRelay(LocalGasNode from, @Nullable GasStack gas) {
        long version = version();
        return seamSpans == null && current(version) && available.getAsBoolean() && (gas == null || gate == null || gate.test(from, gas)) && current(version);
    }

    boolean relayBoundaryUnit(long now, LocalGasNode source, LocalGasNode target, GasStack gas, GasBoundaryFlow direction, double nearPressure, double farPressure, BooleanSupplier boundaryOpen) {
        TailDrive quote = quoteRelay(now, source, gas, direction);
        if (drive != null && quote == null) {
            return false;
        }

        Recovery retainTransfer = Objects.requireNonNull(recovery, "A boundary relay must have a local recovery handler.");
        long version = version();
        BooleanSupplier connected = () -> boundaryOpen.getAsBoolean() && current(version) && admitsRelay(source, gas) && current(version) && boundaryOpen.getAsBoolean() && (quote == null || quote.current(now));
        ExchangeAttempt attempt = new ExchangeAttempt();
        Throwable exchangeFailure = null;
        try {
            attempt.holdPages(source, target);
            boolean canFlowBack = quote == null && target.pressure() >= source.pressure();
            ObjLongConsumer<GasStack> receipt = (sent, amount) -> {
                if (quote == null) {
                    if (canFlowBack) {
                        retryAfter(now + 1);
                    }

                    recordDelivery(now, target, sent, amount);
                    return;
                }

                GasPressureTransferService.settleConfirmedDelivery(amount, confirmed -> quote.recordDelivery(now, confirmed), confirmed -> recordDelivery(now, target, sent, confirmed));
            };
            Consumer<TransferCustody> retain = custody -> custody.settleAndRetain(amount -> receipt.accept(custody.gas(), amount), entry -> retainTransfer.retain(source, target, entry));
            long pressureRisePa = quote == null ? 0 : quote.pressureRisePa();
            return GasPressureTransferService.relayBoundaryUnitAtomically(source.access(), target.access(), gas, direction, nearPressure, farPressure, pressureRisePa, connected, retain, receipt) == 1;
        }
        catch (RuntimeException | Error failure) {
            exchangeFailure = failure;
            throw failure;
        }
        finally {
            attempt.finish(exchangeFailure);
        }
    }

    void recordDelivery(long now, LocalGasNode target, GasStack gas, long filled) {
        if (filled <= 0) {
            return;
        }

        boolean intoLeft = target == left;
        boolean intoRight = target == right;
        left.recordFlow(leftPipeEnd, now, intoLeft, gas, filled);
        right.recordFlow(rightPipeEnd, now, intoRight, gas, filled);

        Throwable failure = null;
        try {
            receipt.run();
        }
        catch (RuntimeException | Error receiptFailure) {
            failure = receiptFailure;
        }

        FlowObservation observer = observation;
        if (observer != null) {
            try {
                observer.record(now, target, gas, filled);
            }
            catch (RuntimeException | Error observationFailure) {
                failure = retainFailure(failure, observationFailure);
            }
        }

        LocalGasExchange exchange = owner();
        try {
            exchange.inventoryChanged(left);
        }
        catch (RuntimeException | Error wakeFailure) {
            failure = retainFailure(failure, wakeFailure);
        }

        try {
            exchange.inventoryChanged(right);
        }
        catch (RuntimeException | Error wakeFailure) {
            failure = retainFailure(failure, wakeFailure);
        }

        throwIfFailed(failure);
    }

    @Nullable LocalGasNode other(LocalGasNode node) {
        if (node == left) {
            return right;
        }

        if (node == right) {
            return left;
        }

        return null;
    }

    private void offerSettlement(LocalGasNode pipe, CreativeGasReservoir tank) {
        PipeBoundarySettlement settlement = workQueue().settlement;
        long pressure = tank.getFixedPressurePa();
        if (pressure > 0 && tank.getStoredAmount() > 0) {
            settlement.offer(this, pipe, GasBoundaryFlow.FILL, pressure);
        }

        settlement.offer(this, pipe, GasBoundaryFlow.DRAIN, pressure);
    }

    private boolean isFairConnectionAvailable() {
        return new EdgeConnection(version()).getAsBoolean();
    }

    private boolean canReceive(LocalGasNode source, LocalGasNode target, GasStack gas, long pressurePa) {
        return (gate == null || gate.test(source, gas)) && target.access().simulateFillAmount(gas, 1, pressurePa) > 0;
    }

    private @Nullable OutletAdmission outletAdmission(LocalGasNode source, LocalGasNode target, long now) {
        if (source.owner == null || drive != null || transparent && target.owner != null) {
            return null;
        }

        GasStack gas = source.contents().getGasStack();
        Service service = workQueue().service(source, target, gas, now);
        if (service == null) {
            return null;
        }

        return new OutletAdmission(service, source, target, gas, now);
    }

    private void join(StraightPipeSpans spans) {
        if (joined || !available.getAsBoolean()) {
            return;
        }

        if (!spans.join(left, right, this::fairnessTopologyChanged)) {
            return;
        }

        joined = true;
        setEnabled(false);
        StraightPipeInflow.discardAt(left);
        StraightPipeInflow.discardAt(right);
    }

    private final class OutletAdmission implements PassiveAdmission {
        private final Service service;
        private final LocalGasNode source;
        private final LocalGasNode target;
        private final GasStack gas;
        private final Object receiver;
        private final long now;
        private long receiverCapacity;
        private long admitted;

        private OutletAdmission(Service service, LocalGasNode source, LocalGasNode target, GasStack gas, long now) {
            this.service = service;
            this.source = source;
            this.target = target;
            this.gas = gas;
            this.now = now;
            receiver = target.inventory.getCompartmentIdentity();
        }

        @Override
        public long allow(long possible, boolean receiverLimited) {
            if (possible <= 0) {
                if (!canReceive(source, target, gas, GasPressure.floor(source.pressure()))) {
                    reject();
                }

                return 0;
            }

            if (receiverLimited) {
                receiverCapacity = possible;
            }

            admitted = service.allowance(receiver, now, possible);
            if (admitted < possible) {
                retryAfter(now);
            }

            return admitted;
        }

        @Override
        public void reject() {
            service.withdraw(receiver);
        }

        private void confirm(long amount) {
            service.confirm(receiver, now, amount, receiverCapacity > 0 && amount >= receiverCapacity);
        }
    }

    private final class EdgeConnection implements InventoryConnection, PassiveConnection {
        private final long version;

        private EdgeConnection(long version) {
            this.version = version;
        }

        @Override
        public boolean getAsBoolean() {
            return isCurrent() && available.getAsBoolean() && isCurrent();
        }

        @Override
        public boolean canReuseAfterRead(GasStack gas) {
            return available instanceof PageContact && seamSpans == null && drive == null && gate == null
                && gas.getGasType().getClass() == Gas.class && gas.isComponentsPatchEmpty();
        }

        @Override
        public void offerDrivePressure(double pressure) {
            if (right.owner == null || drivePath == null || !isCurrent()) {
                return;
            }

            workQueue().settlement.offer(GasTransferEdge.this, right, GasBoundaryFlow.FILL, pressure);
        }

        @Override
        public boolean isCurrent() {
            return current(version);
        }
    }
}
