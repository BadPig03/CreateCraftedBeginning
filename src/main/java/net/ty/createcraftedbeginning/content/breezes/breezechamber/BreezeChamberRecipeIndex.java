package net.ty.createcraftedbeginning.content.breezes.breezechamber;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.recipe.CCBRecipeTypes;
import net.ty.createcraftedbeginning.recipe.DissipationRecipe;
import net.ty.createcraftedbeginning.recipe.EnergizationRecipe;
import net.ty.createcraftedbeginning.recipe.gas.GasAwareRecipe;
import net.ty.createcraftedbeginning.recipe.gas.GasRecipeRequirement;
import net.ty.createcraftedbeginning.recipe.gas.ingredient.DataComponentGasIngredient;
import net.ty.createcraftedbeginning.recipe.gas.ingredient.GasIngredient;
import net.ty.createcraftedbeginning.recipe.gas.ingredient.SingleGasIngredient;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Supplier;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class BreezeChamberRecipeIndex {
    private static final Map<RecipeManager, Index> INDICES = new WeakHashMap<>();

    private BreezeChamberRecipeIndex() {
    }

    public static void rebuild(RecipeManager recipeManager) {
        Index index = Index.create(recipeManager);
        synchronized (INDICES) {
            INDICES.put(recipeManager, index);
        }
    }

    public static boolean isIndexed(RecipeManager recipeManager) {
        synchronized (INDICES) {
            return INDICES.containsKey(recipeManager);
        }
    }

    static List<GasConversion> findEnergizationCandidates(RecipeManager recipeManager, GasStack inputStack) {
        return getOrBuild(recipeManager).findEnergizationCandidates(inputStack);
    }

    static List<GasConversion> findDissipationCandidates(RecipeManager recipeManager, GasStack inputStack) {
        return getOrBuild(recipeManager).findDissipationCandidates(inputStack);
    }

    private static Index getOrBuild(RecipeManager recipeManager) {
        synchronized (INDICES) {
            return INDICES.computeIfAbsent(recipeManager, Index::create);
        }
    }

    record GasConversion(GasRecipeRequirement input, GasStack output) {
        GasConversion {
            output = output.copy();
        }

        @Override
        public GasStack output() {
            return output.copy();
        }

        boolean matches(GasStack inputStack) {
            return input.ingredient().test(inputStack);
        }

        int specificity(GasStack inputStack) {
            GasIngredient ingredient = input.ingredient();
            if (!ingredient.test(inputStack)) {
                return 0;
            }

            if (ingredient instanceof DataComponentGasIngredient) {
                return 3;
            }

            if (ingredient instanceof SingleGasIngredient) {
                return 2;
            }

            return 1;
        }
    }

    private record IndexedConversion(String recipeId, GasConversion conversion) {}

    private record Index(ConversionLookup energization, ConversionLookup dissipation) {
        private static Index create(RecipeManager recipeManager) {
            ConversionLookup energization = new ConversionLookup();
            for (RecipeHolder<?> holder : recipeManager.getAllRecipesFor(CCBRecipeTypes.ENERGIZATION.getType())) {
                if (!(holder.value() instanceof EnergizationRecipe recipe)) {
                    continue;
                }

                energization.addRecipe(CCBRecipeTypes.ENERGIZATION, holder.id(), recipe, recipe::getGasResult);
            }

            ConversionLookup dissipation = new ConversionLookup();
            for (RecipeHolder<?> holder : recipeManager.getAllRecipesFor(CCBRecipeTypes.DISSIPATION.getType())) {
                if (!(holder.value() instanceof DissipationRecipe recipe)) {
                    continue;
                }

                dissipation.addRecipe(CCBRecipeTypes.DISSIPATION, holder.id(), recipe, recipe::getGasResult);
            }

            energization.freeze();
            dissipation.freeze();
            return new Index(energization, dissipation);
        }

        private List<GasConversion> findEnergizationCandidates(GasStack input) {
            return energization.findCandidates(input);
        }

        private List<GasConversion> findDissipationCandidates(GasStack input) {
            return dissipation.findCandidates(input);
        }
    }

    private static final class ConversionLookup {
        private Map<Gas, List<IndexedConversion>> byGas = new IdentityHashMap<>();
        private List<IndexedConversion> fallback = new ArrayList<>();

        private static void collectMatches(List<IndexedConversion> candidates, GasStack inputStack, Set<IndexedConversion> seen, List<IndexedConversion> matches) {
            for (IndexedConversion indexedConversion : candidates) {
                if (!seen.add(indexedConversion) || !indexedConversion.conversion().matches(inputStack)) {
                    continue;
                }

                matches.add(indexedConversion);
            }
        }

        private void addRecipe(CCBRecipeTypes recipeType, ResourceLocation recipeId, GasAwareRecipe recipe, Supplier<GasStack> gasResult) {
            Set<Gas> indexedGases = Collections.newSetFromMap(new IdentityHashMap<>());
            GasConversion conversion;
            boolean needsFallback;
            try {
                GasRecipeRequirement input = recipe.getGasRequirements().getFirst();
                GasStack output = gasResult.get();
                if (output.isEmpty()) {
                    CCBAPI.LOGGER.warn("Ignoring breeze chamber recipe '{}': gas output is empty.", recipeId);
                    return;
                }

                conversion = new GasConversion(input, output);
                for (GasStack candidateStack : input.getGases()) {
                    if (candidateStack.isEmpty()) {
                        continue;
                    }

                    indexedGases.add(candidateStack.getGasType());
                }
                needsFallback = indexedGases.isEmpty() || !input.ingredient().isSimple();
            }
            catch (RuntimeException exception) {
                CCBAPI.LOGGER.error("Failed to index breeze chamber {} recipe '{}'.", recipeType.getId().getPath(), recipeId, exception);
                return;
            }

            IndexedConversion indexedConversion = new IndexedConversion(recipeId.toString(), conversion);
            for (Gas gas : indexedGases) {
                byGas.computeIfAbsent(gas, ignored -> new ArrayList<>()).add(indexedConversion);
            }
            if (!needsFallback) {
                return;
            }

            fallback.add(indexedConversion);
        }

        private void freeze() {
            byGas.replaceAll((gas, conversions) -> List.copyOf(conversions));
            byGas = Collections.unmodifiableMap(byGas);
            fallback = List.copyOf(fallback);
        }

        private List<GasConversion> findCandidates(GasStack inputStack) {
            if (inputStack.isEmpty()) {
                return List.of();
            }

            List<IndexedConversion> matches = new ArrayList<>();
            Set<IndexedConversion> seen = Collections.newSetFromMap(new IdentityHashMap<>());
            List<IndexedConversion> indexedCandidates = byGas.get(inputStack.getGasType());
            if (indexedCandidates != null) {
                collectMatches(indexedCandidates, inputStack, seen, matches);
            }
            collectMatches(fallback, inputStack, seen, matches);
            matches.sort(Comparator.comparingInt((IndexedConversion indexedConversion) -> indexedConversion.conversion().specificity(inputStack)).reversed().thenComparingLong(indexedConversion -> indexedConversion.conversion().input().amount()).thenComparing(IndexedConversion::recipeId));
            return matches.stream().map(IndexedConversion::conversion).toList();
        }
    }
}
