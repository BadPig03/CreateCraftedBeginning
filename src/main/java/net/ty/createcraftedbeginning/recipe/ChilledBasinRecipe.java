package net.ty.createcraftedbeginning.recipe;

import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.content.processing.recipe.ProcessingRecipeParams;
import com.simibubi.create.foundation.recipe.IRecipeTypeInfo;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.crafting.Ingredient;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public abstract class ChilledBasinRecipe extends BasinRecipe {
    protected ChilledBasinRecipe(IRecipeTypeInfo typeInfo, ProcessingRecipeParams params) {
        super(typeInfo, params);
    }

    @Override
    public List<String> validate() {
        List<String> errors = super.validate();
        if (getFluidIngredients().isEmpty() && getIngredients().stream().allMatch(Ingredient::isEmpty)) {
            errors.add("Chilled basin recipes must have at least one item or fluid ingredient; got none.");
        }

        if (getRollableResults().isEmpty() && getFluidResults().isEmpty()) {
            errors.add("Chilled basin recipes must have at least one item or fluid output; got none.");
        }

        return errors;
    }

    @Override
    protected boolean canRequireHeat() {
        return false;
    }
}
