package net.ty.createcraftedbeginning.recipe;

import com.google.common.util.concurrent.UncheckedExecutionException;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import net.ty.createcraftedbeginning.recipe.gas.GasRecipeRequirement;
import net.ty.createcraftedbeginning.recipe.trie.AbstractVariant;
import net.ty.createcraftedbeginning.recipe.trie.AbstractVariant.AbstractFluid;
import net.ty.createcraftedbeginning.recipe.trie.AbstractVariant.AbstractGas;
import net.ty.createcraftedbeginning.recipe.trie.AbstractVariant.AbstractItem;
import net.ty.createcraftedbeginning.recipe.trie.AirtightRecipeTrie;
import net.ty.createcraftedbeginning.recipe.trie.AirtightRecipeTrieFinder;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasInjectionRecipeLookup {
    private static final Object RECIPE_CACHE_KEY = new Object();
    private final Level level;
    private final GasPressureCompartment gasSource;
    private final @Nullable Consumer<GasInjectionRecipe> onBlocked;

    public GasInjectionRecipeLookup(Level level, GasPressureCompartment gasSource) {
        this(level, gasSource, null);
    }

    public GasInjectionRecipeLookup(Level level, GasPressureCompartment gasSource, @Nullable Consumer<GasInjectionRecipe> onBlocked) {
        this.level = level;
        this.gasSource = gasSource;
        this.onBlocked = onBlocked;
    }

    public static void invalidateRecipeCaches() {
        AirtightRecipeTrieFinder.invalidateFailures(RECIPE_CACHE_KEY);
    }

    public Optional<RecipeMatch> findRecipeMatch(ItemStack itemStack) {
        GasStack gasStack = gasSource.getGasStack();
        if (itemStack.isEmpty() || gasStack.isEmpty()) {
            return Optional.empty();
        }

        SingleRecipeInput recipeInput = new SingleRecipeInput(itemStack);
        Optional<RecipeHolder<GasInjectionRecipe>> assemblyRecipeHolder = SequencedAssemblyRecipe.getRecipe(level, recipeInput, CCBRecipeTypes.GAS_INJECTION.getType(), GasInjectionRecipe.class, matchItemAndGas(recipeInput));
        if (assemblyRecipeHolder.isPresent()) {
            return Optional.of(new RecipeMatch(assemblyRecipeHolder.get().value(), true));
        }

        if (!AirtightRecipeTrieFinder.hasFailed(RECIPE_CACHE_KEY, level)) {
            try {
                return findItemInTrie(itemStack, recipeInput);
            }
            catch (ExecutionException | UncheckedExecutionException exception) {

                disableRecipeTrie(exception);
            }
        }
        return findItemLinear(recipeInput);
    }

    public Optional<RecipeMatch> findFluidRecipeMatch(IFluidHandler fluids) {
        GasStack gasStack = gasSource.getGasStack();
        if (gasStack.isEmpty() || fluids.getTanks() <= 0) {
            return Optional.empty();
        }

        if (!AirtightRecipeTrieFinder.hasFailed(RECIPE_CACHE_KEY, level)) {
            try {
                return findFluidInTrie(fluids);
            }
            catch (ExecutionException | UncheckedExecutionException exception) {

                disableRecipeTrie(exception);
            }
        }
        return findFluidLinear(fluids);
    }

    public Optional<RecipeMatch> findBasinRecipeMatch(IItemHandler items, IFluidHandler fluids) {
        return findBasinResult(items, fluids, recipe -> Optional.of(new RecipeMatch(recipe, false)));
    }

    public <T> Optional<T> findBasinResult(IItemHandler items, IFluidHandler fluids, Function<GasInjectionRecipe, Optional<T>> evaluate) {
        if (gasSource.getGasStack().isEmpty()) {
            return Optional.empty();
        }

        Iterator<? extends Recipe<?>> candidates = getBasinCandidates(items, fluids);
        while (candidates.hasNext()) {
            if (!(candidates.next() instanceof GasInjectionRecipe recipe) || !recipe.matchesBasinInput(items, fluids) || !matchesGas(recipe)) {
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

    public record RecipeMatch(GasInjectionRecipe recipe, boolean sequencedAssembly) {}

    private Optional<RecipeMatch> findItemInTrie(ItemStack itemStack, SingleRecipeInput input) throws ExecutionException {
        GasStack gasStack = gasSource.getGasStack();
        AirtightRecipeTrie<?> recipeTrie = getRecipeTrie();
        Set<AbstractVariant> lookupVariants = new HashSet<>();
        lookupVariants.add(new AbstractItem(itemStack.getItem()));
        lookupVariants.add(new AbstractGas(gasStack.getGasType()));
        for (Recipe<?> candidateRecipe : recipeTrie.lookup(lookupVariants)) {
            if (!(candidateRecipe instanceof GasInjectionRecipe injectionRecipe) || !injectionRecipe.canProcessOnBelt() || !injectionRecipe.matches(input, level) || !matchesGas(injectionRecipe)) {
                continue;
            }

            return Optional.of(new RecipeMatch(injectionRecipe, false));
        }

        return Optional.empty();
    }

    private Iterator<? extends Recipe<?>> getBasinCandidates(IItemHandler items, IFluidHandler fluids) {
        if (!AirtightRecipeTrieFinder.hasFailed(RECIPE_CACHE_KEY, level)) {
            try {
                return getRecipeTrie().lookup(AirtightRecipeTrie.getVariants(items, fluids, gasSource)).iterator();
            }
            catch (ExecutionException | UncheckedExecutionException exception) {
                disableRecipeTrie(exception);
            }
        }

        return RecipeCandidateCache.get(RECIPE_CACHE_KEY, level.getRecipeManager(), holder -> holder.value() instanceof GasInjectionRecipe).stream().map(RecipeHolder::value).iterator();
    }

    private Optional<RecipeMatch> findFluidInTrie(IFluidHandler fluids) throws ExecutionException {
        GasStack gasStack = gasSource.getGasStack();
        AirtightRecipeTrie<?> recipeTrie = getRecipeTrie();
        Set<AbstractVariant> lookupVariants = new HashSet<>();
        for (int tankIndex = 0; tankIndex < fluids.getTanks(); tankIndex++) {
            FluidStack fluidStack = fluids.getFluidInTank(tankIndex);
            if (fluidStack.isEmpty()) {
                continue;
            }

            lookupVariants.add(new AbstractFluid(fluidStack.getFluid()));
        }
        if (lookupVariants.isEmpty()) {
            return Optional.empty();
        }

        lookupVariants.add(new AbstractGas(gasStack.getGasType()));
        for (Recipe<?> candidateRecipe : recipeTrie.lookup(lookupVariants)) {
            if (!(candidateRecipe instanceof GasInjectionRecipe injectionRecipe) || !injectionRecipe.matchesFluid(fluids) || !matchesGas(injectionRecipe)) {
                continue;
            }

            return Optional.of(new RecipeMatch(injectionRecipe, false));
        }

        return Optional.empty();
    }

    private AirtightRecipeTrie<?> getRecipeTrie() throws ExecutionException {
        return AirtightRecipeTrieFinder.get(RECIPE_CACHE_KEY, level, recipeHolder -> recipeHolder.value() instanceof GasInjectionRecipe);
    }

    private Optional<RecipeMatch> findItemLinear(SingleRecipeInput input) {
        for (RecipeHolder<? extends Recipe<?>> recipeHolder : RecipeCandidateCache.get(RECIPE_CACHE_KEY, level.getRecipeManager(), holder -> holder.value() instanceof GasInjectionRecipe)) {
            if (!(recipeHolder.value() instanceof GasInjectionRecipe injectionRecipe) || !injectionRecipe.canProcessOnBelt() || !injectionRecipe.matches(input, level) || !matchesGas(injectionRecipe)) {
                continue;
            }

            return Optional.of(new RecipeMatch(injectionRecipe, false));
        }

        return Optional.empty();
    }

    private Optional<RecipeMatch> findFluidLinear(IFluidHandler fluids) {
        for (RecipeHolder<? extends Recipe<?>> recipeHolder : RecipeCandidateCache.get(RECIPE_CACHE_KEY, level.getRecipeManager(), holder -> holder.value() instanceof GasInjectionRecipe)) {
            if (!(recipeHolder.value() instanceof GasInjectionRecipe injectionRecipe) || !injectionRecipe.matchesFluid(fluids) || !matchesGas(injectionRecipe)) {
                continue;
            }

            return Optional.of(new RecipeMatch(injectionRecipe, false));
        }

        return Optional.empty();
    }

    private boolean matchesGas(GasInjectionRecipe recipe) {
        if (recipe.matchesGas(gasSource)) {
            return true;
        }

        if (onBlocked == null) {
            return false;
        }

        GasRecipeRequirement requirement = recipe.getGasRequirement();
        GasStack gas = gasSource.getGasStack();
        if (requirement.ingredient().test(gas) && (gas.getAmount() < requirement.amount() || !requirement.pressure().allowsPressure(gasSource.getPressurePa()))) {
            onBlocked.accept(recipe);
        }
        return false;
    }

    private void disableRecipeTrie(Exception exception) {
        if (!AirtightRecipeTrieFinder.recordFailure(RECIPE_CACHE_KEY, level)) {
            return;
        }

        CCBAPI.LOGGER.error("Failed to build the gas injection recipe trie; falling back to a linear recipe search until recipes are reloaded.", exception);
    }

    @Contract(pure = true)
    private Predicate<RecipeHolder<GasInjectionRecipe>> matchItemAndGas(SingleRecipeInput input) {
        return recipeHolder -> {
            GasInjectionRecipe recipe = recipeHolder.value();
            return recipe.canProcessOnBelt() && recipe.matches(input, level) && matchesGas(recipe);
        };
    }
}
