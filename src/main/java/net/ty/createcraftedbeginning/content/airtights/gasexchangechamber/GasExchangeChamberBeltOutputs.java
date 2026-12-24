package net.ty.createcraftedbeginning.content.airtights.gasexchangechamber;

import com.simibubi.create.content.kinetics.fan.processing.FanProcessingType;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberOperationPlanner.BeltPlan;
import net.ty.createcraftedbeginning.content.andesite.filtermesh.FilterMeshItem;
import net.ty.createcraftedbeginning.content.andesite.filtermesh.FilterMeshSlot;
import net.ty.createcraftedbeginning.recipe.CCBRecipeTypes;
import net.ty.createcraftedbeginning.recipe.GasExchangeRecipe;
import net.ty.createcraftedbeginning.recipe.GasInjectionRecipe;
import net.ty.createcraftedbeginning.recipe.GasInjectionRecipeLookup.RecipeMatch;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Internal
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasExchangeChamberBeltOutputs {
    private final GasExchangeChamberBlockEntity chamber;
    private final FilterMeshSlot filter;

    @Internal
    public GasExchangeChamberBeltOutputs(GasExchangeChamberBlockEntity chamber, FilterMeshSlot filter) {
        this.chamber = chamber;
        this.filter = filter;
    }

    @Internal
    public Optional<List<ItemStack>> createResults(BeltPlan plan) {
        Level level = chamber.getLevel();
        if (level == null) {
            return Optional.empty();
        }

        List<ItemStack> resultStacks = new ArrayList<>();
        switch (plan.type()) {
            case ITEM_RECIPE -> {
                GasExchangeChamberRecipePlan gasPlan = plan.recipeGasPlan();
                if (gasPlan == null || gasPlan.batchSize() <= 0) {
                    return Optional.empty();
                }

                GasExchangeRecipe recipe = gasPlan.recipe();
                RecipeMatch match = plan.recipeMatch();
                if (match != null && match.sequencedAssembly() && SequencedAssemblyRecipe.getRecipe(level, new SingleRecipeInput(plan.input()), CCBRecipeTypes.GAS_INJECTION.getType(), GasInjectionRecipe.class, holder -> holder.value() == recipe).isEmpty()) {
                    return Optional.empty();
                }

                for (int resultIndex = 0; resultIndex < plan.batchSize(); resultIndex++) {
                    GasExchangeChamberItemOutputs.add(resultStacks, recipe.rollFirstResult(level));
                }
            }
            case FAN_PROCESSING -> {
                ResourceLocation fanProcessingTypeId = plan.fanProcessingTypeId();
                if (!isFanProcessingOperationStillValid(fanProcessingTypeId)) {
                    return Optional.empty();
                }

                Optional<FanProcessingType> processingType = FilterMeshItem.findFanProcessingType(fanProcessingTypeId);
                if (processingType.isEmpty()) {
                    return Optional.empty();
                }

                if (FilterMeshItem.isFilter(plan.input())) {
                    return Optional.of(List.of(FilterMeshItem.create(plan.input(), processingType.get())));
                }

                List<ItemStack> processedStacks = processingType.get().process(plan.input().copy(), level);
                if (processedStacks == null) {
                    return Optional.empty();
                }

                processedStacks.forEach(resultStack -> GasExchangeChamberItemOutputs.add(resultStacks, resultStack));
            }
            case CANISTER, CANISTER_EXTRACTION, BASIN_RECIPE, BLOCK_INJECTION, NONE -> {
                return Optional.of(resultStacks);
            }
        }

        return Optional.of(resultStacks);
    }

    private boolean isFanProcessingOperationStillValid(@Nullable ResourceLocation typeId) {
        return typeId != null && filter.getFanProcessingTypeId().filter(typeId::equals).isPresent();
    }
}
