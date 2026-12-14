package net.ty.createcraftedbeginning.recipe;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.items.IItemHandler;
import net.ty.createcraftedbeginning.recipe.gas.processing.GasProcessingRecipeParams;
import net.ty.createcraftedbeginning.recipe.gas.processing.StandardGasProcessingRecipe;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public abstract class GasExchangeRecipe extends StandardGasProcessingRecipe<SingleRecipeInput> {
    GasExchangeRecipe(CCBRecipeTypes type, GasProcessingRecipeParams params) {
        super(type, params);
    }

    @Override
    public boolean matches(SingleRecipeInput input, Level level) {
        return fluidIngredients.isEmpty() && !ingredients.isEmpty() && !input.isEmpty() && ingredients.getFirst().test(input.getItem(0));
    }

    @Override
    protected int getMaxInputCount() {
        return 1;
    }

    @Override
    protected int getMaxOutputCount() {
        return 1;
    }

    @Override
    protected int getMaxFluidInputCount() {
        return 1;
    }

    @Override
    protected int getMaxFluidOutputCount() {
        return 1;
    }

    @Override
    protected void validateSpecial(List<String> errors) {
        int inputMediumCount = (ingredients.isEmpty() ? 0 : 1) + (fluidIngredients.isEmpty() ? 0 : 1);
        if (inputMediumCount != 1) {
            errors.add("Gas exchange recipes require exactly one item or fluid input.");
        }

        int outputMediumCount = (results.isEmpty() ? 0 : 1) + (fluidResults.isEmpty() ? 0 : 1);
        if (outputMediumCount != 1) {
            errors.add("Gas exchange recipes require exactly one item or fluid output.");
        }

        if (!fluidIngredients.isEmpty() && fluidIngredients.getFirst().amount() <= 0) {
            errors.add("Fluid gas exchange recipe input amount must be greater than zero.");
        }

        if (fluidResults.isEmpty()) {
            return;
        }

        FluidStack result = fluidResults.getFirst();
        if (!result.isEmpty() && result.getAmount() > 0) {
            return;
        }

        errors.add("Fluid gas exchange recipe output must not be empty.");
    }

    public boolean hasItemInput() {
        return !ingredients.isEmpty();
    }

    public boolean hasFluidInput() {
        return !fluidIngredients.isEmpty();
    }

    public boolean hasItemOutput() {
        return !results.isEmpty();
    }

    public boolean hasFluidOutput() {
        return !fluidResults.isEmpty();
    }

    public boolean canProcessOnBelt() {
        return hasItemInput() && hasItemOutput();
    }

    public ItemStack rollFirstResult(Level level) {
        return rollResults(level.random).stream().findFirst().orElse(ItemStack.EMPTY);
    }

    public SizedFluidIngredient getFluidIngredient() {
        if (fluidIngredients.isEmpty()) {
            throw new IllegalStateException("Gas exchange recipe has no fluid ingredient.");
        }

        return fluidIngredients.getFirst();
    }

    public FluidStack getFluidResult() {
        if (fluidResults.isEmpty()) {
            return FluidStack.EMPTY;
        }

        return fluidResults.getFirst();
    }

    public Ingredient getIngredient() {
        if (ingredients.isEmpty()) {
            return Ingredient.EMPTY;
        }

        return ingredients.getFirst();
    }

    boolean matchesBasinInput(IItemHandler items, IFluidHandler fluids) {
        if (hasItemInput()) {
            Ingredient ingredient = getIngredient();
            for (int slot = 0; slot < items.getSlots(); slot++) {
                ItemStack itemStack = items.getStackInSlot(slot);
                if (!itemStack.isEmpty() && ingredient.test(itemStack)) {
                    return true;
                }
            }

            return false;
        }

        return hasFluidInput() && matchesFluid(fluids);
    }

    boolean matchesFluid(IFluidHandler fluids) {
        if (hasItemInput() || !hasFluidInput()) {
            return false;
        }

        SizedFluidIngredient fluidIngredient = getFluidIngredient();
        int remainingAmount = fluidIngredient.amount();
        for (int tankIndex = 0; tankIndex < fluids.getTanks() && remainingAmount > 0; tankIndex++) {
            FluidStack fluidStack = fluids.getFluidInTank(tankIndex);
            if (fluidStack.isEmpty() || !fluidIngredient.test(fluidStack)) {
                continue;
            }

            remainingAmount -= Math.min(remainingAmount, fluidStack.getAmount());
        }
        return remainingAmount <= 0;
    }
}
