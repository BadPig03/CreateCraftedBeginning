package net.ty.createcraftedbeginning.recipe;

import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.gas.GasStack;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirflowPrecipitationLookup {
    private static final int MAX_CACHED_GASES = 256;
    private static final Map<RecipeManager, Map<GasStack, List<PrecipitationBatch>>> CANDIDATE_CACHES = new WeakHashMap<>();

    private AirflowPrecipitationLookup() {
    }

    public static PrecipitationBatch findOutput(Level level, GasStack gasStack) {
        List<PrecipitationBatch> candidates = findCandidates(level, gasStack);
        if (candidates.isEmpty()) {
            return PrecipitationBatch.EMPTY;
        }

        return candidates.getFirst();
    }

    public static synchronized List<PrecipitationBatch> findCandidates(Level level, GasStack gasStack) {
        if (gasStack.isEmpty()) {
            return List.of();
        }

        RecipeManager manager = level.getRecipeManager();
        Map<GasStack, List<PrecipitationBatch>> cache = CANDIDATE_CACHES.computeIfAbsent(manager, ignored -> new LinkedHashMap<>(16, 0.75F, true));
        List<PrecipitationBatch> candidates = cache.computeIfAbsent(gasStack.copyWithAmount(1), gas -> {
            List<PrecipitationBatch> matches = new ArrayList<>();
            for (RecipeHolder<AirflowPrecipitationRecipe> holder : manager.<SingleRecipeInput, AirflowPrecipitationRecipe>getAllRecipesFor(CCBRecipeTypes.AIRFLOW_PRECIPITATION.getType()).stream().sorted(Comparator.comparing(RecipeHolder::id)).toList()) {
                AirflowPrecipitationRecipe recipe = holder.value();
                if (recipe.getGasRequirements().isEmpty() || !recipe.getGasRequirement().ingredient().test(gas)) {
                    continue;
                }

                matches.add(recipe.hasPrecipitate() ? new PrecipitationBatch(holder.id(), recipe.getGasRequirement().amount(), recipe.getProcessingDuration(), recipe.getRollableResults(), recipe.getFluidResults()) : PrecipitationBatch.EMPTY);
            }
            return List.copyOf(matches);
        });
        if (cache.size() > MAX_CACHED_GASES) {
            cache.remove(cache.keySet().iterator().next());
        }
        return candidates;
    }

    public static synchronized void invalidateCaches() {
        CANDIDATE_CACHES.clear();
    }

    public record PrecipitationBatch(ResourceLocation recipeId, long gasAmount, int ticks, List<ProcessingOutput> items, List<FluidStack> fluids) {
        private static final PrecipitationBatch EMPTY = new PrecipitationBatch(CCBAPI.asResource("empty"), 0, 0, List.of(), List.of());

        public PrecipitationBatch {
            items = List.copyOf(items);
            fluids = fluids.stream().map(FluidStack::copy).toList();
        }

        public PrecipitationBatch(ResourceLocation recipeId, long gasAmount, int ticks, ItemStack item, FluidStack fluid) {
            this(recipeId, gasAmount, ticks, item.isEmpty() ? List.of() : List.of(new ProcessingOutput(item, 1)), fluid.isEmpty() ? List.of() : List.of(fluid));
        }

        @Override
        public List<FluidStack> fluids() {
            return fluids.stream().map(FluidStack::copy).toList();
        }

        public ItemStack itemStack() {
            if (!hasItem()) {
                return ItemStack.EMPTY;
            }

            return items.getFirst().getStack();
        }

        public FluidStack fluidStack() {
            if (!hasFluid()) {
                return FluidStack.EMPTY;
            }

            return fluids.getFirst().copy();
        }

        public boolean hasItem() {
            return !items.isEmpty();
        }

        public boolean hasFluid() {
            return !fluids.isEmpty();
        }
    }
}
