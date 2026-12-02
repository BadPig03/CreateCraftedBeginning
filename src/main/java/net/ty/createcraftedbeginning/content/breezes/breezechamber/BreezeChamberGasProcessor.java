package net.ty.createcraftedbeginning.content.breezes.breezechamber;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.content.airtights.airtighttank.AirtightTankBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtighttank.ChamberGasTank;
import net.ty.createcraftedbeginning.content.breezes.breezechamber.BreezeChamberBlock.WindLevel;
import net.ty.createcraftedbeginning.content.breezes.breezechamber.BreezeChamberBlockEntity.ChargerType;
import net.ty.createcraftedbeginning.content.breezes.breezechamber.BreezeChamberConversionPlanner.GasConversionPlan;
import net.ty.createcraftedbeginning.content.breezes.breezechamber.BreezeChamberRecipeIndex.GasConversion;
import net.ty.createcraftedbeginning.foundation.BoundedMath;
import net.ty.createcraftedbeginning.foundation.NbtValues;
import net.ty.createcraftedbeginning.foundation.transaction.ResourceTransaction;
import net.ty.createcraftedbeginning.foundation.transaction.TransactionParticipant;
import net.ty.createcraftedbeginning.gas.behaviour.SmartGasTankBehaviour;
import net.ty.createcraftedbeginning.gas.storage.GasTank;
import net.ty.createcraftedbeginning.recipe.gas.consumption.GasConsumptionPlan;
import net.ty.createcraftedbeginning.recipe.gas.consumption.GasConsumptionPlanner;
import net.ty.createcraftedbeginning.recipe.transaction.MachineResourceSnapshots;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.lang.ref.WeakReference;
import java.util.Optional;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class BreezeChamberGasProcessor {
    private static final int GAS_PROCESSING_INTERVAL = 20;
    private static final String COMPOUND_KEY_PENDING_WORK = "PendingWork";
    private static final String COMPOUND_KEY_PENDING_TICKS = "PendingTicks";
    private static final String COMPOUND_KEY_PENDING_CHARGER_TYPE = "PendingChargerType";
    private static final String COMPOUND_KEY_PROCESSING_CREDIT = "ProcessingCredit";

    private final BreezeChamberBlockEntity chamber;
    private final BreezeChamberConversionPlanner planner;
    private @Nullable WeakReference<ChamberGasTank> source;

    private long pendingProcessingWork;
    private int pendingProcessingTicks;
    private long processingCredit;
    private ChargerType pendingChargerType = ChargerType.NONE;

    BreezeChamberGasProcessor(BreezeChamberBlockEntity chamber) {
        this.chamber = chamber;
        planner = new BreezeChamberConversionPlanner(chamber);
    }

    private static boolean isControllerActive(ChamberGasTank chamberTank) {
        return chamberTank instanceof AirtightTankBlockEntity tankController && tankController.getCore().isActive();
    }

    private static ChargerType chargerTypeFor(WindLevel windLevel) {
        return switch (windLevel) {
            case GALE -> ChargerType.NORMAL;
            case ILL -> ChargerType.BAD;
            case CALM -> ChargerType.NONE;
        };
    }

    private static TransactionParticipant<?> createInputParticipant(GasPressureCompartment sourceTank, GasConsumptionPlan inputPlan) {
        if (sourceTank instanceof GasTank tank) {
            return ResourceTransaction.participant(inputPlan::canExecute, tank::snapshot, inputPlan::execute, snapshot -> MachineResourceSnapshots.restoreGas(tank, snapshot));
        }

        return ResourceTransaction.participant(inputPlan::canExecute, () -> sourceTank.getGasStack().copy(), inputPlan::execute, snapshot -> {
            GasStack currentGas = sourceTank.getGasStack();
            if (GasStack.matches(currentGas, snapshot)) {
                return;
            }

            long snapshotAmount = snapshot.getAmount();
            long currentAmount = currentGas.getAmount();
            long missingAmount = snapshotAmount - currentAmount;
            if (missingAmount <= 0 || !currentGas.isEmpty() && !GasStack.isSameGasSameComponents(currentGas, snapshot)) {
                throw new IllegalStateException("Failed to restore breeze chamber source gas: expected " + snapshotAmount + " GU with the original components, got " + currentAmount + " GU.");
            }

            long restoredAmount = sourceTank.restoreDrainedGas(snapshot.copyWithAmount(missingAmount), GasAction.EXECUTE);
            if (restoredAmount != missingAmount || !GasStack.matches(sourceTank.getGasStack(), snapshot)) {
                throw new IllegalStateException("Failed to restore breeze chamber source gas: expected " + missingAmount + " GU, restored " + restoredAmount + " GU.");
            }
        });
    }

    enum PortState {
        UNAVAILABLE, OPEN, ACTIVE
    }

    PortState portState() {
        ChamberGasTank tank = getTank();
        if (tank == null) {
            return PortState.UNAVAILABLE;
        }

        if (isControllerActive(tank)) {
            return PortState.ACTIVE;
        }

        return PortState.OPEN;
    }

    boolean isControllerActive() {
        ChamberGasTank chamberTank = getTank();
        return chamberTank != null && isControllerActive(chamberTank);
    }

    Gas getTankGasType() {
        return getTankGasStack().getGasType();
    }

    boolean isOutputBlocked() {
        ChargerType chargerType = chargerTypeFor(chamber.getWindLevel());
        if (chargerType == ChargerType.NONE) {
            return false;
        }

        ChamberGasTank chamberTank = getTank();
        if (chamberTank == null || isControllerActive(chamberTank)) {
            return false;
        }

        GasPressureCompartment inputTank = chamberTank.getTankInventory().getPressureCompartment(0);
        if (inputTank.getStoredAmount() <= 0) {
            return false;
        }

        GasStack inputStack = inputTank.getGasStack();
        GasTank outputTank = outputTank();
        boolean hasReadyInput = false;
        for (GasConversion conversion : planner.getConversions(chargerType, inputStack)) {
            if (GasConsumptionPlanner.plan(conversion.input(), inputTank).isEmpty()) {
                continue;
            }

            hasReadyInput = true;
            if (!BreezeChamberConversionPlanner.canAcceptOutputPhysically(outputTank, conversion.output())) {
                continue;
            }

            return false;
        }

        return hasReadyInput;
    }

    boolean isInputInvalid() {
        GasStack inputStack = getTankGasStack();
        if (inputStack.isEmpty()) {
            return false;
        }

        ChargerType chargerType = chargerTypeFor(chamber.getWindLevel());
        return chargerType != ChargerType.NONE && planner.getConversions(chargerType, inputStack).isEmpty();
    }

    void tickGasProcessing(ChargerType chargerType, int windTime) {
        Level level = chamber.getLevel();
        if (level == null || level.isClientSide || chargerType == ChargerType.NONE || windTime == 0) {
            return;
        }

        ChamberGasTank chamberTank = getTank();
        if (chamberTank == null || isControllerActive(chamberTank)) {
            if (pendingProcessingTicks > 0 || processingCredit > 0) {
                discardProcessingProgress();
                level.blockEntityChanged(chamber.getBlockPos());
            }
            return;
        }

        if (pendingProcessingTicks > 0 && pendingChargerType != chargerType) {
            flushPendingProcessing();
            processingCredit = 0;
        }
        pendingChargerType = chargerType;
        pendingProcessingWork += planner.getProcessingAmount(windTime);
        pendingProcessingTicks++;
        level.blockEntityChanged(chamber.getBlockPos());
        if (pendingProcessingTicks < GAS_PROCESSING_INTERVAL) {
            return;
        }

        flushPendingProcessing();
    }

    void flushPendingProcessing() {
        Level level = chamber.getLevel();
        if (pendingProcessingTicks <= 0 || pendingChargerType == ChargerType.NONE) {
            resetPendingProcessing();
            return;
        }

        ChargerType chargerType = pendingChargerType;
        long generatedBudget = pendingProcessingWork / GAS_PROCESSING_INTERVAL;
        resetPendingProcessing();
        if (level == null || level.isClientSide) {
            return;
        }

        ChamberGasTank chamberTank = getTank();
        if (chamberTank == null || isControllerActive(chamberTank)) {
            processingCredit = 0;
            return;
        }

        if (generatedBudget <= 0 && processingCredit <= 0) {
            return;
        }

        processGas(chargerType, chamberTank, generatedBudget);
    }

    void writePendingProcessing(CompoundTag compoundTag) {
        if (processingCredit > 0) {
            compoundTag.putLong(COMPOUND_KEY_PROCESSING_CREDIT, processingCredit);
        }
        if (pendingProcessingTicks <= 0 || pendingChargerType == ChargerType.NONE) {
            return;
        }

        compoundTag.putLong(COMPOUND_KEY_PENDING_WORK, pendingProcessingWork);
        compoundTag.putInt(COMPOUND_KEY_PENDING_TICKS, pendingProcessingTicks);
        compoundTag.putString(COMPOUND_KEY_PENDING_CHARGER_TYPE, pendingChargerType.name());
    }

    void readPendingProcessing(CompoundTag compoundTag) {
        discardProcessingProgress();
        ChargerType stateChargerType = chamber.getChamberStateInternal().getChargerType();
        if (stateChargerType == ChargerType.NONE) {
            return;
        }

        processingCredit = Math.max(0, NbtValues.getLongOrDefault(compoundTag, COMPOUND_KEY_PROCESSING_CREDIT, 0));
        ChargerType chargerType = ChargerType.fromTag(compoundTag, COMPOUND_KEY_PENDING_CHARGER_TYPE);
        if (chargerType == ChargerType.NONE || chargerType != stateChargerType) {
            return;
        }

        int pendingTicks = Mth.clamp(NbtValues.getIntOrDefault(compoundTag, COMPOUND_KEY_PENDING_TICKS, 0), 0, GAS_PROCESSING_INTERVAL - 1);
        long pendingWork = NbtValues.getLongOrDefault(compoundTag, COMPOUND_KEY_PENDING_WORK, -1);
        if (pendingTicks <= 0 || pendingWork < 0) {
            return;
        }

        long maxPendingWork = (long) Math.max(1, CCBConfig.server().machines.breezeChamber.maxProcessingPerSecond.get()) * pendingTicks;
        pendingProcessingTicks = pendingTicks;
        pendingProcessingWork = Math.min(pendingWork, maxPendingWork);
        pendingChargerType = chargerType;
    }

    void discardProcessingProgress() {
        resetPendingProcessing();
        processingCredit = 0;
    }

    private void resetPendingProcessing() {
        pendingProcessingWork = 0;
        pendingProcessingTicks = 0;
        pendingChargerType = ChargerType.NONE;
    }

    private void processGas(ChargerType chargerType, ChamberGasTank chamberTank, long generatedBudget) {
        GasPressureCompartment inputTank = chamberTank.getTankInventory().getPressureCompartment(0);
        if (inputTank.getStoredAmount() <= 0) {
            processingCredit = 0;
            return;
        }

        GasStack inputStack = inputTank.getGasStack();
        GasTank outputTank = outputTank();
        Optional<GasConversion> target = planner.findProcessingTarget(chargerType, inputStack, inputTank, outputTank);
        if (target.isEmpty()) {
            processingCredit = 0;
            return;
        }

        GasConversion conversion = target.get();
        long processingBudget = BoundedMath.saturatedAdd(processingCredit, Math.max(0, generatedBudget));
        long inputAmount = conversion.input().amount();
        if (processingBudget < inputAmount) {
            processingCredit = processingBudget;
            return;
        }

        Optional<GasConversionPlan> executablePlan = planner.planConversion(conversion, inputTank, outputTank, processingBudget);
        if (executablePlan.isEmpty()) {
            processingCredit = Math.min(processingBudget, inputAmount - 1);
            return;
        }

        GasConversionPlan plan = executablePlan.get();
        GasStack outputPerBatch = plan.conversion().output();
        GasStack outputRequest = outputPerBatch.copyWithAmount(plan.batchCount() * outputPerBatch.getAmount());
        if (!executeGasConversionTransaction(inputTank, plan.inputPlan(), outputRequest)) {
            processingCredit = Math.min(processingBudget, inputAmount - 1);
            return;
        }

        long consumedBudget = plan.batchCount() * inputAmount;
        long remainingBudget = processingBudget - consumedBudget;
        processingCredit = planner.retainableProcessingCredit(chargerType, inputTank, outputTank, remainingBudget);
    }

    private boolean executeGasConversionTransaction(GasPressureCompartment sourceTank, GasConsumptionPlan inputPlan, GasStack outputRequest) {
        long[] plannedAmounts = inputPlan.tankAmounts();
        if (plannedAmounts.length != 1 || plannedAmounts[0] <= 0 || sourceTank.getGasStack().isEmpty()) {
            return false;
        }

        SmartGasTankBehaviour outputBehaviour = chamber.getTankBehaviourInternal();
        ResourceTransaction conversionTransaction = new ResourceTransaction().add(createInputParticipant(sourceTank, inputPlan)).add(ResourceTransaction.participant(() -> outputBehaviour.getInternalGasHandler().forceFill(outputRequest, GasAction.SIMULATE) == outputRequest.getAmount(), () -> MachineResourceSnapshots.snapshotGasTanks(outputBehaviour), () -> outputBehaviour.getInternalGasHandler().forceFill(outputRequest, GasAction.EXECUTE) == outputRequest.getAmount(), outputSnapshot -> MachineResourceSnapshots.restoreGasTanks(outputSnapshot, outputBehaviour)));
        return conversionTransaction.commit();
    }

    private GasTank outputTank() {
        return chamber.getTankBehaviourInternal().getPrimaryHandler();
    }

    private GasStack getTankGasStack() {
        ChamberGasTank chamberTank = getTank();
        if (chamberTank == null) {
            return GasStack.EMPTY;
        }

        GasPressureCompartment inputTank = chamberTank.getTankInventory().getPressureCompartment(0);
        if (inputTank.getStoredAmount() <= 0) {
            return GasStack.EMPTY;
        }

        return inputTank.getGasStack();
    }

    private @Nullable ChamberGasTank getTank() {
        Level level = chamber.getLevel();
        if (level == null) {
            return null;
        }

        ChamberGasTank chamberTank = source == null ? null : source.get();
        if (chamberTank != null && !chamberTank.isRemoved()) {
            return chamberTank.getControllerBE();
        }

        if (!(level.getBlockEntity(chamber.getBlockPos().below()) instanceof ChamberGasTank tankBelow)) {
            source = null;
            return null;
        }

        source = new WeakReference<>(tankBelow);
        return tankBelow.getControllerBE();
    }
}
