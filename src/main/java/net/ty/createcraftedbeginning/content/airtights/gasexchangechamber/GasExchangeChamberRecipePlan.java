package net.ty.createcraftedbeginning.content.airtights.gasexchangechamber;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import net.ty.createcraftedbeginning.foundation.transaction.ResourceTransaction;
import net.ty.createcraftedbeginning.foundation.transaction.TransactionParticipant;
import net.ty.createcraftedbeginning.gas.behaviour.SmartGasTankBehaviour;
import net.ty.createcraftedbeginning.recipe.GasExchangeRecipe;
import net.ty.createcraftedbeginning.recipe.GasExtractionRecipe;
import net.ty.createcraftedbeginning.recipe.GasInjectionRecipe;
import net.ty.createcraftedbeginning.recipe.gas.GasRecipeRequirement;
import net.ty.createcraftedbeginning.recipe.gas.consumption.GasConsumptionPlan;
import net.ty.createcraftedbeginning.recipe.gas.consumption.GasConsumptionPlanner;
import net.ty.createcraftedbeginning.recipe.gas.consumption.GasRecipePressureSpeed;
import net.ty.createcraftedbeginning.recipe.transaction.MachineResourceSnapshots;
import net.ty.createcraftedbeginning.recipe.transaction.MachineResourceSnapshots.GasTankSnapshot;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Optional;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record GasExchangeChamberRecipePlan(GasExchangeRecipe recipe, int batchSize, GasPressureCompartment tank, @Nullable GasConsumptionPlan consumption, long atmospherePa) {
    private static final long HALF_BONUS_PRESSURE_PA = GasPressure.REFERENCE_PRESSURE_PA / 2;

    static Optional<GasExchangeChamberRecipePlan> plan(GasExchangeRecipe recipe, GasPressureCompartment tank, int desiredCount, long atmospherePa) {
        if (recipe instanceof GasExtractionRecipe extraction) {
            int count = extractionCount(extraction, tank, desiredCount, atmospherePa);
            return Optional.of(new GasExchangeChamberRecipePlan(recipe, count, tank, null, atmospherePa));
        }

        GasInjectionRecipe injection = (GasInjectionRecipe) recipe;
        GasRecipeRequirement requirement = injection.getGasRequirement();
        int count = GasConsumptionPlanner.findMaximumMultiplier(requirement, tank, desiredCount);
        if (count <= 0) {
            return Optional.empty();
        }

        return GasConsumptionPlanner.plan(requirement, tank, count).map(plan -> new GasExchangeChamberRecipePlan(recipe, count, tank, plan, 0));
    }

    static int extractionCount(GasExtractionRecipe recipe, GasPressureCompartment tank, int desiredCount, long atmospherePa) {
        GasStack result = recipe.getPrimaryGasResult();
        GasStack stored = tank.getGasStack();
        if (desiredCount <= 0 || result.isEmpty() || !stored.isEmpty() && !GasStack.isSameGasSameComponents(stored, result)) {
            return 0;
        }

        long volume = tank.getVolume();
        long amount = stored.getAmount();
        long lastStart = GasPressure.minimumAmountForPressure(volume, atmospherePa) - 1;
        long maximumPressurePa = recipe.getMaximumPressurePa();
        if (maximumPressurePa < atmospherePa) {
            lastStart = Math.min(lastStart, GasPressure.amount(volume, maximumPressurePa));
        }
        if (amount > lastStart) {
            return 0;
        }

        long perCraft = result.getAmount();
        long byPressure = 1 + (lastStart - amount) / perCraft;
        long byCapacity = (tank.getMaxAmount() - amount) / perCraft;
        return (int) Math.min(desiredCount, Math.min(byPressure, byCapacity));
    }

    boolean canExecute() {
        if (consumption != null) {
            return consumption.canExecute();
        }

        return batchSize > 0 && extractionCount((GasExtractionRecipe) recipe, tank, batchSize, atmospherePa) == batchSize;
    }

    float pressureSpeedMultiplier() {
        if (consumption != null) {
            return GasRecipePressureSpeed.multiplierAtStart(consumption);
        }

        double pressurePa = GasPressure.pressureExact(tank.getStoredAmount(), tank.getVolume());
        return GasRecipePressureSpeed.multiplierForHeadroom(atmospherePa - pressurePa, HALF_BONUS_PRESSURE_PA);
    }

    TransactionParticipant<GasTankSnapshot> gasParticipant(GasExchangeChamberBlockEntity chamber) {
        if (consumption != null) {
            return GasExchangeChamberTransactions.gasParticipant(chamber, consumption);
        }

        GasStack result = recipe.getPrimaryGasResult();
        long amount = Math.multiplyExact(result.getAmount(), batchSize);
        GasStack output = result.copyWithAmount(amount);
        SmartGasTankBehaviour storage = chamber.getGasTankBehaviour();
        return ResourceTransaction.participant(() -> canExecute() && tank.fill(output, GasAction.SIMULATE) == amount, () -> MachineResourceSnapshots.snapshotGasTanks(storage), () -> canExecute() && tank.fill(output, GasAction.EXECUTE) == amount, snapshot -> MachineResourceSnapshots.restoreGasTanks(snapshot, storage));
    }
}
