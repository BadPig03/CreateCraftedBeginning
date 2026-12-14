package net.ty.createcraftedbeginning.gas.transfer;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment.PressureModel;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService.EquilibriumPolicy;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record PassiveGasTransferPlan(GasStack gas, long transferableAmount, long sourcePressurePa, double targetPressureCeilingPa, boolean receiverLimited, boolean collision) {
    static final PassiveGasTransferPlan EMPTY = new PassiveGasTransferPlan(GasStack.EMPTY, 0, GasPressure.VACUUM_PA, GasPressure.VACUUM_PA);

    PassiveGasTransferPlan(GasStack gas, long transferableAmount, long sourcePressurePa, double targetPressureCeilingPa) {
        this(gas, transferableAmount, sourcePressurePa, targetPressureCeilingPa, false, false);
    }

    static PassiveGasTransferPlan simulate(GasPressureTransferEndpoint source, GasPressureTransferEndpoint target, long requestedAmount, EquilibriumPolicy policy, boolean useBoundaryAcceptance) {
        if (requestedAmount <= 0 || source.identifiesSameCompartment(target) || source.lacksExactDrainRecovery()) {
            return EMPTY;
        }

        GasStack gas = source.copyGasUnit();
        if (gas.isEmpty()) {
            return EMPTY;
        }

        PressureModel targetModel = target.getPressureModel();
        GasStack fillGas = gas;
        boolean collision = false;
        if (!useBoundaryAcceptance || targetModel == PressureModel.VARIABLE) {
            GasStack targetGas = target.getConflictingGas(gas);
            if (!targetGas.isEmpty()) {
                if (!useBoundaryAcceptance || !target.isPipeContact()) {
                    return EMPTY;
                }

                fillGas = targetGas;
                collision = true;
            }
        }

        double sourcePressurePa = source.getDrainPressurePa(gas);
        double targetPressurePa = target.getFillPressurePa(fillGas);
        if (sourcePressurePa <= targetPressurePa) {
            return EMPTY;
        }

        PressureModel sourceModel = source.getPressureModel();
        double equilibriumPressurePa = calculateEquilibriumPressure(source, target, sourcePressurePa, targetPressurePa);
        double sourcePressureFloorPa = targetModel == PressureModel.VARIABLE ? equilibriumPressurePa : targetPressurePa;
        double targetPressureCeilingPa = sourceModel == PressureModel.VARIABLE ? equilibriumPressurePa : sourcePressurePa;
        long pressureLimitedAmount = requestedAmount;
        long targetRoom = Long.MAX_VALUE;
        if (sourceModel == PressureModel.VARIABLE) {
            long safeDrain = GasPressureTransferMath.maxDrainAmount(source.getStoredAmount(), source.getVolume(), sourcePressurePa, sourcePressureFloorPa);
            pressureLimitedAmount = Math.min(pressureLimitedAmount, safeDrain);
        }
        if (targetModel == PressureModel.VARIABLE) {
            long targetAmount = target.getStoredAmount();
            long targetCapacity = target.getMaxAmount();
            targetRoom = targetCapacity - targetAmount;
            long safeFill = GasPressureTransferMath.maxFillAmount(targetAmount, targetCapacity, target.getVolume(), targetPressurePa, targetPressureCeilingPa, target.getMaxPressurePa());
            pressureLimitedAmount = Math.min(pressureLimitedAmount, safeFill);
        }
        long simulatedDrain = source.simulateDrainAmount(gas, pressureLimitedAmount);
        long candidateAmount = Math.min(pressureLimitedAmount, simulatedDrain);
        long sourcePressureForFill = GasPressure.floor(sourcePressurePa);
        long simulatedFill = target.simulateFillAmount(fillGas, candidateAmount, sourcePressureForFill);
        long transferableAmount = Math.min(candidateAmount, simulatedFill);
        if (transferableAmount == Long.MAX_VALUE && sourceModel == PressureModel.FIXED && targetModel == PressureModel.FIXED) {
            return EMPTY;
        }

        if (transferableAmount > 0) {
            boolean receiverLimited = simulatedFill < candidateAmount
                || targetModel == PressureModel.VARIABLE && transferableAmount == targetRoom;
            return new PassiveGasTransferPlan(gas, transferableAmount, sourcePressureForFill, targetPressureCeilingPa, receiverLimited, collision);
        }

        if (policy != EquilibriumPolicy.BOUNDED_FINAL_UNIT || sourceModel != PressureModel.VARIABLE || targetModel != PressureModel.VARIABLE) {
            return EMPTY;
        }

        long sourceVolume = source.getVolume();
        long targetVolume = target.getVolume();
        long sourceAmount = source.getStoredAmount();
        long targetAmount = target.getStoredAmount();
        if (sourceVolume <= 0 || targetVolume <= 0 || sourceAmount <= 0 || targetAmount >= target.getMaxAmount()) {
            return EMPTY;
        }

        double sourceAfter = GasPressure.pressureExact(sourceAmount - 1, sourceVolume);
        double targetAfter = GasPressure.pressureExact(targetAmount + 1, targetVolume);
        if (targetAfter > sourcePressurePa || targetAfter > target.getMaxPressurePa() || Math.abs(sourceAfter - targetAfter) >= sourcePressurePa - targetPressurePa) {
            return EMPTY;
        }

        if (source.simulateDrainAmount(gas, 1) != 1 || target.simulateFillAmount(gas, 1, sourcePressureForFill) != 1) {
            return EMPTY;
        }

        return new PassiveGasTransferPlan(gas, 1, sourcePressureForFill, sourcePressurePa);
    }

    static PassiveGasTransferPlan simulateAssisted(GasPressureTransferEndpoint source, GasPressureTransferEndpoint target, long limit, long boost, long setpoint, boolean regulated) {
        if (limit <= 0 || boost < 0 || source.identifiesSameCompartment(target) || source.lacksExactDrainRecovery()) {
            return EMPTY;
        }

        GasStack gas = source.getGasStack();
        if (gas.isEmpty()) {
            return EMPTY;
        }

        boolean sourceVariable = source.getPressureModel() == PressureModel.VARIABLE;
        boolean targetVariable = target.getPressureModel() == PressureModel.VARIABLE;
        long sourceVolume = sourceVariable ? source.getVolume() : 0;
        long targetVolume = targetVariable ? target.getVolume() : 0;
        if (sourceVariable && sourceVolume <= 0 || targetVariable && targetVolume <= 0) {
            return EMPTY;
        }

        long targetAmount = target.getStoredAmount();
        GasStack fillGas = gas;
        boolean collision = false;
        if (target.isPipeContact() && targetAmount > 0) {
            GasStack stored = target.getConflictingGas(gas);
            if (!stored.isEmpty()) {
                fillGas = stored;
                collision = true;
            }
        }

        long sourceAmount = sourceVariable ? source.getStoredAmount() : 0;
        double boosted = sourceVariable ? GasPressureTransferMath.pressureWithOffset(sourceAmount, sourceVolume, boost) : source.getDrainPressurePa(gas) + boost;
        double outlet = target.getFillPressurePa(fillGas);
        double ceiling = Math.min(setpoint, GasPressureLimits.clampToHardLimit(boosted));
        boolean pumpExhaustAtLimit = !regulated && sourceVariable && !targetVariable && ceiling == GasPressureLimits.HARD_PRESSURE_PA;
        double drivingPressure = pumpExhaustAtLimit ? boosted : ceiling;
        if (drivingPressure <= outlet) {
            return EMPTY;
        }

        long fillLimit = targetVariable ? GasPressureTransferMath.maxFillAmount(targetAmount, target.getMaxAmount(), targetVolume, outlet, ceiling, target.getMaxPressurePa()) : limit;
        long upper = Math.min(limit, fillLimit);
        upper = Math.min(upper, source.simulateDrainAmount(gas, upper));
        long lower = 0;
        while (lower < upper) {
            long quantity = lower + Math.ceilDiv(upper - lower, 2L);
            double boostedAfter = sourceVariable ? GasPressureTransferMath.pressureWithOffset(sourceAmount - quantity, sourceVolume, boost) : boosted;
            double outletAfter = targetVariable ? GasPressure.pressureExact(targetAmount + quantity, targetVolume) : outlet;
            if (outletAfter <= boostedAfter) {
                lower = quantity;
            }
            else {
                upper = quantity - 1;
            }
        }

        long pressure = GasPressure.floor(ceiling);
        long accepted = target.simulateFillAmount(fillGas, lower, pressure);
        return new PassiveGasTransferPlan(gas.copyWithAmount(1), Math.min(lower, accepted), pressure, ceiling, false, collision);
    }

    private static double calculateEquilibriumPressure(GasPressureTransferEndpoint source, GasPressureTransferEndpoint target, double sourcePressurePa, double targetPressurePa) {
        PressureModel sourceModel = source.getPressureModel();
        PressureModel targetModel = target.getPressureModel();
        if (sourceModel == PressureModel.FIXED) {
            return sourcePressurePa;
        }

        if (targetModel == PressureModel.FIXED) {
            return targetPressurePa;
        }

        long sourceVolume = source.getVolume();
        long targetVolume = target.getVolume();
        if (sourceVolume <= 0 || targetVolume <= 0) {
            return targetPressurePa;
        }

        double totalAmount = (double) source.getStoredAmount() + target.getStoredAmount();
        double totalVolume = (double) sourceVolume + targetVolume;
        if (totalAmount <= 0 || totalVolume <= 0 || !Double.isFinite(totalAmount) || !Double.isFinite(totalVolume)) {
            return targetPressurePa;
        }

        return Math.max(GasPressure.VACUUM_PA, totalAmount * GasPressure.REFERENCE_PRESSURE_PA / totalVolume);
    }

    long maxFillAmountAfterDrain(GasPressureTransferEndpoint target, long drainedAmount) {
        return maxFillAmountAfterDrain(target, drainedAmount, targetPressureCeilingPa);
    }

    long maxFillAmountAfterDrain(GasPressureTransferEndpoint target, long drainedAmount, double currentCeiling) {
        long capped = capFillAtCurrentPressure(target, drainedAmount, currentCeiling);
        if (capped <= 0) {
            return 0;
        }

        long quoted = target.simulateFillAmount(gas, capped, sourcePressurePa);
        return capFillAtCurrentPressure(target, quoted, currentCeiling);
    }

    private long capFillAtCurrentPressure(GasPressureTransferEndpoint target, long amount, double currentCeiling) {
        if (amount <= 0 || target.getPressureModel() != PressureModel.VARIABLE) {
            return amount;
        }

        return Math.min(amount, GasPressureTransferMath.maxFillAmount(target.getStoredAmount(), target.getMaxAmount(), target.getVolume(), target.getFillPressurePa(gas), Math.min(currentCeiling, targetPressureCeilingPa), target.getMaxPressurePa()));
    }
}
