package net.ty.createcraftedbeginning.recipe;

import com.simibubi.create.content.processing.recipe.ProcessingRecipeParams;
import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class ChillingRecipe extends StandardProcessingRecipe<SingleRecipeInput> {
    public ChillingRecipe(ProcessingRecipeParams params) {
        super(CCBRecipeTypes.CHILLING, params);
    }

    @Override
    public List<String> validate() {
        List<String> errors = super.validate();
        if (getIngredients().stream().allMatch(Ingredient::isEmpty)) {
            errors.add("Chilling recipes must have one item ingredient; got none.");
        }

        if (getRollableResults().isEmpty()) {
            errors.add("Chilling recipes must have at least one item output; got none.");
        }

        return errors;
    }

    @Override
    public boolean matches(SingleRecipeInput input, Level level) {
        return !input.isEmpty() && ingredients.getFirst().test(input.getItem(0));
    }

    @Override
    protected int getMaxInputCount() {
        return 1;
    }

    @Override
    protected int getMaxOutputCount() {
        return 12;
    }
}
