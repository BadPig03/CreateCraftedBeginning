package net.ty.createcraftedbeginning.recipe;

import com.simibubi.create.content.processing.recipe.HeatCondition;
import com.simibubi.create.content.processing.recipe.ProcessingRecipeParams;
import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class MagmaFuelRecipe extends StandardProcessingRecipe<SingleRecipeInput> {
    MagmaFuelRecipe(ProcessingRecipeParams params) {
        super(CCBRecipeTypes.MAGMA_FUEL, params);
    }

    @Override
    public boolean matches(SingleRecipeInput input, Level level) {
        return false;
    }

    @Override
    protected int getMaxInputCount() {
        return 0;
    }

    @Override
    protected int getMaxOutputCount() {
        return 0;
    }

    @Override
    protected int getMaxFluidInputCount() {
        return 1;
    }

    @Override
    protected boolean canSpecifyDuration() {
        return true;
    }

    @Override
    protected boolean canRequireHeat() {
        return true;
    }

    public boolean isSuperheated() {
        return requiredHeat == HeatCondition.SUPERHEATED;
    }

    public boolean isValidFuel() {
        return ingredients.isEmpty() && fluidIngredients.size() == 1 && getProcessingDuration() > 0 && (requiredHeat == HeatCondition.HEATED || isSuperheated());
    }

    public SizedFluidIngredient getFuel() {
        return fluidIngredients.getFirst();
    }
}
