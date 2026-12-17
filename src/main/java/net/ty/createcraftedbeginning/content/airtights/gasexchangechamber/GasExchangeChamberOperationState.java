package net.ty.createcraftedbeginning.content.airtights.gasexchangechamber;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberBlockProcessor.BlockPlan;
import net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberOperationPlanner.BeltPlan;
import net.ty.createcraftedbeginning.recipe.CCBRecipeReloads;
import net.ty.createcraftedbeginning.recipe.CCBRecipeReloads.Generation;
import net.ty.createcraftedbeginning.recipe.GasExchangeRecipe;
import net.ty.createcraftedbeginning.recipe.GasExtractionRecipe;
import net.ty.createcraftedbeginning.recipe.GasInjectionRecipe;
import net.ty.createcraftedbeginning.recipe.GasInjectionRecipeLookup.RecipeMatch;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@Internal
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasExchangeChamberOperationState {
    @Internal
    public static final String COMPOUND_KEY_PROCESSING_TICKS = "ProcessingTicks";
    @Internal
    public static final int CYCLE_TICKS = 18;
    static final int IDLE_TICKS = 1;
    static final int NOZZLE_TICKS = 4;
    static final int TIP_TICKS = 2;
    static final int RETURN_TICKS = IDLE_TICKS + NOZZLE_TICKS + TIP_TICKS;
    @Internal
    public static final int EXECUTION_TICK = CYCLE_TICKS - RETURN_TICKS;
    static final String COMPOUND_KEY_PROCESSING_CYCLE = "ProcessingCycle";

    OperationType type = OperationType.NONE;
    private int processingTicks = -1;
    private int previousProcessingTicks = -1;
    private int processingCycle;
    private boolean executionAttempted;
    private @Nullable GasExchangeRecipe recipe;
    private @Nullable Generation recipeGeneration;
    private @Nullable BlockPlan blockPlan;
    private ItemStack assemblyInput = ItemStack.EMPTY;

    @Internal
    public void startProcessing(OperationType type, @Nullable GasExchangeRecipe recipe, RecipeManager recipeManager) {
        processingCycle++;
        this.type = type;
        this.recipe = recipe;
        assemblyInput = ItemStack.EMPTY;
        blockPlan = null;
        recipeGeneration = recipe == null ? null : CCBRecipeReloads.getGeneration(recipeManager);
        processingTicks = CYCLE_TICKS;
        previousProcessingTicks = processingTicks;
        executionAttempted = false;
    }

    void startBlockProcessing(BlockPlan plan, RecipeManager recipeManager) {
        startProcessing(OperationType.BLOCK_INJECTION, null, recipeManager);
        blockPlan = plan;
        recipeGeneration = CCBRecipeReloads.getGeneration(recipeManager);
    }

    @Nullable BlockPlan getBlockPlan() {
        return blockPlan;
    }

    void startBeltProcessing(BeltPlan plan, RecipeManager recipeManager) {
        RecipeMatch match = plan.recipeMatch();
        GasExchangeChamberRecipePlan gasPlan = plan.recipeGasPlan();
        startProcessing(plan.type(), gasPlan == null ? null : gasPlan.recipe(), recipeManager);
        if (match == null || !match.sequencedAssembly()) {
            return;
        }

        assemblyInput = plan.input().copyWithCount(1);
    }

    @Nullable RecipeMatch getBeltRecipeMatch(ItemStack currentInput) {
        if (!(recipe instanceof GasInjectionRecipe injection) || !assemblyInput.isEmpty() && !ItemStack.isSameItemSameComponents(assemblyInput, currentInput)) {
            return null;
        }

        return new RecipeMatch(injection, !assemblyInput.isEmpty());
    }

    int getProcessingTicks() {
        return processingTicks;
    }

    int getPreviousProcessingTicks() {
        return previousProcessingTicks;
    }

    int getProcessingCycle() {
        return processingCycle;
    }

    @Nullable GasExchangeRecipe getRecipe() {
        return recipe;
    }

    boolean isExtracting() {
        return type == OperationType.CANISTER_EXTRACTION || recipe instanceof GasExtractionRecipe;
    }

    boolean isRecipeCurrent(RecipeManager recipeManager) {
        return recipeGeneration == null || recipeGeneration == CCBRecipeReloads.getGeneration(recipeManager);
    }

    void loadProcessingState(int syncedTicks, int syncedCycle, boolean clientPacket) {
        boolean sameRunningCycle = processingTicks > 0 && syncedTicks > 0 && processingCycle == syncedCycle;
        if (clientPacket && sameRunningCycle) {
            return;
        }

        processingCycle = syncedCycle;
        processingTicks = syncedTicks;
        previousProcessingTicks = syncedTicks;
    }

    void capturePreviousProcessingTicks() {
        previousProcessingTicks = processingTicks;
    }

    void advanceProcessingTicks() {
        processingTicks--;
    }

    boolean isRunning() {
        return processingTicks > 0;
    }

    boolean hasAttemptedExecution() {
        return executionAttempted;
    }

    void markExecutionAttempted() {
        executionAttempted = true;
    }

    void clearTransientOperation() {
        type = OperationType.NONE;
        processingTicks = -1;
        previousProcessingTicks = -1;
        executionAttempted = false;
        recipe = null;
        recipeGeneration = null;
        blockPlan = null;
        assemblyInput = ItemStack.EMPTY;
    }

    @Internal
    public enum OperationType {
        NONE,
        ITEM_RECIPE,
        BASIN_RECIPE,
        BLOCK_INJECTION,
        CANISTER,
        CANISTER_EXTRACTION,
        FAN_PROCESSING;

        boolean usesWorldTarget() {
            return this == BASIN_RECIPE || this == BLOCK_INJECTION;
        }
    }
}
