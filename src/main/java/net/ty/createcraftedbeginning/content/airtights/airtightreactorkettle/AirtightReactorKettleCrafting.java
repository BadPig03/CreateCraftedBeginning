package net.ty.createcraftedbeginning.content.airtights.airtightreactorkettle;

import com.simibubi.create.AllItems;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour.InternalFluidHandler;
import com.simibubi.create.foundation.fluid.CombinedTankWrapper;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.handler.GasHandler;
import net.ty.createcraftedbeginning.api.gas.handler.GasStorageHandler;
import net.ty.createcraftedbeginning.content.airtights.airtightreactorkettle.AirtightReactorKettleBlockEntity.CraftPlan;
import net.ty.createcraftedbeginning.foundation.transaction.ResourceTransaction;
import net.ty.createcraftedbeginning.gas.behaviour.SmartGasTankBehaviour;
import net.ty.createcraftedbeginning.gas.behaviour.SmartGasTankBehaviour.InternalGasHandler;
import net.ty.createcraftedbeginning.gas.storage.GasTank;
import net.ty.createcraftedbeginning.gas.storage.handler.CombinedGasStorageHandler;
import net.ty.createcraftedbeginning.recipe.ReactorKettleCraftPreparation;
import net.ty.createcraftedbeginning.recipe.ReactorKettleRecipe;
import net.ty.createcraftedbeginning.recipe.gas.consumption.GasConsumptionPlan;
import net.ty.createcraftedbeginning.recipe.transaction.MachineResourceSnapshots;
import org.jetbrains.annotations.ApiStatus.Internal;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.function.ToIntFunction;
import java.util.function.ToLongFunction;

