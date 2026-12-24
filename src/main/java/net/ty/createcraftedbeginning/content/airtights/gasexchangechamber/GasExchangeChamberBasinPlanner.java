package net.ty.createcraftedbeginning.content.airtights.gasexchangechamber;

import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.items.IItemHandler;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import net.ty.createcraftedbeginning.gas.atmosphere.AtmosphereStateResolver;
import net.ty.createcraftedbeginning.recipe.GasExchangeRecipe;
import net.ty.createcraftedbeginning.recipe.GasExtractionRecipe;
import net.ty.createcraftedbeginning.recipe.GasExtractionRecipeLookup;
import net.ty.createcraftedbeginning.recipe.GasInjectionRecipeLookup;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Internal
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasExchangeChamberBasinPlanner {
    private final GasExchangeChamberBlockEntity chamber;

    @Internal
    public GasExchangeChamberBasinPlanner(GasExchangeChamberBlockEntity chamber) {
        this.chamber = chamber;
    }

    static boolean canDrainItems(IItemHandler items, List<ItemDrain> drainPlan) {
        for (ItemDrain itemDrain : drainPlan) {
            ItemStack simulatedDrain = items.extractItem(itemDrain.slot(), itemDrain.count(), true);
            if (simulatedDrain.getCount() == itemDrain.count() && ItemStack.isSameItemSameComponents(simulatedDrain, itemDrain.expectedStack())) {
                continue;
            }

            return false;
        }

        return true;
    }

    static boolean canDrainFluids(IFluidHandler fluids, List<FluidStack> drainPlan) {
        for (FluidStack drainRequest : drainPlan) {
            FluidStack simulatedDrain = fluids.drain(drainRequest, FluidAction.SIMULATE);
            if (simulatedDrain.getAmount() == drainRequest.getAmount() && FluidStack.isSameFluidSameComponents(simulatedDrain, drainRequest)) {
                continue;
            }

            return false;
        }

        return true;
    }

    private static @Nullable List<ItemDrain> createItemDrainPlan(Ingredient ingredient, IItemHandler items, int batchSize) {
        if (batchSize <= 0) {
            return null;
        }

        int remainingCount = batchSize;
        List<ItemDrain> drainPlan = new ArrayList<>();
        for (int slot = 0; slot < items.getSlots() && remainingCount > 0; slot++) {
            ItemStack itemStack = items.getStackInSlot(slot);
            if (itemStack.isEmpty() || !ingredient.test(itemStack)) {
                continue;
            }

            int drainCount = Math.min(remainingCount, itemStack.getCount());
            if (drainCount <= 0) {
                continue;
            }

            drainPlan.add(new ItemDrain(slot, itemStack.copy(), drainCount));
            remainingCount -= drainCount;
        }

        if (remainingCount != 0) {
            return null;
        }

        return drainPlan;
    }

    private static @Nullable List<FluidStack> createFluidDrainPlan(SizedFluidIngredient ingredient, IFluidHandler fluids, int batchSize) {
        if (batchSize <= 0) {
            return null;
        }

        long requiredAmount = (long) ingredient.amount() * batchSize;
        if (requiredAmount <= 0 || requiredAmount > Integer.MAX_VALUE) {
            return null;
        }

        int remainingAmount = (int) requiredAmount;
        List<FluidStack> drainPlan = new ArrayList<>();
        for (int tankIndex = 0; tankIndex < fluids.getTanks() && remainingAmount > 0; tankIndex++) {
            FluidStack fluidStack = fluids.getFluidInTank(tankIndex);
            if (fluidStack.isEmpty() || !ingredient.test(fluidStack)) {
                continue;
            }

            int drainAmount = Math.min(remainingAmount, fluidStack.getAmount());
            if (drainAmount <= 0) {
                continue;
            }

            FluidStack drainRequest = fluidStack.copyWithAmount(drainAmount);
            boolean mergedWithExisting = false;
            for (FluidStack plannedDrain : drainPlan) {
                if (!FluidStack.isSameFluidSameComponents(plannedDrain, drainRequest)) {
                    continue;
                }

                plannedDrain.setAmount(plannedDrain.getAmount() + drainAmount);
                mergedWithExisting = true;
                break;
            }

            if (!mergedWithExisting) {
                drainPlan.add(drainRequest);
            }
            remainingAmount -= drainAmount;
        }

        if (remainingAmount != 0) {
            return null;
        }

        return drainPlan;
    }

    private static long getMatchingItemCount(Ingredient ingredient, IItemHandler items) {
        long matchingCount = 0;
        for (int slot = 0; slot < items.getSlots(); slot++) {
            ItemStack itemStack = items.getStackInSlot(slot);
            if (itemStack.isEmpty() || !ingredient.test(itemStack)) {
                continue;
            }

            matchingCount += itemStack.getCount();
        }
        return matchingCount;
    }

    private static long getMatchingFluidAmount(SizedFluidIngredient ingredient, IFluidHandler fluids) {
        long matchingAmount = 0;
        for (int tankIndex = 0; tankIndex < fluids.getTanks(); tankIndex++) {
            FluidStack fluidStack = fluids.getFluidInTank(tankIndex);
            if (fluidStack.isEmpty() || !ingredient.test(fluidStack)) {
                continue;
            }

            matchingAmount += fluidStack.getAmount();
        }
        return matchingAmount;
    }

    private static boolean matchesBasinFilter(BasinBlockEntity basin, GasExchangeRecipe recipe) {
        FilteringBehaviour filter = basin.getFilter();
        if (filter == null) {
            return false;
        }

        if (recipe.hasItemOutput()) {
            List<ProcessingOutput> outputs = recipe.getRollableResults();
            if (outputs.isEmpty()) {
                return false;
            }

            ItemStack firstOutput = outputs.getFirst().getStack();
            return !firstOutput.isEmpty() && filter.test(firstOutput);
        }

        FluidStack fluidResult = recipe.getFluidResult();
        return !fluidResult.isEmpty() && filter.test(fluidResult);
    }

    private static boolean canProcessBatch(BasinBlockEntity basin, IItemHandler items, IFluidHandler fluids, GasExchangeRecipe recipe, int batchSize) {
        List<ItemDrain> itemDrainPlan = recipe.hasItemInput() ? createItemDrainPlan(recipe.getIngredient(), items, batchSize) : List.of();
        List<FluidStack> fluidDrainPlan = recipe.hasFluidInput() ? createFluidDrainPlan(recipe.getFluidIngredient(), fluids, batchSize) : List.of();
        if (itemDrainPlan == null || fluidDrainPlan == null || !canDrainItems(items, itemDrainPlan) || !canDrainFluids(fluids, fluidDrainPlan)) {
            return false;
        }

        GasExchangeChamberBasinOutputs outputs = new GasExchangeChamberBasinOutputs();
        List<ItemStack> itemResults = GasExchangeChamberBasinOutputs.createPotentialItemResults(recipe, batchSize);
        FluidStack fluidResult = outputs.getBatchFluidResult(recipe, batchSize);
        if (recipe.hasItemOutput() && itemResults.isEmpty() || recipe.hasFluidOutput() && fluidResult.isEmpty()) {
            return false;
        }

        List<FluidStack> fluidResults = fluidResult.isEmpty() ? List.of() : List.of(fluidResult);
        return GasExchangeChamberBasinOutputs.canAccept(basin, itemResults, fluidResults);
    }

    @Internal
    public Optional<BasinPlan> createPlan(BasinBlockEntity basin, @Nullable GasExchangeRecipe recipe) {
        return createPlan(basin, recipe, null);
    }

    Optional<BasinPlan> findPlan(BasinBlockEntity basin, GasExchangeChamberWait wait) {
        Level level = chamber.getLevel();
        if (level == null || basin.inputTank == null || !basin.canContinueProcessing()) {
            return Optional.empty();
        }

        IItemHandler inputItems = basin.getInputInventory();
        IFluidHandler inputFluids = basin.inputTank.getCapability();
        if (chamber.isExtracting()) {
            return GasExtractionRecipeLookup.findBasinResult(level, inputItems, inputFluids, recipe -> createPlan(basin, recipe, wait));
        }

        GasPressureCompartment tank = chamber.getGasTank();
        GasInjectionRecipeLookup lookup = new GasInjectionRecipeLookup(level, tank, recipe -> {
            if (!matchesBasinFilter(basin, recipe) || GasExchangeChamberBasinIntegration.getTransactionView(basin) == null || !canProcessBatch(basin, inputItems, inputFluids, recipe, 1)) {
                return;
            }

            wait.blockInjection(recipe.getGasRequirement(), tank.getPressurePa());
        });
        return lookup.findBasinResult(inputItems, inputFluids, recipe -> createPlan(basin, recipe));
    }

    Optional<BasinInputs> planInputs(BasinBlockEntity basin, @Nullable GasExchangeRecipe recipe) {
        return planInputs(basin, recipe, null);
    }

    private Optional<BasinPlan> createPlan(BasinBlockEntity basin, @Nullable GasExchangeRecipe recipe, @Nullable GasExchangeChamberWait wait) {
        return planInputs(basin, recipe, wait).flatMap(inputs -> new GasExchangeChamberBasinOutputs().preview(basin, inputs));
    }

    private Optional<BasinInputs> planInputs(BasinBlockEntity basin, @Nullable GasExchangeRecipe recipe, @Nullable GasExchangeChamberWait wait) {
        Level level = chamber.getLevel();
        if (level == null || basin.inputTank == null || recipe == null || recipe.hasItemInput() == recipe.hasFluidInput() || recipe.hasItemOutput() == recipe.hasFluidOutput()) {
            return Optional.empty();
        }

        if (GasExchangeChamberBasinIntegration.getTransactionView(basin) == null) {
            return Optional.empty();
        }

        IItemHandler inputItems = basin.getInputInventory();
        IFluidHandler inputFluids = basin.inputTank.getCapability();
        long atmospherePa = recipe instanceof GasExtractionRecipe ? AtmosphereStateResolver.resolvePressurePa(level, chamber.getBlockPos()) : 0;
        int limit = getMaxBatchSize(basin, inputItems, inputFluids, recipe, atmospherePa, wait);
        if (limit <= 0) {
            return Optional.empty();
        }

        Optional<GasExchangeChamberRecipePlan> plannedGas = GasExchangeChamberRecipePlan.plan(recipe, chamber.getGasTank(), limit, atmospherePa);
        if (plannedGas.isEmpty()) {
            return Optional.empty();
        }

        GasExchangeChamberRecipePlan gasPlan = plannedGas.get();
        int batchSize = gasPlan.batchSize();
        List<ItemDrain> itemDrainPlan = recipe.hasItemInput() ? createItemDrainPlan(recipe.getIngredient(), inputItems, batchSize) : List.of();
        List<FluidStack> fluidDrainPlan = recipe.hasFluidInput() ? createFluidDrainPlan(recipe.getFluidIngredient(), inputFluids, batchSize) : List.of();
        if (batchSize <= 0 || itemDrainPlan == null || fluidDrainPlan == null || !canDrainItems(inputItems, itemDrainPlan) || !canDrainFluids(inputFluids, fluidDrainPlan)) {
            return Optional.empty();
        }

        return Optional.of(new BasinInputs(level, recipe, batchSize, gasPlan, itemDrainPlan, fluidDrainPlan));
    }

    private int getMaxBatchSize(BasinBlockEntity basin, IItemHandler items, IFluidHandler fluids, GasExchangeRecipe recipe, long atmospherePa, @Nullable GasExchangeChamberWait wait) {
        if (!matchesBasinFilter(basin, recipe)) {
            return 0;
        }

        long maxByInput;
        long maxByIntegerRange = Integer.MAX_VALUE;
        if (recipe.hasItemInput()) {
            maxByInput = getMatchingItemCount(recipe.getIngredient(), items);
        }
        else {
            SizedFluidIngredient fluidIngredient = recipe.getFluidIngredient();
            int fluidPerBatch = fluidIngredient.amount();
            if (fluidPerBatch <= 0) {
                return 0;
            }

            maxByInput = getMatchingFluidAmount(fluidIngredient, fluids) / fluidPerBatch;
            maxByIntegerRange = Math.min(maxByIntegerRange, Integer.MAX_VALUE / (long) fluidPerBatch);
        }

        if (recipe.hasFluidOutput()) {
            FluidStack resultPerBatch = recipe.getFluidResult();
            if (resultPerBatch.isEmpty() || resultPerBatch.getAmount() <= 0) {
                return 0;
            }

            maxByIntegerRange = Math.min(maxByIntegerRange, Integer.MAX_VALUE / (long) resultPerBatch.getAmount());
        }

        long theoreticalMaximum = Math.min(maxByInput, maxByIntegerRange);
        if (theoreticalMaximum <= 0) {
            return 0;
        }

        int minimumBatchSize = 0;
        int maximumBatchSize = (int) theoreticalMaximum;
        if (recipe instanceof GasExtractionRecipe extraction) {
            maximumBatchSize = GasExchangeChamberRecipePlan.extractionCount(extraction, chamber.getGasTank(), maximumBatchSize, atmospherePa);
            if (maximumBatchSize == 0 && wait != null && GasExchangeChamberRecipePlan.isExtractionGasCompatible(chamber.getGasInTank(), extraction.getPrimaryGasResult()) && canProcessBatch(basin, items, fluids, recipe, 1)) {
                wait.blockExtraction();
            }
        }
        while (minimumBatchSize < maximumBatchSize) {
            int candidateBatchSize = minimumBatchSize + Math.ceilDiv(maximumBatchSize - minimumBatchSize, 2);
            if (!canProcessBatch(basin, items, fluids, recipe, candidateBatchSize)) {
                maximumBatchSize = candidateBatchSize - 1;
                continue;
            }

            minimumBatchSize = candidateBatchSize;
        }
        return minimumBatchSize;
    }

    @Internal
    public record ItemDrain(int slot, ItemStack expectedStack, int count) {}

    @Internal
    public record BasinPlan(GasExchangeRecipe recipe, GasExchangeChamberRecipePlan gasPlan, List<ItemDrain> itemInputs, List<FluidStack> fluidInputs, List<ItemStack> itemResults, List<FluidStack> fluidResults) {
        boolean hasRequiredGas() {
            return gasPlan.canExecute();
        }
    }

    record BasinInputs(Level level, GasExchangeRecipe recipe, int batchSize, GasExchangeChamberRecipePlan gasPlan, List<ItemDrain> itemInputs, List<FluidStack> fluidInputs) {}
}
