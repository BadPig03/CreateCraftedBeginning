package net.ty.createcraftedbeginning.content.airtights.gasinjectionchamber;

import com.simibubi.create.content.processing.basin.BasinBlock;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.ty.createcraftedbeginning.content.airtights.gasinjectionchamber.GasInjectionChamberBasinPlanner.BasinInputs;
import net.ty.createcraftedbeginning.content.airtights.gasinjectionchamber.GasInjectionChamberBasinPlanner.BasinPlan;
import net.ty.createcraftedbeginning.recipe.GasInjectionRecipe;
import net.ty.createcraftedbeginning.recipe.transaction.BasinItemOutputCapacity;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasInjectionChamberBasinOutputs {
    static boolean canAccept(BasinBlockEntity basin, List<ItemStack> items, List<FluidStack> fluids) {
        if (!basin.canContinueProcessing()) {
            return false;
        }

        if (items.size() > 1 && basin.getBlockState().getOptionalValue(BasinBlock.FACING).orElse(Direction.DOWN) == Direction.DOWN && !BasinItemOutputCapacity.canFit(basin.getOutputInventory(), items)) {
            return false;
        }

        return basin.acceptOutputs(items, fluids, true);
    }

    static List<ItemStack> createPotentialItemResults(GasInjectionRecipe recipe, int batchSize) {
        List<ItemStack> resultStacks = new ArrayList<>();
        if (!recipe.hasItemOutput() || batchSize <= 0) {
            return resultStacks;
        }

        for (ProcessingOutput output : recipe.getRollableResults()) {
            ItemStack resultPerBatch = output.getStack();
            if (resultPerBatch.isEmpty()) {
                continue;
            }

            for (int batch = 0; batch < batchSize; batch++) {
                GasInjectionItemOutputs.add(resultStacks, resultPerBatch);
            }
        }
        return resultStacks;
    }

    private static List<ItemStack> rollItemResults(GasInjectionRecipe recipe, Level level, int batchSize) {
        List<ItemStack> resultStacks = new ArrayList<>();
        if (!recipe.hasItemOutput() || batchSize <= 0) {
            return resultStacks;
        }

        for (int batch = 0; batch < batchSize; batch++) {
            for (ItemStack resultStack : recipe.rollResults(level.random)) {
                GasInjectionItemOutputs.add(resultStacks, resultStack);
            }
        }
        return resultStacks;
    }

    Optional<BasinPlan> preview(BasinBlockEntity basin, BasinInputs inputs) {
        return createPlan(basin, inputs, false);
    }

    Optional<BasinPlan> roll(BasinBlockEntity basin, BasinInputs inputs) {
        return createPlan(basin, inputs, true);
    }

    FluidStack getBatchFluidResult(GasInjectionRecipe recipe, int batchSize) {
        if (!recipe.hasFluidOutput() || batchSize <= 0) {
            return FluidStack.EMPTY;
        }

        FluidStack resultPerBatch = recipe.getFluidResult();
        if (resultPerBatch.isEmpty()) {
            return FluidStack.EMPTY;
        }

        long resultAmount = (long) resultPerBatch.getAmount() * batchSize;
        if (resultAmount <= 0 || resultAmount > Integer.MAX_VALUE) {
            return FluidStack.EMPTY;
        }

        return resultPerBatch.copyWithAmount((int) resultAmount);
    }

    private Optional<BasinPlan> createPlan(BasinBlockEntity basin, BasinInputs inputs, boolean rollRandomItemOutputs) {
        GasInjectionRecipe recipe = inputs.recipe();
        int batchSize = inputs.batchSize();
        List<ItemStack> itemResults = rollRandomItemOutputs ? rollItemResults(recipe, inputs.level(), batchSize) : createPotentialItemResults(recipe, batchSize);
        FluidStack fluidResult = getBatchFluidResult(recipe, batchSize);
        if (!rollRandomItemOutputs && recipe.hasItemOutput() && itemResults.isEmpty() || recipe.hasFluidOutput() && fluidResult.isEmpty()) {
            return Optional.empty();
        }

        List<FluidStack> fluidResults = fluidResult.isEmpty() ? List.of() : List.of(fluidResult);
        if (!canAccept(basin, itemResults, fluidResults)) {
            return Optional.empty();
        }

        return Optional.of(new BasinPlan(recipe, inputs.gasPlan(), inputs.itemInputs(), inputs.fluidInputs(), itemResults, fluidResults));
    }
}
