package net.ty.createcraftedbeginning.content.airtights.gasexchangechamber;

import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.kinetics.fan.processing.FanProcessingType;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.api.canister.CanisterCapabilities;
import net.ty.createcraftedbeginning.api.canister.GasCanisterContainer;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberOperationState.OperationType;
import net.ty.createcraftedbeginning.content.andesite.filtermesh.FilterMeshItem;
import net.ty.createcraftedbeginning.content.andesite.filtermesh.FilterMeshSlot;
import net.ty.createcraftedbeginning.gas.atmosphere.AtmosphereStateResolver;
import net.ty.createcraftedbeginning.recipe.GasExtractionRecipe;
import net.ty.createcraftedbeginning.recipe.GasExtractionRecipeLookup;
import net.ty.createcraftedbeginning.recipe.GasInjectionRecipe;
import net.ty.createcraftedbeginning.recipe.GasInjectionRecipeLookup;
import net.ty.createcraftedbeginning.recipe.GasInjectionRecipeLookup.RecipeMatch;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Optional;

import static net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberOperationState.EXCHANGE_TICKS;
import static net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberOperationState.OperationType.CANISTER;
import static net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberOperationState.OperationType.CANISTER_EXTRACTION;
import static net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberOperationState.OperationType.FAN_PROCESSING;
import static net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberOperationState.OperationType.ITEM_RECIPE;

