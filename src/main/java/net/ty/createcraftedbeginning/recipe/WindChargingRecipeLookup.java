package net.ty.createcraftedbeginning.recipe;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.recipe.WindChargingRecipe.WindChargingAction;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class WindChargingRecipeLookup {

    private WindChargingRecipeLookup() {
    }

    public static WindChargingData resolveWindChargingData(Level level, ItemStack itemStack) {
        RecipeHolder<WindChargingRecipe> effect = null;
        RecipeHolder<WindChargingRecipe> remainder = null;
        for (RecipeHolder<WindChargingRecipe> candidate : level.getRecipeManager().<SingleRecipeInput, WindChargingRecipe>getAllRecipesFor(CCBRecipeTypes.WIND_CHARGING.getType())) {
            WindChargingRecipe recipe = candidate.value();
            if (recipe.isFluidRecipe() || !recipe.getIngredient().test(itemStack)) {
                continue;
            }

            if (recipe.isReturnOnly()) {
                remainder = preferred(remainder, candidate);
                continue;
            }

            effect = preferred(effect, candidate);
        }

        WindChargingAction action;
        int time;
        if (effect == null) {
            WindChargingData food = new WindChargingFoodValue(itemStack).calculate();
            if (food.amount() <= 0) {
                return food;
            }

            action = food.action();
            time = food.time();
        }
        else {
            WindChargingRecipe recipe = effect.value();
            action = recipe.getAction();
            time = recipe.getProcessingDuration();
        }

        ItemStack result = WindChargingRemainderLookup.resolve(level, itemStack, effect, remainder);
        return new WindChargingData(action, time, 1, result);
    }

    static RecipeHolder<WindChargingRecipe> preferred(@Nullable RecipeHolder<WindChargingRecipe> current, RecipeHolder<WindChargingRecipe> candidate) {
        if (current == null) {
            return candidate;
        }

        int priority = Integer.compare(candidate.value().getPriority(), current.value().getPriority());
        if (priority > 0 || priority == 0 && candidate.id().toString().compareTo(current.id().toString()) < 0) {
            return candidate;
        }

        return current;
    }

    public record WindChargingData(WindChargingAction action, int time, int amount, ItemStack recipeResult) {
        public WindChargingData {
            recipeResult = recipeResult.copy();
        }

        @Override
        public ItemStack recipeResult() {
            return recipeResult.copy();
        }
    }
}
