package net.ty.createcraftedbeginning.recipe;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.SingleItemRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class LaserProcessingRecipe extends SingleItemRecipe {
    private LaserProcessingRecipe(String group, Ingredient ingredient, ItemStack result) {
        super(CCBRecipeTypes.LASER_PROCESSING.getType(), CCBRecipeTypes.LASER_PROCESSING.getSerializer(), group, ingredient, result);
    }

    @Override
    public boolean matches(SingleRecipeInput input, Level level) {
        return ingredient.test(input.item());
    }

    static final class Serializer extends SingleItemRecipe.Serializer<LaserProcessingRecipe> {
        Serializer() {
            super(LaserProcessingRecipe::new);
        }
    }
}
