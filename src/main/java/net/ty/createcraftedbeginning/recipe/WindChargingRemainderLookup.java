package net.ty.createcraftedbeginning.recipe;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class WindChargingRemainderLookup {
    private WindChargingRemainderLookup() {
    }

    static ItemStack resolve(Level level, ItemStack stack, @Nullable RecipeHolder<WindChargingRecipe> effect, @Nullable RecipeHolder<WindChargingRecipe> remainder) {
        if (effect != null) {
            ItemStack result = effect.value().getResultItem(level.registryAccess());
            if (!result.isEmpty()) {
                return result;
            }
        }

        if (remainder != null) {
            return remainder.value().getResultItem(level.registryAccess());
        }

        FoodProperties food = stack.getItem().getFoodProperties(stack, null);
        if (food != null) {
            ItemStack container = food.usingConvertsTo().orElse(ItemStack.EMPTY);
            if (!container.isEmpty()) {
                return container;
            }
        }

        if (!stack.hasCraftingRemainingItem()) {
            return ItemStack.EMPTY;
        }

        return stack.getCraftingRemainingItem();
    }
}
