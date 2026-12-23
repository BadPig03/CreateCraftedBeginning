package net.ty.createcraftedbeginning.gas.transfer;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.util.Mth;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.handler.GasTransferSnapshot;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment.PressureModel;
import net.ty.createcraftedbeginning.foundation.BoundedMath;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.LongConsumer;
import java.util.function.ObjLongConsumer;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasPressureTransferService {
    private static final long NO_DRIVE_PRESSURE = -1;

    private GasPressureTransferService() {
    }

    public static GasPressureTransferResult transferPassive(GasPressureTransferEndpoint source, GasPressureTransferEndpoint target, long maxAmount, GasAction action) {
        return transferPassive(source, target, maxAmount, EquilibriumPolicy.STRICT, action);
    }

    public static GasPressureTransferResult transferPassive(GasPressureTransferEndpoint source, GasPressureTransferEndpoint target, long maxAmount, EquilibriumPolicy policy, GasAction action) {
        long requestedAmount = Math.max(0, maxAmount);
        PassiveGasTransferPlan plan = PassiveGasTransferPlan.simulate(source, target, requestedAmount, policy, false);
        long transferableAmount = plan.transferableAmount();
        if (transferableAmount <= 0 || !action.execute()) {
            return new GasPressureTransferResult(requestedAmount, transferableAmount, 0, 0, 0, GasStack.EMPTY, false);
        }

        return executePassive(source, target, requestedAmount, plan);
    }

    public static long transferPassiveAtomically(GasPressureTransferEndpoint source, GasPressureTransferEndpoint target, long maxAmount, BooleanSupplier connected, Consumer<TransferCustody> retain) {
        return transferAtomically(source, target, maxAmount, connected, null, retain, null);
    }

    public static long transferFilteredAtomically(GasPressureTransferEndpoint source, GasPressureTransferEndpoint target, long limit, BooleanSupplier connected, Predicate<GasStack> accepted, Consumer<TransferCustody> retain) {
        return transferAtomically(source, target, limit, connected, accepted, retain, null);
    }

    @Internal
    public static long transferAtomically(GasPressureTransferEndpoint source, GasPressureTransferEndpoint target, long limit, BooleanSupplier connected, @Nullable Predicate<GasStack> accepted, Consumer<TransferCustody> retain, @Nullable ObjLongConsumer<GasStack> confirmDelivery) {
        return transferAtomically(source, target, limit, connected, accepted, retain, confirmDelivery, null);
    }

    @Internal
    public static long transferAtomically(GasPressureTransferEndpoint source, GasPressureTransferEndpoint target, long limit, BooleanSupplier connected, @Nullable Predicate<GasStack> accepted, Consumer<TransferCustody> retain, @Nullable ObjLongConsumer<GasStack> confirmDelivery, @Nullable PassiveAdmission admission) {
        if (!connected.getAsBoolean()) {
            return 0;
        }

        PassiveGasTransferPlan plan = PassiveGasTransferPlan.simulate(source, target, limit, EquilibriumPolicy.STRICT, true);
        GasStack gas = plan.gas();
        if (admission != null) {
            if (accepted != null && !gas.isEmpty() && (!accepted.test(gas) || !connected.getAsBoolean())) {
                admission.reject();
                return 0;
            }

            long amount = Math.min(plan.transferableAmount(), admission.allow(plan.transferableAmount(), plan.receiverLimited()));
            if (amount <= 0) {
                return 0;
            }

            if (amount < plan.transferableAmount()) {
                plan = new PassiveGasTransferPlan(gas, amount, plan.sourcePressurePa(), plan.targetPressureCeilingPa(), plan.receiverLimited(), plan.collision());
            }
        }

        if (accepted == null && admission == null && plan.transferableAmount() > 0 && !plan.collision()
            && connected instanceof PassiveConnection connection && connection.canReuseAfterRead(gas)) {
            return commit(source, target, plan, NO_DRIVE_PRESSURE, connected, connection, retain, confirmDelivery);
        }

        BooleanSupplier canCommit = accepted == null ? connected : () -> connected.getAsBoolean() && accepted.test(gas);
        return commit(source, target, plan, NO_DRIVE_PRESSURE, canCommit, retain, confirmDelivery);
    }

    @Internal
    public static long transferDrivenWithLimitsAtomically(GasPressureTransferEndpoint source, GasPressureTransferEndpoint target, long passiveLimitGu, long assistedLimitGu, long boost, long ceiling, boolean allowPassive, BooleanSupplier connected, Predicate<GasStack> accepted, Consumer<TransferCustody> retain, @Nullable ObjLongConsumer<GasStack> confirmDelivery) {
        if (!connected.getAsBoolean()) {
            return 0;
        }

        PassiveGasTransferPlan natural = allowPassive ? PassiveGasTransferPlan.simulate(source, target, passiveLimitGu, EquilibriumPolicy.STRICT, true) : PassiveGasTransferPlan.EMPTY;
        long naturalAmount = natural.transferableAmount();
        if (boost > 0 && naturalAmount < assistedLimitGu) {
            PassiveGasTransferPlan assisted = PassiveGasTransferPlan.simulateAssisted(source, target, assistedLimitGu, boost, ceiling, false);
            if (assisted.transferableAmount() > naturalAmount) {
                return commit(source, target, assisted, boost, () -> connected.getAsBoolean() && accepted.test(assisted.gas()), retain, confirmDelivery);
            }
        }

        return commit(source, target, natural, NO_DRIVE_PRESSURE, () -> connected.getAsBoolean() && accepted.test(natural.gas()), retain, confirmDelivery);
    }

    @Internal
    public static void resolveRegulatedCollision(GasPressureTransferEndpoint source, GasPressureTransferEndpoint target, long limitGu, long pressureRisePa, long outletCeilingPa, BooleanSupplier connected) {
        PassiveGasTransferPlan plan = PassiveGasTransferPlan.simulateAssisted(source, target, limitGu, pressureRisePa, outletCeilingPa, true);
        if (!plan.collision() || plan.transferableAmount() <= 0 || !connected.getAsBoolean()) {
            return;
        }

        target.resolveCollision(plan.gas(), plan.transferableAmount());
    }

    @Internal
    public static long transferRegulatedAtomically(GasPressureTransferEndpoint source, GasPressureTransferEndpoint target, long limitGu, long pressureRisePa, long outletCeilingPa, BooleanSupplier connected, Predicate<GasStack> accepted, Consumer<TransferCustody> retain, ObjLongConsumer<GasStack> confirmDelivery) {
        if (!connected.getAsBoolean()) {
            return 0;
        }

        PassiveGasTransferPlan plan = PassiveGasTransferPlan.simulateAssisted(source, target, limitGu, pressureRisePa, outletCeilingPa, true);
        return commit(source, target, plan, pressureRisePa, () -> connected.getAsBoolean() && accepted.test(plan.gas()), retain, confirmDelivery);
    }

    @Internal
    public static long transferPathAtomically(GasPressureTransferEndpoint source, GasPressureTransferEndpoint target, GasStack gas, long amount, long pressurePa, @Nullable GasPressureTransferEndpoint reserve, long reservePressurePa, PathValidity current, Consumer<TransferCustody> retain, ObjLongConsumer<GasStack> receipt) {
        if (amount <= 0 || source.identifiesSameCompartment(target) || source.lacksExactDrainRecovery() || !current.test(0, false)) {
            return 0;
        }

        long debit = amount;
        GasTransferSnapshot snapshot = null;
        if (reserve != null) {
            if (amount != 1 || reserve.findPipeTank() == null || reserve.identifiesSameCompartment(source) || reserve.identifiesSameCompartment(target) || reserve.simulateFillAmount(gas, 1, reservePressurePa) != 1) {
                return 0;
            }

            snapshot = reserve.captureTransferSnapshot();
            if (snapshot == null) {
                return 0;
            }

            debit++;
        }

        if (source.simulateDrainAmount(gas, debit) != debit || target.simulateFillAmount(gas, amount, pressurePa) != amount) {
            return 0;
        }

        PathPayment payment = new PathPayment(current, reserve, snapshot, reservePressurePa);
        PassiveGasTransferPlan plan = new PassiveGasTransferPlan(gas, debit, pressurePa, pressurePa);
        return commit(source, target, plan, NO_DRIVE_PRESSURE, () -> current.test(0, false), null, retain, receipt, payment);
    }

    @Internal
    public static void settleConfirmedDelivery(long amount, LongConsumer recordDrive, LongConsumer recordBoundary) {
        if (amount <= 0) {
            return;
        }

        try {
            recordDrive.accept(amount);
        }
        catch (RuntimeException | Error failure) {
            try {
                recordBoundary.accept(amount);
            }
            catch (RuntimeException | Error boundaryFailure) {
                if (boundaryFailure != failure) {
                    failure.addSuppressed(boundaryFailure);
                }
            }

            throw failure;
        }

        recordBoundary.accept(amount);
    }

    private static boolean isConnectedAfterRead(BooleanSupplier connected, @Nullable PassiveConnection pipe) {
        if (pipe != null) {
            return pipe.isCurrent();
        }

        return connected.getAsBoolean();
    }

    private static long commit(GasPressureTransferEndpoint source, GasPressureTransferEndpoint target, PassiveGasTransferPlan plan, long boost, BooleanSupplier connected, Consumer<TransferCustody> retain, @Nullable ObjLongConsumer<GasStack> confirmDelivery) {
        return commit(source, target, plan, boost, connected, null, retain, confirmDelivery);
    }

    private static long commit(GasPressureTransferEndpoint source, GasPressureTransferEndpoint target, PassiveGasTransferPlan plan, long boost, BooleanSupplier connected, @Nullable PassiveConnection pipe, Consumer<TransferCustody> retain, @Nullable ObjLongConsumer<GasStack> confirmDelivery) {
        return commit(source, target, plan, boost, connected, pipe, retain, confirmDelivery, null);
    }

    private static long commit(GasPressureTransferEndpoint source, GasPressureTransferEndpoint target, PassiveGasTransferPlan plan, long boost, BooleanSupplier connected, @Nullable PassiveConnection pipe, Consumer<TransferCustody> retain, @Nullable ObjLongConsumer<GasStack> confirmDelivery, @Nullable PathPayment payment) {
        long transferableAmount = plan.transferableAmount();
        if (transferableAmount <= 0 || !isConnectedAfterRead(connected, pipe)) {
            return 0;
        }

        if (plan.collision()) {
            target.resolveCollision(plan.gas(), transferableAmount);
            return 0;
        }

        GasTransferSnapshot sourceSnapshot = source.captureTransferSnapshot();
        if (sourceSnapshot == null || !isConnectedAfterRead(connected, pipe)) {
            return 0;
        }

        GasTransferSnapshot targetSnapshot = target.captureTransferSnapshot();
        if (targetSnapshot == null || !isConnectedAfterRead(connected, pipe)) {
            return 0;
        }

        GasStack gas = plan.gas();
        long drained;
        try {
            drained = source.executeAtomicDrain(gas, transferableAmount);
        }
        catch (RuntimeException | Error failure) {
            if (!GasTransferRollback.restore(sourceSnapshot, failure)) {
                retainCustody(retain, failure, new TransferCustody(TransferStage.DRAIN, gas, 0, 0, transferableAmount, 0));
            }

            throw failure;
        }

        if (drained == 0) {
            return 0;
        }

        long offered = 0;
        long filled;
        try {
            long fillLimit = 0;
            if (payment != null) {
                fillLimit = payment.prepare(target, plan, drained);
            }
            else if (connected.getAsBoolean()) {
                double ceiling = plan.targetPressureCeilingPa();
                if (boost != NO_DRIVE_PRESSURE) {
                    double available = source.getPressureModel() == PressureModel.VARIABLE
                        ? GasPressureTransferMath.pressureWithOffset(source.getStoredAmount(), source.getVolume(), boost)
                        : source.getDrainPressurePa(gas) + boost;
                    ceiling = Math.min(ceiling, available);
                }

                if (boost == NO_DRIVE_PRESSURE || target.getPressureModel() != PressureModel.FIXED || ceiling >= target.getFillPressurePa(gas)) {
                    fillLimit = plan.maxFillAmountAfterDrain(target, drained, ceiling);
                }
            }

            if (fillLimit > 0 && (payment != null ? payment.current.test(drained, payment.staged) : isConnectedAfterRead(connected, pipe))) {
                offered = fillLimit;
                filled = target.executeAtomicFill(gas, offered, plan.sourcePressurePa());
            }
            else {
                filled = 0;
            }
        }
        catch (RuntimeException | Error failure) {
            if (payment != null) {
                payment.cancel();
            }

            if (offered > 0 && !GasTransferRollback.restore(targetSnapshot, failure)) {
                retainCustody(retain, failure, new TransferCustody(TransferStage.FILL, gas, drained, 0, offered, drained - offered));
            }
            else if (!GasTransferRollback.restore(sourceSnapshot, failure)) {
                retainCustody(retain, failure, new TransferCustody(TransferStage.RESTORE_SOURCE, gas, drained, 0, drained, 0));
            }

            throw failure;
        }

        long remainder = drained - filled;
        if (payment != null && payment.reserve != null) {
            if (filled == 0) {
                payment.cancel();
            }
            else {
                remainder--;
            }
        }

        if (remainder > 0) {
            restoreAtomicRemainder(source, gas, remainder, drained, filled, sourceSnapshot, retain);
        }

        if (filled > 0 && confirmDelivery != null) {
            confirmDelivery.accept(gas, filled);
        }

        return filled;
    }

    private static void restoreAtomicRemainder(GasPressureTransferEndpoint source, GasStack gas, long remainder, long drained, long filled, GasTransferSnapshot beforeDrain, Consumer<TransferCustody> retain) {
        GasTransferSnapshot afterDrain = null;
        boolean attempted = false;
        try {
            if (filled > 0) {
                afterDrain = source.captureTransferSnapshot();
                if (afterDrain == null) {
                    throw new IllegalStateException("The gas source no longer provides a checkpoint for restoring " + remainder + " GU.");
                }
            }

            attempted = true;
            long restored = source.restoreDrainedGas(gas.copyWithAmount(remainder));
            if (restored != remainder) {
                throw new IllegalStateException("Failed to restore " + remainder + " GU to the gas source. Restored " + restored + " GU.");
            }
        }
        catch (RuntimeException | Error failure) {
            if (filled == 0 && GasTransferRollback.restore(beforeDrain, failure)) {
                throw failure;
            }

            boolean confirmedHeld = !attempted || filled > 0 && GasTransferRollback.restore(afterDrain, failure);
            long unknown = confirmedHeld ? 0 : remainder;
            long held = confirmedHeld ? remainder : 0;
            retainCustody(retain, failure, new TransferCustody(TransferStage.RESTORE_SOURCE, gas, drained, filled, unknown, held));
            throw failure;
        }
    }

    private static void retainCustody(Consumer<TransferCustody> retain, Throwable failure, TransferCustody custody) {
        failure.addSuppressed(new IllegalStateException("Gas transfer " + custody.stage + " left " + custody.held + " GU held and up to " + custody.unconfirmed + " GU unconfirmed. Confirmed delivery was " + custody.filled + " GU."));
        try {
            retain.accept(custody);
        }
        catch (RuntimeException | Error custodyFailure) {
            if (custodyFailure == failure) {
                return;
            }

            failure.addSuppressed(custodyFailure);
        }
    }

    private static GasPressureTransferResult executePassive(GasPressureTransferEndpoint source, GasPressureTransferEndpoint target, long requestedAmount, PassiveGasTransferPlan plan) {
        GasStack gas = plan.gas();
        long transferableAmount = plan.transferableAmount();
        GasStack drainedGas = source.executeDrain(gas, transferableAmount);
        if (drainedGas.isEmpty() || !GasStack.isSameGasSameComponents(drainedGas, gas)) {
            return new GasPressureTransferResult(requestedAmount, transferableAmount, 0, 0, 0, GasStack.EMPTY, true);
        }

        long drainedAmount = Mth.clamp(drainedGas.getAmount(), 0, transferableAmount);
        if (drainedAmount <= 0) {
            return new GasPressureTransferResult(requestedAmount, transferableAmount, 0, 0, 0, GasStack.EMPTY, true);
        }

        long fillLimit = Math.min(drainedAmount, plan.maxFillAmountAfterDrain(target, drainedAmount));
        long filledAmount = target.executeFill(gas, fillLimit, plan.sourcePressurePa());
        filledAmount = Mth.clamp(filledAmount, 0, fillLimit);

        long remainderAmount = BoundedMath.saturatedSubtract(drainedAmount, filledAmount);
        long restoredAmount = 0;
        if (remainderAmount > 0) {
            GasStack remainder = gas.copyWithAmount(remainderAmount);
            restoredAmount = source.restoreDrainedGas(remainder);
            if (restoredAmount != remainderAmount) {
                throw new IllegalStateException("Failed to restore passive gas transfer source after draining: expected " + remainderAmount + " GU, restored " + restoredAmount + " GU.");
            }
        }

        return new GasPressureTransferResult(requestedAmount, transferableAmount, drainedAmount, filledAmount, restoredAmount, GasStack.EMPTY, true);
    }

    @Internal
    public interface PassiveConnection extends BooleanSupplier {
        boolean canReuseAfterRead(GasStack gas);

        boolean isCurrent();
    }

    @Internal
    @FunctionalInterface
    public interface PassiveAdmission {
        long allow(long possible, boolean receiverLimited);

        default void reject() {
        }
    }

    @Internal
    @FunctionalInterface
    public interface PathValidity {
        boolean test(long drained, boolean staged);
    }

    private static final class PathPayment {
        private final PathValidity current;
        private final @Nullable GasPressureTransferEndpoint reserve;
        private final @Nullable GasTransferSnapshot snapshot;
        private final long pressurePa;
        private boolean staged;

        private PathPayment(PathValidity current, @Nullable GasPressureTransferEndpoint reserve, @Nullable GasTransferSnapshot snapshot, long pressurePa) {
            this.current = current;
            this.reserve = reserve;
            this.snapshot = snapshot;
            this.pressurePa = pressurePa;
        }

        private long prepare(GasPressureTransferEndpoint target, PassiveGasTransferPlan plan, long drained) {
            if (!current.test(drained, false) || reserve != null && drained != 2) {
                return 0;
            }

            long requested = reserve == null ? drained : 1;
            long accepted = target.simulateFillAmount(plan.gas(), requested, plan.sourcePressurePa());
            if (reserve == null || accepted == 0) {
                return accepted;
            }

            if (!current.test(drained, false)) {
                return 0;
            }

            staged = true;
            return reserve.executeAtomicFill(plan.gas(), 1, pressurePa);
        }

        private void cancel() {
            if (!staged || snapshot == null) {
                return;
            }

            snapshot.restore();
        }
    }

    public enum TransferStage {
        DRAIN,
        FILL,
        RESTORE_SOURCE
    }

    public record TransferCustody(TransferStage stage, GasStack gas, long drained, long filled, long unconfirmed, long held) {
        public void settleAndRetain(LongConsumer settleConfirmed, Consumer<TransferCustody> retain) {
            Throwable primaryFailure = null;
            try {
                if (filled > 0) {
                    settleConfirmed.accept(filled);
                }
            }
            catch (RuntimeException | Error failure) {
                primaryFailure = failure;
                throw failure;
            }
            finally {
                try {
                    retain.accept(this);
                }
                catch (RuntimeException | Error failure) {
                    if (primaryFailure == null) {
                        throw failure;
                    }

                    if (primaryFailure != failure) {
                        primaryFailure.addSuppressed(failure);
                    }
                }
            }
        }
    }

    public enum EquilibriumPolicy {
        STRICT,
        BOUNDED_FINAL_UNIT
    }
}