@Internal
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirtightReactorKettleCrafting {
    private final AirtightReactorKettleBlockEntity kettle;
    private final AirtightReactorKettleInventory outputInventory;

    AirtightReactorKettleCrafting(AirtightReactorKettleBlockEntity kettle, AirtightReactorKettleInventory outputInventory) {
        this.kettle = kettle;
        this.outputInventory = outputInventory;
    }

    @Internal
    public static boolean applyRecipe(AirtightReactorKettleBlockEntity kettle, ReactorKettleRecipe recipe) {
        return ReactorKettleCraftPreparation.prepare(kettle, recipe).map(plan -> kettle.commitRecipeCraft(plan.itemAmounts(), plan.fluidAmounts(), plan.gasPlan(), plan.outputItems(), plan.outputFluids(), plan.outputGases())).orElse(false);
    }

    @Internal
    public static boolean applyCraftingRecipe(AirtightReactorKettleBlockEntity kettle, CraftingRecipe recipe) {
        return AirtightReactorKettleMixingPlanner.planCraftingRecipe(kettle, recipe).map(kettle::commitCraft).orElse(false);
    }

    private static boolean insertFluidOutputs(List<FluidStack> outputFluids, ToIntFunction<FluidStack> fill) {
        for (FluidStack outputFluid : outputFluids) {
            if (outputFluid.isEmpty() || fill.applyAsInt(outputFluid.copy()) == outputFluid.getAmount()) {
                continue;
            }

            return false;
        }

        return true;
    }

    private static boolean insertGasOutputs(List<GasStack> outputGases, ToLongFunction<GasStack> fill) {
        for (GasStack outputGas : outputGases) {
            if (outputGas.isEmpty() || fill.applyAsLong(outputGas.copy()) == outputGas.getAmount()) {
                continue;
            }

            return false;
        }

        return true;
    }

    private static boolean consumeItems(IItemHandler items, List<ItemStack> expectedItems, int[] amounts) {
        for (int slot = 0; slot < amounts.length; slot++) {
            int consumptionAmount = amounts[slot];
            if (consumptionAmount <= 0) {
                continue;
            }

            ItemStack expectedStack = expectedItems.get(slot);
            ItemStack extractedStack = items.extractItem(slot, consumptionAmount, false);
            if (extractedStack.getCount() == consumptionAmount && !expectedStack.isEmpty() && ItemStack.isSameItemSameComponents(extractedStack, expectedStack)) {
                continue;
            }

            return false;
        }

        return true;
    }

    private static boolean consumeFluids(IFluidHandler fluids, List<FluidStack> expectedFluids, int[] amounts) {
        for (int tank = 0; tank < amounts.length; tank++) {
            int consumptionAmount = amounts[tank];
            if (consumptionAmount <= 0) {
                continue;
            }

            FluidStack expectedFluid = expectedFluids.get(tank);
            if (expectedFluid.isEmpty()) {
                return false;
            }

            FluidStack drainedFluid = fluids.drain(expectedFluid.copyWithAmount(consumptionAmount), FluidAction.EXECUTE);
            if (drainedFluid.getAmount() == consumptionAmount && FluidStack.isSameFluidSameComponents(drainedFluid, expectedFluid)) {
                continue;
            }

            return false;
        }

        return true;
    }

    private static boolean canAcceptFluidOutputs(IFluidHandler outputHandler, List<FluidStack> outputFluids) {
        int outputTankCount = outputHandler.getTanks();
        FluidTank[] simulatedTanks = new FluidTank[outputTankCount];
        for (int tank = 0; tank < outputTankCount; tank++) {
            FluidTank simulatedTank = new FluidTank(outputHandler.getTankCapacity(tank));
            simulatedTank.setFluid(outputHandler.getFluidInTank(tank).copy());
            simulatedTanks[tank] = simulatedTank;
        }
        IFluidHandler simulatedHandler = new CombinedTankWrapper(simulatedTanks).enforceVariety();
        return insertFluidOutputs(outputFluids, fluid -> simulatedHandler.fill(fluid, FluidAction.EXECUTE));
    }

    private static boolean canAcceptGasOutputs(GasStorageHandler outputHandler, List<GasStack> outputGases) {
        int outputTankCount = outputHandler.getTanks();
        GasTank[] simulatedTanks = new GasTank[outputTankCount];
        for (int tank = 0; tank < outputTankCount; tank++) {
            GasTank simulatedTank = new GasTank(outputHandler.getTankVolume(tank), outputHandler.getTankMaxPressurePa(tank));
            GasStack storedGas = outputHandler.getGasInTank(tank).copy();
            if (!storedGas.isEmpty() && simulatedTank.fill(storedGas, GasAction.EXECUTE) != storedGas.getAmount()) {
                return false;
            }

            simulatedTanks[tank] = simulatedTank;
        }
        CombinedGasStorageHandler simulatedHandler = new CombinedGasStorageHandler(simulatedTanks);
        simulatedHandler.enforceVariety();
        return insertGasOutputs(outputGases, gas -> simulatedHandler.fill(gas, GasAction.EXECUTE));
    }

    CraftPlan createCraftPlan(int[] itemAmounts, int[] fluidAmounts, GasConsumptionPlan gasPlan, List<ItemStack> outputItems, List<FluidStack> outputFluids, List<GasStack> outputGases) {
        IItemHandlerModifiable availableItems = kettle.getAvailableItems();
        IFluidHandler availableFluids = kettle.getAvailableFluids();
        GasHandler availableGases = kettle.getAvailableGases();
        int itemSlotCount = availableItems.getSlots();
        int fluidTankCount = availableFluids.getTanks();
        int gasTankCount = availableGases.getTanks();
        int plannedGasTankCount = gasPlan.tankAmounts().length;
        if (itemAmounts.length != itemSlotCount || fluidAmounts.length != fluidTankCount || plannedGasTankCount != gasTankCount) {
            throw new IllegalArgumentException("Reactor kettle craft plan resource count mismatch: expected " + itemSlotCount + " item slots, " + fluidTankCount + " fluid tanks and " + gasTankCount + " gas tanks, got " + itemAmounts.length + ", " + fluidAmounts.length + " and " + plannedGasTankCount + ", respectively.");
        }

        for (int amount : itemAmounts) {
            if (amount >= 0) {
                continue;
            }

            throw new IllegalArgumentException("Item consumption amount must be non-negative; got " + amount + '.');
        }
        for (int amount : fluidAmounts) {
            if (amount >= 0) {
                continue;
            }

            throw new IllegalArgumentException("Fluid consumption amount must be non-negative; got " + amount + " mB.");
        }
        return new CraftPlan(MachineResourceSnapshots.copyItems(availableItems), MachineResourceSnapshots.copyFluids(availableFluids), MachineResourceSnapshots.copyGases(availableGases), itemAmounts, fluidAmounts, gasPlan, outputItems, outputFluids, outputGases);
    }

    boolean commitCraft(CraftPlan plan) {
        Level level = kettle.getLevel();
        if (level == null) {
            return false;
        }

        Provider registryProvider = level.registryAccess();
        SmartFluidTankBehaviour inputFluid = kettle.getInputFluidTank();
        SmartFluidTankBehaviour outputFluid = kettle.getOutputFluidTank();
        SmartGasTankBehaviour inputGas = kettle.getInputGasTank();
        SmartGasTankBehaviour outputGas = kettle.getOutputGasTank();
        ResourceTransaction craftTransaction = new ResourceTransaction().add(ResourceTransaction.participant(() -> MachineResourceSnapshots.matchesItems(kettle.getAvailableItems(), plan.expectedItems()), this::snapshotItemInventories, () -> executeItemPlan(plan), this::restoreItemInventories)).add(ResourceTransaction.participant(() -> MachineResourceSnapshots.matchesFluids(kettle.getAvailableFluids(), plan.expectedFluids()), () -> MachineResourceSnapshots.snapshotFluidTanks(registryProvider, inputFluid, outputFluid), () -> executeFluidPlan(plan), snapshot -> MachineResourceSnapshots.restoreFluidTanks(registryProvider, snapshot, inputFluid, outputFluid))).add(ResourceTransaction.participant(() -> MachineResourceSnapshots.matchesGases(kettle.getAvailableGases(), plan.expectedGases()) && plan.gasPlan().canExecute(), () -> MachineResourceSnapshots.snapshotGasTanks(inputGas, outputGas), () -> executeGasPlan(plan), snapshot -> MachineResourceSnapshots.restoreGasTanks(snapshot, inputGas, outputGas)));

        boolean craftSucceeded = craftTransaction.commit();
        if (craftSucceeded && plan.outputItems().stream().anyMatch(outputItem -> outputItem.is(AllItems.ANDESITE_ALLOY))) {
            kettle.awardTechnologicalIteration();
        }
        return craftSucceeded;
    }

    boolean acceptOutputs(List<ItemStack> outputItems, List<FluidStack> outputFluids, List<GasStack> outputGases) {
        IFluidHandler outputFluidHandler = kettle.getOutputFluidTank().getCapability();
        GasStorageHandler outputGasHandler = kettle.getOutputGasTank().getCapability();
        boolean hasItemOutputs = outputItems.stream().anyMatch(outputItem -> !outputItem.isEmpty());
        if (hasItemOutputs && !outputInventory.canAcceptOutputs(outputItems)) {
            return false;
        }

        boolean hasFluidOutputs = outputFluids.stream().anyMatch(outputFluid -> !outputFluid.isEmpty());
        if (hasFluidOutputs && (outputFluidHandler == null || !canAcceptFluidOutputs(outputFluidHandler, outputFluids))) {
            return false;
        }

        boolean hasGasOutputs = outputGases.stream().anyMatch(outputGas -> !outputGas.isEmpty());
        return !hasGasOutputs || canAcceptGasOutputs(outputGasHandler, outputGases);
    }

    private ItemTransactionSnapshot snapshotItemInventories() {
        return new ItemTransactionSnapshot(MachineResourceSnapshots.copyItems(kettle.getInputInventory()), MachineResourceSnapshots.copyItems(outputInventory));
    }

    private void restoreItemInventories(ItemTransactionSnapshot snapshot) {
        MachineResourceSnapshots.restoreItems(kettle.getInputInventory(), snapshot.inputItems());
        MachineResourceSnapshots.restoreItems(outputInventory, snapshot.outputItems());
    }

    private boolean executeItemPlan(CraftPlan plan) {
        return consumeItems(kettle.getAvailableItems(), plan.expectedItems(), plan.itemAmounts()) && outputInventory.insertOutputs(plan.outputItems());
    }

    private boolean executeFluidPlan(CraftPlan plan) {
        if (!consumeFluids(kettle.getAvailableFluids(), plan.expectedFluids(), plan.fluidAmounts())) {
            return false;
        }

        InternalFluidHandler output = (InternalFluidHandler) kettle.getOutputFluidTank().getCapability();
        return insertFluidOutputs(plan.outputFluids(), fluid -> output.forceFill(fluid, FluidAction.EXECUTE));
    }

    private boolean executeGasPlan(CraftPlan plan) {
        if (!plan.gasPlan().execute()) {
            return false;
        }

        InternalGasHandler output = kettle.getOutputGasTank().getInternalGasHandler();
        return insertGasOutputs(plan.outputGases(), gas -> output.forceFill(gas, GasAction.EXECUTE));
    }

    private record ItemTransactionSnapshot(List<ItemStack> inputItems, List<ItemStack> outputItems) {}
}
