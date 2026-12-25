package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.atmosphere.AtmosphereState;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment.PressureModel;
import net.ty.createcraftedbeginning.gas.network.segment.GatedPipeLine.OutletWatch;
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
import net.ty.createcraftedbeginning.gas.network.segment.scheduling.PipeTopologyForest.EdgeRegistration;
import net.ty.createcraftedbeginning.gas.storage.GasTank;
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
    private static final long RECHECK_DUE = Long.MIN_VALUE;
    private final LocalGasNode left;
    private final LocalGasNode right;
    private final BooleanSupplier available;
    private final Runnable receipt;
    private final @Nullable Recovery recovery;
    private final @Nullable Drive drive;
    private final @Nullable BiPredicate<LocalGasNode, GasStack> gate;
    private final boolean sharedRightPort;
    private final @Nullable StraightPipeSpans seamSpans;
    private long passageCeilingPa = Long.MAX_VALUE;
    private boolean checkValve;
    private boolean passage;
    private boolean joined;
    private boolean transparent;
    private @Nullable GasDevicePath devicePath;
    private @Nullable PipePumpStage pumpStage;
    private @Nullable FlowObservation observation;
    private @Nullable PipeEnd leftPipeEnd;
    private @Nullable PipeEnd rightPipeEnd;
    private @Nullable AtmosphericOutletDemand atmosphericDriveDemand;
    private @Nullable GasBoundaryEdge directTankIntake;
    private @Nullable OutletWatch outletWatch;
    private @Nullable Service waitingOutlet;
    private long outletVersion;
    long outletCheckAt;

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
        cancelOutletWatch();
        DimensionGasWorkQueue queue = workQueue();
        if (waitingOutlet != null) {
            queue.cancelOutlet(this);
            waitingOutlet = null;
        }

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
        return peer != null && pipe.owner != null && !hasDrive() && seamSpans == null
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

        if (pumpStage != null) {
            return pumpStage.drawsAtmosphere(sample.pressurePa());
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
        if (passageCeilingPa != Long.MAX_VALUE) {
            workQueue().detachReducer();
        }

        if (passage) {
            LocalGasNode low = left.positivePassage == this ? left : right;
            LocalGasNode high = low == left ? right : left;
            low.positivePassage = null;
            high.negativePassage = null;
        }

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
        cancelOutletWatch();
        DimensionGasWorkQueue queue = workQueue();
        Service recheck = waitingOutlet;
        if (recheck != null) {
            waitingOutlet = null;
            if (outletCheckAt != RECHECK_DUE) {
                queue.cancelOutlet(this);
                recheck = null;
            }
        }

        StraightPipeSpans spans = seamSpans;
        if (spans != null) {
            long seamVersion = version();
            try {
                join(spans);
            }
            catch (RuntimeException | Error failure) {
                if (current(seamVersion)) {
                    try {
                        wake();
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

        if (reducingTick == now || (passage || transparent || directStorage()) && ReducingPipeLine.exchange(this, right, now)) {
            return;
        }

        PipePumpStage stage = pumpStage;
        if (stage != null) {
            if (!isFairConnectionAvailable()) {
                return;
            }

            queue.schedulePump(stage, false);
            if (stage.regulated()) {
                return;
            }
        }

        if (drive != null && devicePath != null && (left.owner != null || right.owner != null)) {
            queue.settlement.offer(this, left, right);
        }
        else if (drive == null && (left.owner != null && right.inventory.getPressureModel() == PressureModel.FIXED || right.owner != null && left.inventory.getPressureModel() == PressureModel.FIXED)) {
            queue.settlement.offer(this, left, right);
            queue.settlement.offer(this, right, left);
        }

        double leftPressure = left.pressure();
        double rightPressure = right.pressure();
        GatedPipeLine line = jointLine(leftPressure, rightPressure);
        if (line != null) {
            if (line.awaitsConnection()) {
                wake();
                return;
            }

            rightPressure = line.pressure();
        }

        if (checkValve && passageCeilingPa > 0 && leftPressure > passageCeilingPa && rightPressure == passageCeilingPa) {
            queue.settlement.offer(this, left, right);
        }

        if (checkValve && leftPressure < rightPressure) {
            return;
        }

        if (drive == null && leftPressure == rightPressure) {
            if (leftPressure <= GasPressure.VACUUM_PA) {
                return;
            }

            queue.offerRemainder(this, left, right);
            if (!queue.offerRemainder(this, right, left)) {
                watchJointOutlet(line);
            }

            return;
        }

        long limit = Long.MAX_VALUE;
        if (passageCeilingPa < GasPressureLimits.SAFE_PRESSURE_PA) {
            GasPressureCompartment outlet = right.contents();
            limit = GasPressure.amount(outlet.getVolume(), passageCeilingPa) - outlet.getStoredAmount();
            if (limit <= 0) {
                return;
            }
        }

        boolean forward = drive != null || leftPressure > rightPressure;
        if (membership != null) {
            membership.observeDirection(forward);
        }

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
            OutletAdmission admission = outletAdmission(source, target, now, line, recheck);
            ObjLongConsumer<GasStack> confirmDelivery = (gas, amount) -> {
                if (admission != null) {
                    admission.confirm(amount);
                }

                if (line != null) {
                    if (left.elbow && amount > 0) {
                        LocalGasExchange.wake(left.edges);
                    }

                    line.confirm(now, gas, amount, target == right);
                }

                recordDelivery(now, target, gas, amount);
            };
            Consumer<TransferCustody> retain = custody -> custody.settleAndRetain(amount -> confirmDelivery.accept(custody.gas(), amount), entry -> retainTransfer.retain(source, target, entry));
            if (line == null) {
                attempt.holdPages(source, target);
            }
            else {
                if (left.owner != null) {
                    line.pages().add(left.owner);
                }

                attempt.holdRoute(line.pages());
            }

            if (drive != null) {
                drive.transfer(now, source, target, connection, retain, confirmDelivery);
                return;
            }

            Predicate<GasStack> accepted = gate == null ? null : gas -> gate.test(source, gas) && connection.isCurrent();
            GasPressureTransferEndpoint from = line != null && source == right ? line.endpoint() : source.access();
            GasPressureTransferEndpoint to = line != null && target == right ? line.endpoint() : target.inletAt(target == left ? leftPipeEnd : rightPipeEnd);
            long confirmed = GasPressureTransferService.transferAtomically(from, to, limit, connection, accepted, retain, confirmDelivery, admission);
            if (admission != null && admission.admitted > confirmed) {
                admission.reject();
            }

            if (confirmed == 0 && connection.isCurrent()) {
                boolean handled = queue.offerRemainder(this, source, target);
                queue.offerRemainder(this, target, source);
                if (!handled && target == left) {
                    watchJointOutlet(line);
                }
            }

            GasBoundaryEdge intake = directTankIntake;
            if (confirmed == 0 || intake == null || target != left || !connection.isCurrent()) {
                return;
            }

            boolean connected = line == null ? intake.pipe().contents() == source.contents() : line.reaches(intake.pipe());
            if (!connected) {
                return;
            }

            long refill = intake.refillForTank(now, target.contents().getGasStack(), confirmed, connection, line);
            if (refill <= 0) {
                return;
            }

            long additional = GasPressureTransferService.transferAtomically(from, target.access(), refill, connection, accepted, retain, confirmDelivery, admission);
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

    void setPumpStage(PipePumpStage stage) {
        pumpStage = stage;
        if (membership == null) {
            return;
        }

        membership.markPump();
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

    long passageCeilingPa() {
        return passageCeilingPa;
    }

    void bindCheckValve(long ceilingPa) {
        passageCeilingPa = ceilingPa;
        if (ceilingPa != Long.MAX_VALUE) {
            workQueue().attachReducer();
        }

        checkValve = true;
        bindPassage(left.upperHalf ? right : left, left.upperHalf ? left : right);
    }

    void bindPassage(LocalGasNode low, LocalGasNode high) {
        passage = true;
        low.positivePassage = this;
        high.negativePassage = this;
    }

    boolean crossedPassage(long now) {
        return reducingTick == now || passage && deliveryTick == now;
    }

    boolean passageAvailable() {
        if (!isFairConnectionAvailable()) {
            return false;
        }

        if (passageCeilingPa == Long.MAX_VALUE || right.contents().getStoredAmount() > 0) {
            return true;
        }

        for (ScheduledEdge next : right.edges) {
            if (next == this || !(next instanceof GasTransferEdge link) || !link.isFairConnectionAvailable()) {
                continue;
            }

            LocalGasNode peer = link.other(right);
            if (peer != null && peer.storagePosition != null && peer.pressure() >= passageCeilingPa) {
                return false;
            }
        }

        return true;
    }

    boolean permitsPassageFrom(LocalGasNode node) {
        return !checkValve || node == left;
    }

    boolean directional() {
        return checkValve;
    }

    boolean passiveCheckValve() {
        return checkValve && passageCeilingPa == Long.MAX_VALUE && devicePath == null && !hasDrive();
    }

    void bindDirectTankIntake() {
        PipePageRuntime page = right.owner;
        if (!left.ordinaryTank || page == null || right.cells() != 1) {
            return;
        }

        LocalGasNode inlet = right;
        if (page.storage.valve()) {
            inlet = page.storage.chamber(!right.upperHalf).boundNode();
            if (inlet == null) {
                return;
            }
        }
        else if (right.edges.size() != 2) {
            return;
        }

        for (ScheduledEdge edge : inlet.edges) {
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

    boolean joined() {
        return joined;
    }

    boolean supportsJointLine() {
        return left.storagePosition != null && left.owner == null && right.owner != null && rightPipeEnd != null && drive == null;
    }

    boolean supportsBendLine() {
        return left.elbow && transparent && rightPipeEnd != null && workQueue().passivePath(left) != null;
    }

    LocalGasNode seriesPipe() {
        if (right.owner != null) {
            return right;
        }

        return left;
    }

    boolean isRelayContact() {
        return left.owner != null && right.owner != null && !passage && !joined;
    }

    boolean checksTankBeforeRelay(long now) {
        double tankPressure = left.pressure();
        if (tankPressure <= 0) {
            return false;
        }

        double pipePressure = right.pressure();
        if (tankPressure == pipePressure) {
            return true;
        }

        if (deliveryTick == now - 1 && deliveredTo == left) {
            return false;
        }

        GatedPipeLine line = jointLine(tankPressure, pipePressure);
        GasPressureTransferEndpoint supply = line == null ? right.access() : line.endpoint();
        GasPressureCompartment tank = left.contents();
        double amount = PipeAtmosphericDemand.equilibriumTransfer(supply.getStoredAmount(), supply.getVolume(), tank.getStoredAmount(), tank.getVolume());
        return amount >= 0 && amount < 1;
    }

    boolean directStorage() {
        return supportsJointLine() && gate == null && !sharedRightPort;
    }

    @Nullable PipePumpStage directPump() {
        if (!left.ordinaryTank || !directStorage() || !isRouteLive()) {
            return null;
        }

        PipePumpStage pump = Objects.requireNonNull(right.owner).scheduledPump();
        if (pump == null || pump.drawsFrom(this) && left.contents().getStoredAmount() == 0) {
            return null;
        }

        return pump;
    }

    boolean isDirectReceiver() {
        return left.ordinaryTank && directStorage() && pumpStage == null && right.pressure() > left.pressure();
    }

    void resumeOutlet() {
        if (readyBatch != null || !current(outletVersion)) {
            waitingOutlet = null;
            return;
        }

        outletCheckAt = RECHECK_DUE;
        wake();
    }

    @Nullable GasTank mergeSource() {
        if (!left.ordinaryTank || !directStorage() || pumpStage != null || !Objects.requireNonNull(right.owner).storage.junction()) {
            return null;
        }

        if (!(left.contents() instanceof GasTank source) || !(right.contents() instanceof GasTank junction)
                || source.isEmpty() || !junction.isEmpty() && !source.hasSameGas(junction) || left.pressure() <= right.pressure()) {
            return null;
        }

        return source;
    }

    boolean chamberPump() {
        return pumpStage != null;
    }

    boolean hasDrive() {
        return drive != null || pumpStage != null;
    }

    void admitAtmosphericDrive(AtmosphericOutletDemand demand) {
        atmosphericDriveDemand = demand;
    }

    @Nullable LocalGasNode atmospherePeer(LocalGasNode from, GasStack gas) {
        LocalGasNode peer = other(from);
        long version = version();
        if (peer == null || seamSpans != null || !peer.accepts(gas) || drive != null && from != left || !current(version) || !available.getAsBoolean() || gate != null && !gate.test(from, gas) || !current(version)) {
            return null;
        }

        return peer;
    }

    void bindDevicePath(GasDevicePath path) {
        devicePath = path;
    }

    @Nullable GasDevicePath settlementPath() {
        return devicePath;
    }

    Relay relayMode(LocalGasNode from, LocalGasNode to, GasStack gas) {
        if (gas.isEmpty() && (gate != null || devicePath != null)) {
            return Relay.SEPARATE;
        }

        if (!admitsRelay(from, gate == null ? gas : gas.copyWithAmount(1), version())) {
            return Relay.BLOCKED;
        }

        if (transparent) {
            return Relay.SHARED;
        }

        Region region = from.representative().fairnessRegion;
        if (region == null || !region.valid() || region.includes(to)) {
            return Relay.SHARED;
        }

        PipeOutletFairness fairness = region.fairness;
        if (fairness != null && fairness.hasLead(to.inventory.getCompartmentIdentity(), gas)) {
            return Relay.SEPARATE;
        }

        return Relay.SHARED;
    }

    boolean permitsRoute(LocalGasNode from) {
        if (seamSpans != null || !permitsPassageFrom(from) || !isSchedulable() || !isRouteLive()) {
            return false;
        }

        GasDevicePath path = devicePath;
        if (path == null) {
            return drive == null;
        }

        return path.permitsTraversal(from == left);
    }

    boolean admitsRelay(LocalGasNode from, GasStack gas, long version) {
        LocalGasNode target = from == left ? right : left;
        return current(version) && available.getAsBoolean() && target.accepts(gas) && (pumpStage == null || !pumpStage.regulated() || pumpStage.acceptsOutput(gas)) && (devicePath == null || devicePath.areContactsAvailable(devicePath.devices())) && (gate == null || gate.test(from, gas)) && current(version);
    }

    void recordDelivery(long now, LocalGasNode target, GasStack gas, long filled) {
        recordDelivery(now, target, gas, filled, true, true);
    }

    void recordDelivery(long now, LocalGasNode target, GasStack gas, long filled, boolean drained, boolean stored) {
        if (filled <= 0) {
            return;
        }

        deliveryTick = now;
        deliveredTo = target;
        boolean intoLeft = target == left;
        boolean intoRight = target == right;
        if (left.ordinaryTank && membership != null) {
            membership.confirmPumpTurn(now, intoRight);
        }

        left.recordFlow(leftPipeEnd, now, intoLeft, gas, filled);
        right.recordFlow(rightPipeEnd, now, intoRight, gas, filled);

        Throwable failure = null;
        if (pumpStage != null && intoRight) {
            try {
                pumpStage.record(now, gas, filled);
            }
            catch (RuntimeException | Error pumpFailure) {
                failure = pumpFailure;
            }
        }

        try {
            receipt.run();
        }
        catch (RuntimeException | Error receiptFailure) {
            failure = retainFailure(failure, receiptFailure);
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
            if (intoLeft ? stored : drained) {
                exchange.inventoryChanged(left);
            }
        }
        catch (RuntimeException | Error wakeFailure) {
            failure = retainFailure(failure, wakeFailure);
        }

        try {
            if (intoRight ? stored : drained) {
                exchange.inventoryChanged(right);
            }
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

    private void watchJointOutlet(@Nullable GatedPipeLine line) {
        if (line == null || !left.ordinaryTank || !directStorage() || readyBatch != null || !isSchedulable() || !workQueue().allowsPassiveSharing(right)) {
            return;
        }

        outletWatch = line.watchOutlet(this);
    }

    private void cancelOutletWatch() {
        OutletWatch watch = outletWatch;
        if (watch == null) {
            return;
        }

        watch.cancel();
        outletWatch = null;
    }

    private @Nullable GatedPipeLine jointLine(double leftPressure, double rightPressure) {
        if (!left.elbow && !supportsJointLine()) {
            return null;
        }

        GatedPipeLine line = GatedPipeLine.find(right, rightPipeEnd);
        if (line == null || left.elbow && !supportsBendLine()) {
            return null;
        }

        double jointPressure = line.pressure();
        boolean filling = leftPressure > jointPressure;
        if (GatedPipeLine.opposesLocalPressure(filling, leftPressure, rightPressure) && !line.isBalanced()) {
            return null;
        }

        LocalGasNode source = filling ? left : right;
        if (!line.accepts(filling, source.contents().getGasStack())) {
            return null;
        }

        return line;
    }

    private boolean isFairConnectionAvailable() {
        return new EdgeConnection(version()).getAsBoolean();
    }

    private boolean canReceive(LocalGasNode source, LocalGasNode target, GasStack gas, long pressurePa) {
        return (gate == null || gate.test(source, gas)) && target.access().simulateFillAmount(gas, 1, pressurePa) > 0;
    }

    private @Nullable OutletAdmission outletAdmission(LocalGasNode source, LocalGasNode target, long now, @Nullable GatedPipeLine line, @Nullable Service recheck) {
        if (source.owner == null || hasDrive() || transparent && target.owner != null) {
            return null;
        }

        GasStack gas = source.contents().getGasStack();
        Service service = workQueue().service(source, target, gas, now);
        if (service == null) {
            return null;
        }

        GatedPipeLine outlet = source == right && target.ordinaryTank ? line : null;
        return new OutletAdmission(service, source, target, gas, now, outlet, service == recheck && outletVersion == version());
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

    enum Relay {
        BLOCKED,
        SEPARATE,
        SHARED
    }

    private final class OutletAdmission implements PassiveAdmission {
        private final Service service;
        private final LocalGasNode source;
        private final LocalGasNode target;
        private final GasStack gas;
        private final Object receiver;
        private final long now;
        private final @Nullable GatedPipeLine outlet;
        private long receiverCapacity;
        private long admitted;
        private boolean rechecking;
        private boolean settling;

        private OutletAdmission(Service service, LocalGasNode source, LocalGasNode target, GasStack gas, long now, @Nullable GatedPipeLine outlet, boolean rechecking) {
            this.service = service;
            this.source = source;
            this.target = target;
            this.gas = gas;
            this.now = now;
            this.outlet = outlet;
            this.rechecking = rechecking;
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

            admitted = service.allowance(receiver, now, possible, rechecking);
            settling = service.canContinueSettling(receiver);
            if (admitted == 0 && (rechecking || service.waitsForChange(now))) {
                if (!rechecking && !settling) {
                    waitingOutlet = service;
                    outletVersion = version();
                    workQueue().postponeOutlet(GasTransferEdge.this, now);
                    return 0;
                }

                rechecking = false;
                settling = true;
                admitted = possible;
            }

            if (admitted > 0 && outlet != null) {
                admitted = outlet.inletAllowance(now, gas, admitted);
            }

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
            service.confirm(receiver, now, amount, receiverCapacity > 0 && amount >= receiverCapacity, settling);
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
        public boolean isCurrent() {
            return current(version);
        }
    }
}
