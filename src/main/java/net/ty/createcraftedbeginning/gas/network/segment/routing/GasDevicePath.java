package net.ty.createcraftedbeginning.gas.network.segment.routing;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.ty.createcraftedbeginning.api.atmosphere.AtmosphereState;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment.PressureModel;
import net.ty.createcraftedbeginning.content.airtights.airtightpump.AirtightPumpBlockEntity;
import net.ty.createcraftedbeginning.gas.network.segment.atmosphere.AtmosphericSource;
import net.ty.createcraftedbeginning.gas.network.segment.routing.PumpDriveQuote.BudgetRecheck;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferEndpoint;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferMath;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService.TransferCustody;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.LongConsumer;
import java.util.function.ObjLongConsumer;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public final class GasDevicePath {
    private final ServerLevel level;
    private final List<GasRouteDevice> devices;
    private final List<GasRouteDevice> stages = new ArrayList<>();
    private final @Nullable Direction driveOutput;
    private final boolean compatibleDriveDirections;
    private final boolean regulated;
    private final BudgetRecheck budgetRecheck;
    private final boolean availableAtBind;

    public GasDevicePath(ServerLevel level, List<GasRouteDevice> devices) {
        this.level = level;
        this.devices = List.copyOf(devices);
        Direction direction = null;
        boolean compatible = true;
        boolean allMechanical = true;
        for (GasRouteDevice device : this.devices) {
            Direction output = device.pressureStageOutput();
            if (output == null) {
                continue;
            }

            stages.add(device);
            allMechanical &= device.entity() instanceof AirtightPumpBlockEntity;
            compatible &= direction == null || direction == output;
            direction = output;
        }

        driveOutput = direction;
        compatibleDriveDirections = compatible;
        regulated = !allMechanical;
        budgetRecheck = stages.size() == 1 && !regulated ? BudgetRecheck.RAW_DELIVERY : BudgetRecheck.REMAINING_DRIVE;
        availableAtBind = areContactsAvailable(this.devices);
    }

    private static double refillCeiling(GasPressureTransferEndpoint source, long rise, long ceiling) {
        double boosted = source.getPressureModel() == PressureModel.FIXED
            ? source.getDrainPressurePa(source.getGasStack()) + rise
            : GasPressureTransferMath.pressureWithOffset(source.getStoredAmount() - 1, source.getVolume(), rise);
        return Math.min(ceiling, GasPressureLimits.clampToHardLimit(boosted));
    }

    private static <T> void settleInOrder(List<T> stages, Consumer<T> settle) {
        Throwable primary = null;
        for (T stage : stages) {
            try {
                settle.accept(stage);
            }
            catch (RuntimeException | Error failure) {
                if (primary == null) {
                    primary = failure;
                    continue;
                }

                if (primary == failure) {
                    continue;
                }

                primary.addSuppressed(failure);
            }
        }

        if (primary instanceof RuntimeException exception) {
            throw exception;
        }

        if (primary instanceof Error error) {
            throw error;
        }
    }

    private static boolean matchesQuotes(List<PressureStageQuote> quotes, long now, Direction flow) {
        for (PressureStageQuote quote : quotes) {
            if (quote.isStale(now, flow)) {
                return false;
            }
        }

        return true;
    }

    public List<GasRouteDevice> devices() {
        return devices;
    }

    public @Nullable Direction driveOutput() {
        return driveOutput;
    }

    public boolean hasCompatibleDriveDirections() {
        return compatibleDriveDirections;
    }

    public boolean canLinkInventories(Direction axis) {
        if (!availableAtBind || !compatibleDriveDirections) {
            return false;
        }

        Direction drive = driveOutput;
        if (drive != null) {
            return allowsCheckDirection(drive);
        }

        Direction reverse = axis.getOpposite();
        return allowsCheckDirection(axis) || allowsCheckDirection(reverse);
    }

    public boolean wasAvailableAtBind() {
        return availableAtBind;
    }

    public boolean areContactsAvailable(List<GasRouteDevice> contacts) {
        for (GasRouteDevice device : contacts) {
            if (device.isContactUnavailable(level)) {
                return false;
            }
        }

        return true;
    }

    public boolean accepts(List<GasRouteDevice> contacts, Direction flow, GasStack gas) {
        for (GasRouteDevice device : contacts) {
            if (!device.allowsFlow(flow, gas)) {
                return false;
            }
        }

        return true;
    }

    public void recordConfirmedFlow(List<GasRouteDevice> contacts, long now, GasStack gas, long confirmedGu) {
        settleInOrder(contacts, device -> device.recordConfirmedFlow(now, gas, confirmedGu));
    }

    public boolean hasSingleDrive(GasRouteDevice terminal) {
        return stages.size() == 1 && stages.getFirst() == terminal;
    }

    public double refillPressure(long now, Direction flow, GasPressureTransferEndpoint source, @Nullable GasStack requested) {
        GasStack gas = source.getGasStack();
        if (gas.isEmpty() || requested != null && !GasStack.isSameGasSameComponents(requested, gas) || driveOutput != flow) {
            return -1;
        }

        TailDrive drive = tailDrive(now, gas);
        if (drive == null || source.simulateDrainAmount(gas, 1) != 1) {
            return -1;
        }

        return refillCeiling(source, drive.rise, drive.ceiling);
    }

    public double drainPressure(long now, GasPressureTransferEndpoint receiver, @Nullable GasStack gas) {
        if (regulated) {
            return -1;
        }

        long stored = receiver.getStoredAmount();
        if (stored >= receiver.getMaxAmount()) {
            return -1;
        }

        TailDrive drive = tailDrive(now, gas);
        if (drive == null || drive.rise <= 0) {
            return -1;
        }

        long volume = receiver.getVolume();
        double outletAfter = GasPressure.pressureExact(stored + 1, volume);
        if (outletAfter > drive.ceiling || gas != null && receiver.simulateFillAmount(gas, 1, GasPressure.floor(outletAfter)) != 1) {
            return -1;
        }

        return GasPressureTransferMath.pressureWithOffset(stored + 1, volume, -drive.rise);
    }

    public @Nullable TailDrive tailDrive(long now, @Nullable GasStack gas) {
        Direction flow = driveOutput;
        if (flow == null || !compatibleDriveDirections || !areContactsAvailable(devices) || gas != null && !accepts(devices, flow, gas)) {
            return null;
        }

        List<PressureStageQuote> quotes = new ArrayList<>(stages.size());
        long rise = 0;
        long ceiling = GasPressureLimits.HARD_PRESSURE_PA;
        for (GasRouteDevice device : flow == devices.getFirst().positiveFace() ? stages : stages.reversed()) {
            PressureStageQuote quote = PressureStageQuote.capture(device, now, budgetRecheck);
            if (quote == null || quote.isStationaryPump() || device.pressureStageOutput() != flow || quote.remainingDriveGu() <= 0) {
                return null;
            }

            quotes.add(quote);
            long stageRisePa = quote.pressureRisePa();
            rise = GasPressureLimits.clampToHardLimit(rise + stageRisePa);
            ceiling = Math.min(quote.outletCeilingPa(), GasPressureLimits.clampToHardLimit(ceiling + stageRisePa));
        }

        return new TailDrive(quotes, flow, rise, ceiling, regulated);
    }

    public boolean drawsAtmosphere(long now, Direction flow, AtmosphereState atmosphere, GasStack gas, GasPressureTransferEndpoint receiver) {
        long offeredPressurePa = atmosphericDeliveryPressure(now, flow, gas, atmosphere.pressurePa());
        if (offeredPressurePa < 0) {
            return false;
        }

        GasPressureTransferEndpoint source = AtmosphericSource.at(atmosphere, offeredPressurePa);
        return GasPressureTransferService.transferPassive(source, receiver, 1, GasAction.SIMULATE).transferableAmount() == 1;
    }

    public boolean canExhaustAtHardLimit(long now, Direction flow, AtmosphereState atmosphere, GasStack gas, GasPressureCompartment inlet) {
        if (regulated || inlet.getPressureModel() != PressureModel.VARIABLE) {
            return false;
        }

        long volume = inlet.getVolume();
        long supply = GasPressure.amount(volume, Math.min(atmosphere.pressurePa(), inlet.getMaxPressurePa()));
        if (supply == 0) {
            return false;
        }

        long inletAfterPa = GasPressure.pressure(supply - 1, volume);
        return atmosphericDeliveryPressure(now, flow, gas, inletAfterPa) == GasPressureLimits.HARD_PRESSURE_PA;
    }

    public long transfer(long now, GasPressureTransferEndpoint source, GasPressureTransferEndpoint target, long limit, Direction flow, BooleanSupplier connected, Consumer<TransferCustody> retain, @Nullable ObjLongConsumer<GasStack> confirmDelivery) {
        return transfer(now, source, target, limit, flow, connected, retain, confirmDelivery, null);
    }

    public long transfer(long now, GasPressureTransferEndpoint source, GasPressureTransferEndpoint target, long limit, Direction flow, BooleanSupplier connected, Consumer<TransferCustody> retain, @Nullable ObjLongConsumer<GasStack> confirmDelivery, @Nullable DoubleConsumer offerPressure) {
        return transfer(now, source, target, limit, flow, connected, retain, confirmDelivery, null, null, null, offerPressure);
    }

    public void transferToInventory(long now, GasPressureTransferEndpoint source, GasPressureTransferEndpoint target, long limit, Direction flow, InventoryConnection connection, Consumer<TransferCustody> retain, ObjLongConsumer<GasStack> confirmDelivery) {
        transfer(now, source, target, limit, flow, connection, retain, confirmDelivery, null, null, connection, connection::offerDrivePressure);
    }

    public void transferToSink(long now, GasPressureTransferEndpoint source, GasPressureTransferEndpoint target, long limitGu, Direction flow, BooleanSupplier connected, Consumer<TransferCustody> retain, LongConsumer receipt, SinkQuote sinkQuote, Runnable retryNextTick) {
        transfer(now, source, target, limitGu, flow, connected, retain, (gas, amount) -> receipt.accept(amount), sinkQuote, retryNextTick, null, null);
    }

    private long atmosphericDeliveryPressure(long now, Direction flow, GasStack gas, long inletPa) {
        if (!compatibleDriveDirections || driveOutput != flow || !areContactsAvailable(devices) || !accepts(devices, flow, gas)) {
            return -1;
        }

        List<GasRouteDevice> ordered = flow == devices.getFirst().positiveFace() ? stages : stages.reversed();
        long pressurePa = inletPa;
        long outletCeilingPa = GasPressureLimits.HARD_PRESSURE_PA;
        for (GasRouteDevice device : ordered) {
            PressureStageQuote quote = PressureStageQuote.capture(device, now, budgetRecheck);
            if (quote == null || device.pressureStageOutput() != flow) {
                return -1;
            }

            long risePa = quote.pressureRisePa();
            pressurePa = GasPressureLimits.clampToHardLimit(pressurePa + risePa);
            outletCeilingPa = Math.min(quote.outletCeilingPa(), GasPressureLimits.clampToHardLimit(outletCeilingPa + risePa));
        }

        long offeredPressurePa = Math.min(pressurePa, outletCeilingPa);
        if (!regulated) {
            offeredPressurePa = Math.max(offeredPressurePa, inletPa);
        }

        return offeredPressurePa;
    }

    private boolean allowsCheckDirection(Direction direction) {
        for (GasRouteDevice device : devices) {
            if (device.isFlowBlockedByCheckValve(direction)) {
                return false;
            }
        }

        return true;
    }

    private long transfer(long now, GasPressureTransferEndpoint source, GasPressureTransferEndpoint target, long limitGu, Direction flow, BooleanSupplier connected, Consumer<TransferCustody> retain, @Nullable ObjLongConsumer<GasStack> confirmDelivery, @Nullable SinkQuote sinkQuote, @Nullable Runnable retryNextTick, @Nullable InventoryConnection inventoryConnection, @Nullable DoubleConsumer offerPressure) {
        long passiveLimitGu = sinkQuote == null ? limitGu : sinkQuote.passiveLimit(limitGu);
        Predicate<GasStack> accepted = gas -> (sinkQuote == null || sinkQuote.matchesSink(gas)) && accepts(devices, flow, gas) && (inventoryConnection == null || inventoryConnection.isCurrent());
        if (driveOutput == null) {
            Predicate<GasStack> canCommit = sinkQuote == null ? accepted : gas -> accepted.test(gas) && connected.getAsBoolean();
            return GasPressureTransferService.transferAtomically(source, target, passiveLimitGu, connected, canCommit, retain, confirmDelivery);
        }

        if (!compatibleDriveDirections || driveOutput != flow) {
            return 0;
        }

        List<PressureStageQuote> quotes = new ArrayList<>(stages.size());
        List<GasRouteDevice> ordered = flow == devices.getFirst().positiveFace() ? stages : stages.reversed();
        long assistLimitGu = limitGu;
        long pressureRisePa = 0;
        long outletCeilingPa = GasPressureLimits.HARD_PRESSURE_PA;
        for (GasRouteDevice device : ordered) {
            PressureStageQuote quote = PressureStageQuote.capture(device, now, budgetRecheck);
            if (quote == null) {
                return 0;
            }

            quotes.add(quote);
            long stageRisePa = quote.pressureRisePa();
            assistLimitGu = Math.min(assistLimitGu, quote.remainingDriveGu());
            pressureRisePa = GasPressureLimits.clampToHardLimit(pressureRisePa + stageRisePa);
            outletCeilingPa = Math.min(quote.outletCeilingPa(), GasPressureLimits.clampToHardLimit(outletCeilingPa + stageRisePa));
        }

        if (offerPressure != null && assistLimitGu > 0) {
            offerPressure.accept(refillCeiling(source, pressureRisePa, outletCeilingPa));
        }

        boolean spentDriveBudget = false;
        if (sinkQuote != null) {
            long sinkLimitGu = sinkQuote.assistedLimit(pressureRisePa, outletCeilingPa, limitGu);
            spentDriveBudget = assistLimitGu == 0 && (regulated || pressureRisePa > 0) && sinkLimitGu > 0;
            assistLimitGu = Math.min(assistLimitGu, sinkLimitGu);
        }

        BooleanSupplier routeConnected = sinkQuote == null ? () -> connected.getAsBoolean() && matchesQuotes(quotes, now, flow) : connected;
        Predicate<GasStack> canCommit = sinkQuote == null ? accepted : gas -> accepted.test(gas) && matchesQuotes(quotes, now, flow) && connected.getAsBoolean();
        LongConsumer recordDrive = amount -> {
            if (amount <= 0) {
                return;
            }

            settleInOrder(quotes, quote -> quote.recordDelivery(now, amount));
        };
        ObjLongConsumer<GasStack> settle = (gas, amount) -> {
            if (confirmDelivery == null) {
                recordDrive.accept(amount);
                return;
            }

            GasPressureTransferService.settleConfirmedDelivery(amount, recordDrive, filled -> confirmDelivery.accept(gas, filled));
        };
        Consumer<TransferCustody> retainDrive = custody -> custody.settleAndRetain(recordDrive, retain);
        long filled = regulated
            ? GasPressureTransferService.transferRegulatedAtomically(source, target, assistLimitGu, pressureRisePa, outletCeilingPa, routeConnected, canCommit, retainDrive, settle)
            : GasPressureTransferService.transferDrivenWithLimitsAtomically(source, target, passiveLimitGu, assistLimitGu, pressureRisePa, outletCeilingPa, true, routeConnected, canCommit, retainDrive, settle);
        if (filled <= 0 && spentDriveBudget && retryNextTick != null && accepted.test(sinkQuote.gas()) && connected.getAsBoolean()) {
            retryNextTick.run();
        }

        return filled;
    }

    public static final class TailDrive {
        private final List<PressureStageQuote> quotes;
        private final Direction flow;
        private final long rise;
        private final long ceiling;
        private final boolean regulated;

        private TailDrive(List<PressureStageQuote> quotes, Direction flow, long rise, long ceiling, boolean regulated) {
            this.quotes = quotes;
            this.flow = flow;
            this.rise = rise;
            this.ceiling = ceiling;
            this.regulated = regulated;
        }

        public double supplyPressure(double inletPa) {
            return Math.min(ceiling, inletPa + rise);
        }

        public long pressureRisePa() {
            return rise;
        }

        public double fixedOutletDrainFloor(long outletPa) {
            if (regulated && outletPa == ceiling) {
                return -1;
            }

            return drainFloor(outletPa);
        }

        public double drainFloor(double outletPa) {
            if (outletPa > ceiling) {
                return -1;
            }

            return Math.max(GasPressure.VACUUM_PA, outletPa - rise);
        }

        public boolean allowsDelivery(long amount, long volume) {
            return GasPressure.pressureExact(amount, volume) <= ceiling;
        }

        public boolean current(long now) {
            return matchesQuotes(quotes, now, flow);
        }

        public void recordDelivery(long now, long amount) {
            settleInOrder(quotes, quote -> quote.recordDelivery(now, amount));
        }
    }

    public interface InventoryConnection extends BooleanSupplier {
        default void offerDrivePressure(double pressurePa) {
        }

        boolean isCurrent();
    }

    public interface SinkQuote {
        GasStack gas();

        boolean matchesSink(GasStack candidate);

        long passiveLimit(long availableGu);

        long assistedLimit(long pressureRisePa, long outletCeilingPa, long availableGu);
    }
}