@Internal
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasExchangeChamberOperationPlanner {
    private final GasExchangeChamberBlockEntity chamber;
    private final FilterMeshSlot filter;

    @Internal
    public GasExchangeChamberOperationPlanner(GasExchangeChamberBlockEntity chamber, FilterMeshSlot filter) {
        this.chamber = chamber;
        this.filter = filter;
    }

    @Internal
    public Optional<BeltPlan> createRecipePlan(ItemStack itemStack, @Nullable RecipeMatch match) {
        if (match == null) {
            return Optional.empty();
        }

        GasStack tankGas = chamber.getGasInTank();
        return Optional.ofNullable(createRecipePlan(itemStack, tankGas, match));
    }

    @Internal
    public Optional<BeltPlan> createPlan(ItemStack itemStack) {
        return createPlan(itemStack, null);
    }

    Optional<BeltPlan> createPlan(ItemStack itemStack, @Nullable GasExchangeChamberWait wait) {
        Level level = chamber.getLevel();
        if (level == null || itemStack.isEmpty()) {
            return Optional.empty();
        }

        if (filter.hasInstalledFilter()) {
            return createFanProcessingPlan(itemStack, level);
        }

        if (chamber.isExtracting()) {
            return createExtractionPlan(level, itemStack, wait);
        }

        GasStack tankGas = chamber.getGasInTank();
        if (tankGas.isEmpty()) {
            return Optional.empty();
        }

        BeltPlan canisterPlan = createCanisterPlan(itemStack, tankGas);
        if (canisterPlan != null) {
            return Optional.of(canisterPlan);
        }

        GasPressureCompartment tank = chamber.getGasTank();
        GasInjectionRecipeLookup lookup = new GasInjectionRecipeLookup(level, tank, recipe -> {
            if (wait == null) {
                return;
            }

            wait.blockInjection(recipe.getGasRequirement(), tank.getPressurePa());
        });
        return lookup.findRecipeMatch(itemStack).map(match -> createRecipePlan(itemStack, tankGas, match));
    }

    boolean wasProcessedByInstalledFilter(TransportedItemStack transported) {
        return transported.processedBy != null && transported.processingTime == -1 && filter.getFanProcessingTypeId().flatMap(FilterMeshItem::findFanProcessingType).filter(type -> type == transported.processedBy).isPresent();
    }

    Optional<BeltPlan> createExtractionRecipePlan(ItemStack itemStack, GasExtractionRecipe recipe, long atmospherePa) {
        Level level = chamber.getLevel();
        if (level == null || itemStack.isEmpty() || !recipe.canProcessOnBelt() || !recipe.matches(new SingleRecipeInput(itemStack), level)) {
            return Optional.empty();
        }

        int desiredCount = Math.min(itemStack.getCount(), itemStack.getMaxStackSize());
        return GasExchangeChamberRecipePlan.plan(recipe, chamber.getGasTank(), desiredCount, atmospherePa).map(plan -> new BeltPlan(ITEM_RECIPE, itemStack.copyWithCount(plan.batchSize()), recipe.getPrimaryGasResult().copy(), EXCHANGE_TICKS, plan, null, null));
    }

    private Optional<BeltPlan> createExtractionPlan(Level level, ItemStack itemStack, @Nullable GasExchangeChamberWait wait) {
        GasPressureCompartment tank = chamber.getGasTank();
        ItemStack single = itemStack.copyWithCount(1);
        GasCanisterContainer canister = single.getCapability(CanisterCapabilities.ITEM);
        if (canister != null && canister.getTanks() == 1) {
            GasStack gas = canister.getGasInTank(0);
            long amount = GasExchangeChamberCanisterTransfer.extract(tank, canister, gas, gas.getAmount(), GasAction.SIMULATE);
            if (amount > 0) {
                return Optional.of(new BeltPlan(CANISTER_EXTRACTION, single, gas.copyWithAmount(amount), EXCHANGE_TICKS, null, null, null));
            }
        }

        long atmospherePa = AtmosphereStateResolver.resolvePressurePa(level, chamber.getBlockPos());
        return GasExtractionRecipeLookup.findItem(level, itemStack, recipe -> {
            if (GasExchangeChamberRecipePlan.extractionCount(recipe, tank, 1, atmospherePa) > 0) {
                return true;
            }

            if (wait != null && GasExchangeChamberRecipePlan.isExtractionGasCompatible(tank.getGasStack(), recipe.getPrimaryGasResult())) {
                wait.blockExtraction();
            }
            return false;
        }).flatMap(recipe -> createExtractionRecipePlan(itemStack, recipe, atmospherePa));
    }

    private @Nullable BeltPlan createCanisterPlan(ItemStack itemStack, GasStack tankGas) {
        ItemStack single = itemStack.copyWithCount(1);
        GasCanisterContainer canisterContents = single.getCapability(CanisterCapabilities.ITEM);
        if (canisterContents == null) {
            return null;
        }

        long injectableAmount = GasExchangeChamberCanisterTransfer.getTransferableAmount(chamber.getGasTank(), canisterContents, tankGas, tankGas.getAmount());
        if (injectableAmount <= 0) {
            return null;
        }

        return new BeltPlan(CANISTER, single, tankGas.copyWithAmount(injectableAmount), EXCHANGE_TICKS, null, null, null);
    }

    private @Nullable BeltPlan createRecipePlan(ItemStack itemStack, GasStack tankGas, RecipeMatch match) {
        Level level = chamber.getLevel();
        GasInjectionRecipe recipe = match.recipe();
        if (level == null || itemStack.isEmpty() || tankGas.isEmpty() || !recipe.canProcessOnBelt() || !recipe.matches(new SingleRecipeInput(itemStack), level)) {
            return null;
        }

        int desiredCount = Math.min(itemStack.getCount(), itemStack.getMaxStackSize());
        return GasExchangeChamberRecipePlan.plan(recipe, chamber.getGasTank(), desiredCount, 0).map(plan -> new BeltPlan(ITEM_RECIPE, itemStack.copyWithCount(plan.batchSize()), tankGas.copy(), EXCHANGE_TICKS, plan, match, null)).orElse(null);
    }

    private Optional<BeltPlan> createFanProcessingPlan(ItemStack input, Level level) {
        Optional<ResourceLocation> id = filter.getFanProcessingTypeId();
        Optional<FanProcessingType> type = id.flatMap(FilterMeshItem::findFanProcessingType);
        if (type.isEmpty() || !FilterMeshItem.isFilter(input) && !type.get().canProcess(input, level)) {
            return Optional.empty();
        }

        int workTicks = chamber.getFanProcessingTicks();
        return Optional.of(new BeltPlan(FAN_PROCESSING, input.copy(), GasStack.EMPTY, workTicks, null, null, id.get()));
    }

    @Internal
    public record BeltPlan(OperationType type, ItemStack input, GasStack gas, int workTicks, @Nullable GasExchangeChamberRecipePlan recipeGasPlan, @Nullable RecipeMatch recipeMatch, @Nullable ResourceLocation fanProcessingTypeId) {
        int batchSize() {
            return input.getCount();
        }

        boolean canStart() {
            return workTicks > 0 && (recipeGasPlan == null || recipeGasPlan.canExecute());
        }
    }
}
