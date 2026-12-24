package net.ty.createcraftedbeginning.content.airtights.gasexchangechamber;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberBlockProcessor.BlockPlan;
import net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberOperationPlanner.BeltPlan;
import net.ty.createcraftedbeginning.recipe.CCBRecipeReloads;
import net.ty.createcraftedbeginning.recipe.CCBRecipeReloads.Generation;
import net.ty.createcraftedbeginning.recipe.GasExchangeRecipe;
import net.ty.createcraftedbeginning.recipe.GasExtractionRecipe;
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
    static final String COMPOUND_KEY_PROCESSING_CYCLE = "ProcessingCycle";
    static final int IDLE_TICKS = 1;
    static final int NOZZLE_TICKS = 4;
    static final int TIP_TICKS = 2;
    @Internal
    public static final int TRAVEL_TICKS = IDLE_TICKS + NOZZLE_TICKS + TIP_TICKS;
    static final int EXCHANGE_TICKS = 4;
    static final int HOLD_TICKS = 20;
    @Internal
    public static final int SETTLEMENT_TICKS = HOLD_TICKS + TRAVEL_TICKS;
    @Internal
    public static final int EXECUTION_TICK = TRAVEL_TICKS + EXCHANGE_TICKS;
    @Internal
    public static final int CYCLE_TICKS = EXECUTION_TICK + SETTLEMENT_TICKS;

    @Internal
    public static final long FAST_FAN_PRESSURE_PA = GasPressure.pascals(10);
    @Internal
    public static final int FAST_FAN_TICKS = 5;
    private static final int NORMAL_FAN_TICKS = 18;

    OperationType type = OperationType.NONE;
    private int processingTicks;
    private int previousExtension;
    private int extension;
    private int processingCycle;
    private @Nullable GasExchangeRecipe recipe;
    private @Nullable Generation recipeGeneration;
    private @Nullable BlockPlan blockPlan;
    private ItemStack beltInput = ItemStack.EMPTY;
    private @Nullable RecipeMatch beltRecipeMatch;

    static int fanProcessingTicks(GasPressureCompartment tank, long atmospherePa) {
        if (tank.getStoredAmount() == 0) {
            return 0;
        }

        long pressurePa = tank.getPressurePa();
        if (pressurePa >= FAST_FAN_PRESSURE_PA) {
            return FAST_FAN_TICKS;
        }

        if (pressurePa < atmospherePa) {
            return 0;
        }

        return NORMAL_FAN_TICKS;
    }

    @Internal
    public void startProcessing(OperationType type, @Nullable GasExchangeRecipe recipe, RecipeManager recipeManager) {
        beginBatch(type, recipe, recipeManager, EXCHANGE_TICKS);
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
        boolean firstTickAfterSettlement = processingTicks == SETTLEMENT_TICKS - 1;
        GasExchangeChamberRecipePlan gasPlan = plan.recipeGasPlan();
        beginBatch(plan.type(), gasPlan == null ? null : gasPlan.recipe(), recipeManager, plan.workTicks());
        if (firstTickAfterSettlement) {
            tickNozzle();
        }
        beltInput = plan.input();
        beltRecipeMatch = plan.recipeMatch();
    }

    boolean matchesBeltInput(ItemStack currentInput) {
        if (type == OperationType.FAN_PROCESSING) {
            return ItemStack.matches(beltInput, currentInput);
        }

        return ItemStack.isSameItemSameComponents(beltInput, currentInput);
    }

    @Nullable RecipeMatch getBeltRecipeMatch() {
        return beltRecipeMatch;
    }

    int getProcessingTicks() {
        return processingTicks;
    }

    float renderedExtension(float partialTicks) {
        return Mth.lerp(partialTicks, previousExtension, extension);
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

    int getExtension() {
        return extension;
    }

    void loadProcessingState(int syncedTicks, int syncedCycle, int syncedExtension, boolean clientPacket) {
        if (clientPacket && processingTicks > 0 && processingCycle == syncedCycle && syncedTicks > 0) {
            return;
        }

        if (!clientPacket || processingTicks == 0 && extension == 0) {
            extension = syncedExtension;
            previousExtension = extension;
        }
        processingCycle = syncedCycle;
        processingTicks = syncedTicks;
    }

    void tickNozzle() {
        previousExtension = extension;
        if (processingTicks > 0) {
            processingTicks--;
        }
        int target = Math.min(processingTicks, TRAVEL_TICKS);
        extension = Mth.clamp(target, extension - 1, extension + 1);
    }

    boolean isRunning() {
        return type != OperationType.NONE;
    }

    boolean isReturning() {
        return processingTicks > 0 && processingTicks <= TRAVEL_TICKS;
    }

    boolean isReady() {
        return processingTicks == SETTLEMENT_TICKS;
    }

    void retract() {
        processingCycle++;
        processingTicks = extension;
    }

    void finishBatch() {
        type = OperationType.NONE;
        recipe = null;
        recipeGeneration = null;
        blockPlan = null;
        beltInput = ItemStack.EMPTY;
        beltRecipeMatch = null;
    }

    void clearTransientOperation() {
        finishBatch();
        previousExtension = 0;
        extension = 0;
        processingTicks = 0;
    }

    private void beginBatch(OperationType type, @Nullable GasExchangeRecipe recipe, RecipeManager recipeManager, int workTicks) {
        processingCycle++;
        this.type = type;
        this.recipe = recipe;
        blockPlan = null;
        recipeGeneration = recipe == null ? null : CCBRecipeReloads.getGeneration(recipeManager);
        processingTicks = TRAVEL_TICKS - extension + workTicks + SETTLEMENT_TICKS;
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
