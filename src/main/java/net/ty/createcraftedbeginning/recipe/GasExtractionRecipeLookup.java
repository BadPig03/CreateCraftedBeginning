package net.ty.createcraftedbeginning.recipe;

import com.google.common.util.concurrent.UncheckedExecutionException;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.recipe.trie.AbstractVariant;
import net.ty.createcraftedbeginning.recipe.trie.AbstractVariant.AbstractItem;
import net.ty.createcraftedbeginning.recipe.trie.AirtightRecipeTrie;
import net.ty.createcraftedbeginning.recipe.trie.AirtightRecipeTrieFinder;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Iterator;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.function.Function;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasExtractionRecipeLookup {
    private static final Object RECIPE_CACHE_KEY = new Object();

    private GasExtractionRecipeLookup() {
    }

    public static Optional<GasExtractionRecipe> findItem(Level level, ItemStack stack, Predicate<GasExtractionRecipe> canStart) {
        SingleRecipeInput input = new SingleRecipeInput(stack);
        Iterator<? extends Recipe<?>> candidates = candidates(level, Set.of(new AbstractItem(stack.getItem())));
        GasExtractionRecipe waiting = null;
        while (candidates.hasNext()) {
            if (!(candidates.next() instanceof GasExtractionRecipe recipe) || !recipe.canProcessOnBelt() || !recipe.matches(input, level)) {
                continue;
            }

            if (canStart.test(recipe)) {
                return Optional.of(recipe);
            }

            if (waiting != null) {
                continue;
            }

            waiting = recipe;
        }
        return Optional.ofNullable(waiting);
    }

    public static <T> Optional<T> findBasinResult(Level level, IItemHandler items, IFluidHandler fluids, Function<GasExtractionRecipe, Optional<T>> evaluate) {
        Iterator<? extends Recipe<?>> candidates = candidates(level, AirtightRecipeTrie.getVariants(items, fluids, null));
        while (candidates.hasNext()) {
            if (!(candidates.next() instanceof GasExtractionRecipe recipe) || !recipe.matchesBasinInput(items, fluids)) {
                continue;
            }

            Optional<T> result = evaluate.apply(recipe);
            if (result.isEmpty()) {
                continue;
            }

            return result;
        }

        return Optional.empty();
    }

    static void invalidateRecipeCaches() {
        AirtightRecipeTrieFinder.invalidateFailures(RECIPE_CACHE_KEY);
    }

    private static Iterator<? extends Recipe<?>> candidates(Level level, Set<AbstractVariant> variants) {
        if (!AirtightRecipeTrieFinder.hasFailed(RECIPE_CACHE_KEY, level)) {
            try {
                return AirtightRecipeTrieFinder.get(RECIPE_CACHE_KEY, level, holder -> holder.value() instanceof GasExtractionRecipe).lookup(variants).iterator();
            }
            catch (ExecutionException | UncheckedExecutionException exception) {
                if (AirtightRecipeTrieFinder.recordFailure(RECIPE_CACHE_KEY, level)) {
                    CCBAPI.LOGGER.error("Failed to build the gas extraction recipe trie; falling back to a linear recipe search until recipes are reloaded.", exception);
                }
            }
        }

        return RecipeCandidateCache.get(RECIPE_CACHE_KEY, level.getRecipeManager(), holder -> holder.value() instanceof GasExtractionRecipe).stream().map(RecipeHolder::value).iterator();
    }
}
