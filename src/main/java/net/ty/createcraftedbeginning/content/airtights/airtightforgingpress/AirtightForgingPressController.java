package net.ty.createcraftedbeginning.content.airtights.airtightforgingpress;

import com.simibubi.create.content.kinetics.base.IRotate.SpeedLevel;
import com.simibubi.create.content.kinetics.crusher.AbstractCrushingRecipe;
import net.createmod.catnip.math.VecHelper;
import net.createmod.ponder.api.level.PonderLevel;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.recipe.CCBRecipeReloads;
import net.ty.createcraftedbeginning.recipe.CCBRecipeReloads.Generation;
import net.ty.createcraftedbeginning.recipe.ForgingPressRecipe;
import net.ty.createcraftedbeginning.registry.CCBSoundEvents;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Optional;

import static net.ty.createcraftedbeginning.content.airtights.airtightforgingpress.AirtightForgingPressBlockEntity.IMPACT_TICK;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AirtightForgingPressController {
    private static final int CYCLE_DURATION = IMPACT_TICK * 2;
    private static final float MIN_OPERATION_SPEED = 1;
    private static final float MAX_OPERATION_SPEED = 16;
    private static final float PRESS_HEAD_IDLE_OFFSET = -0.625f;
    private static final float PRESS_HEAD_TRAVEL = 0.8125f;

    private final AirtightForgingPressBlockEntity press;

    private boolean observedAutomaticPressingEnabled;
    private boolean observedAutomaticCrushingEnabled;
    private boolean observedAutomaticSmithingEnabled;
    private boolean contentsChanged = true;
    private boolean filterChanged;
    private boolean ponderProcessRequested;
    private boolean operating;
    private @Nullable ForgingPressRecipe currentRecipe;
    private @Nullable AirtightForgingPressPressingRecipe currentPressingRecipe;
    private @Nullable RecipeHolder<AbstractCrushingRecipe> currentCrushingRecipe;
    private @Nullable SmithingRecipe currentSmithingRecipe;
    private float operatingTicks;
    private float operationSpeed;
    private int operationCycle;
    private @Nullable Generation observedRecipeGeneration;
    private @Nullable Generation operationRecipeGeneration;

    AirtightForgingPressController(AirtightForgingPressBlockEntity press) {
        this.press = press;
        observedAutomaticPressingEnabled = CCBConfig.server().machines.airtightForgingPress.enableAutomaticPressingRecipes.get();
        observedAutomaticCrushingEnabled = CCBConfig.server().machines.airtightForgingPress.enableAutomaticCrushingRecipes.get();
        observedAutomaticSmithingEnabled = CCBConfig.server().machines.airtightForgingPress.enableAutomaticSmithingRecipes.get();
    }

    private static float sanitizeOperationSpeed(float speed) {
        if (!Float.isFinite(speed) || speed <= 0) {
            return 0;
        }

        return Mth.clamp(speed, MIN_OPERATION_SPEED, MAX_OPERATION_SPEED);
    }

    void tick() {
        Level level = press.getLevel();
        if (level == null) {
            return;
        }

        tickOperation();
        if (!contentsChanged) {
            return;
        }

        contentsChanged = false;
        press.scheduleUpdate();
    }

    void lazyTick() {
        Level level = press.getLevel();
        if (level == null || level.isClientSide) {
            return;
        }

        Generation recipeGeneration = CCBRecipeReloads.getGeneration(level.getRecipeManager());
        boolean automaticPressingEnabled = CCBConfig.server().machines.airtightForgingPress.enableAutomaticPressingRecipes.get();
        boolean automaticCrushingEnabled = CCBConfig.server().machines.airtightForgingPress.enableAutomaticCrushingRecipes.get();
        boolean automaticSmithingEnabled = CCBConfig.server().machines.airtightForgingPress.enableAutomaticSmithingRecipes.get();
        boolean configurationChanged = observedAutomaticPressingEnabled != automaticPressingEnabled || observedAutomaticCrushingEnabled != automaticCrushingEnabled || observedAutomaticSmithingEnabled != automaticSmithingEnabled;
        if (observedRecipeGeneration == recipeGeneration && !configurationChanged) {
            return;
        }

        observedRecipeGeneration = recipeGeneration;
        observedAutomaticPressingEnabled = automaticPressingEnabled;
        observedAutomaticCrushingEnabled = automaticCrushingEnabled;
        observedAutomaticSmithingEnabled = automaticSmithingEnabled;
        if (configurationChanged) {
            update(true);
            return;
        }

        press.scheduleUpdate();
    }

    boolean updateForgingPress() {
        Level level = press.getLevel();
        if (level == null) {
            return false;
        }

        boolean isPonderLevel = level instanceof PonderLevel;
        if (isPonderLevel && !ponderProcessRequested) {
            return true;
        }

        boolean isInactiveClient = level.isClientSide && !press.isVirtual();
        if (isInactiveClient || operating) {
            return true;
        }

        float kineticSpeed = getAvailableKineticOperationSpeed();
        if (kineticSpeed <= 0) {
            return true;
        }

        observedRecipeGeneration = CCBRecipeReloads.getGeneration(level.getRecipeManager());
        ponderProcessRequested = false;
        Optional<ForgingPressRecipe> forgingRecipe = AirtightForgingPressRecipeLookup.getMatchingRecipe(press);
        if (forgingRecipe.isPresent()) {
            currentRecipe = forgingRecipe.get();
            currentPressingRecipe = null;
            currentCrushingRecipe = null;
            currentSmithingRecipe = null;
            startOperation(level, kineticSpeed);
            return true;
        }

        if (CCBConfig.server().machines.airtightForgingPress.enableAutomaticPressingRecipes.get()) {
            Optional<AirtightForgingPressPressingRecipe> pressingRecipe = AirtightForgingPressRecipeLookup.getMatchingPressingRecipe(press);
            if (pressingRecipe.isPresent()) {
                currentRecipe = null;
                currentPressingRecipe = pressingRecipe.get();
                currentCrushingRecipe = null;
                currentSmithingRecipe = null;
                startOperation(level, kineticSpeed);
                return true;
            }
        }

        if (CCBConfig.server().machines.airtightForgingPress.enableAutomaticCrushingRecipes.get()) {
            Optional<RecipeHolder<AbstractCrushingRecipe>> crushingRecipe = AirtightForgingPressRecipeLookup.getMatchingCrushingRecipe(press);
            if (crushingRecipe.isPresent()) {
                currentRecipe = null;
                currentPressingRecipe = null;
                currentCrushingRecipe = crushingRecipe.get();
                currentSmithingRecipe = null;
                startOperation(level, kineticSpeed);
                return true;
            }
        }

        if (CCBConfig.server().machines.airtightForgingPress.enableAutomaticSmithingRecipes.get()) {
            Optional<RecipeHolder<SmithingRecipe>> smithingRecipe = AirtightForgingPressRecipeLookup.getMatchingSmithingRecipe(press);
            if (smithingRecipe.isPresent()) {
                currentRecipe = null;
                currentPressingRecipe = null;
                currentCrushingRecipe = null;
                currentSmithingRecipe = smithingRecipe.get().value();
                startOperation(level, kineticSpeed);
                return true;
            }
        }

        clearRecipes();
        return true;
    }

    boolean isOperating() {
        return operating;
    }

    void startProcessInPonderLevel() {
        update(false);
        ponderProcessRequested = true;
        updateForgingPress();
    }

    void notifyContentsChanged() {
        contentsChanged = true;
    }

    void notifyFilterChanged() {
        filterChanged = true;
        contentsChanged = true;
    }

    float getPressHeadDistance(float partialTicks) {
        if (!operating) {
            return PRESS_HEAD_IDLE_OFFSET;
        }

        float cycleTicks = Mth.clamp(operatingTicks + partialTicks * operationSpeed, 0.0f, CYCLE_DURATION);
        float distance;
        if (cycleTicks < IMPACT_TICK) {
            float progress = cycleTicks / IMPACT_TICK;
            distance = Mth.square(progress) * progress;
        }
        else {
            distance = Mth.clamp((CYCLE_DURATION - cycleTicks) / CYCLE_DURATION * 3, 0.0f, 1.0f);
        }
        return PRESS_HEAD_IDLE_OFFSET + distance * PRESS_HEAD_TRAVEL;
    }

    float getOperatingTicks() {
        return operatingTicks;
    }

    float getOperationSpeed() {
        return operationSpeed;
    }

    int getOperationCycle() {
        return operationCycle;
    }

    void loadOperationState(boolean operating, float operatingTicks, float operationSpeed, int operationCycle, boolean clientPacket) {
        if (!clientPacket) {
            resetTransientOperation();
            return;
        }

        boolean sameRunningCycle = this.operating && operating && this.operationCycle == operationCycle;
        if (sameRunningCycle) {
            return;
        }

        this.operating = operating;
        this.operatingTicks = operatingTicks;
        this.operationSpeed = sanitizeOperationSpeed(operationSpeed);
        this.operationCycle = operationCycle;
    }

    private void tickOperation() {
        if (filterChanged) {
            filterChanged = false;
            update(true);
            return;
        }

        if (!operating) {
            return;
        }

        if (operatingTicks >= CYCLE_DURATION) {
            update(true);
            return;
        }

        Level level = press.getLevel();
        if (level != null && !level.isClientSide && operatingTicks < IMPACT_TICK && operationRecipeGeneration != CCBRecipeReloads.getGeneration(level.getRecipeManager())) {
            update(true);
            return;
        }

        float operationSpeed = this.operationSpeed;

        if (currentRecipe == null && currentPressingRecipe != null && !CCBConfig.server().machines.airtightForgingPress.enableAutomaticPressingRecipes.get()) {
            update(false);
            return;
        }

        if (currentRecipe == null && currentCrushingRecipe != null && !CCBConfig.server().machines.airtightForgingPress.enableAutomaticCrushingRecipes.get()) {
            update(false);
            return;
        }

        if (currentRecipe == null && currentSmithingRecipe != null && !CCBConfig.server().machines.airtightForgingPress.enableAutomaticSmithingRecipes.get()) {
            update(false);
            return;
        }

        float previousOperatingTicks = operatingTicks;
        operatingTicks = Mth.clamp(operatingTicks + operationSpeed, 0.0f, CYCLE_DURATION);
        if (level == null || level.isClientSide) {
            return;
        }

        boolean wasAlreadyProcessing = previousOperatingTicks >= IMPACT_TICK;
        boolean hasNotReachedProcessing = operatingTicks < IMPACT_TICK;
        boolean hasNoRecipe = currentRecipe == null && currentPressingRecipe == null && currentCrushingRecipe == null && currentSmithingRecipe == null;
        if (wasAlreadyProcessing || hasNotReachedProcessing || hasNoRecipe) {
            return;
        }

        ItemStack particleStack = press.getInputInventory().getStackInSlot(0).copy();
        boolean craftSucceeded;
        if (currentRecipe != null) {
            if (particleStack.isEmpty()) {
                particleStack = currentRecipe.getResultItem(level.registryAccess()).copy();
            }
            craftSucceeded = AirtightForgingPressCrafting.applyRecipe(press, currentRecipe);
        }
        else if (currentPressingRecipe != null) {
            craftSucceeded = AirtightForgingPressCrafting.applyPressingRecipe(press, currentPressingRecipe);
        }
        else if (currentCrushingRecipe != null) {
            craftSucceeded = AirtightForgingPressCrushing.prepare(press, currentCrushingRecipe).map(plan -> press.commitCraft(plan.consumption(), plan.output())).orElse(false);
        }
        else {
            SmithingRecipe smithingRecipe = currentSmithingRecipe;
            if (smithingRecipe == null) {
                return;
            }

            particleStack = AirtightForgingPressCrafting.commitSmithingRecipe(press, smithingRecipe);
            craftSucceeded = !particleStack.isEmpty();
        }
        if (!craftSucceeded) {
            return;
        }

        press.getFluidTankBehaviour().sendDataImmediately();
        press.getGasTankBehaviour().sendDataImmediately();
        CCBSoundEvents.FORGING_PRESS_PRESSED.playOnServer(level, press.getBlockPos());
        spawnParticles(particleStack);
        contentsChanged = true;
        press.sendData();
    }

    private float getAvailableKineticOperationSpeed() {
        Level level = press.getLevel();
        if (level instanceof PonderLevel) {
            return 1;
        }

        float absoluteSpeed = Mth.abs(press.getCore().getStructureManager().getRealSpeed());
        float minimumSpeed = SpeedLevel.FAST.getSpeedValue();
        if (absoluteSpeed < minimumSpeed) {
            return 0;
        }

        return Mth.clamp(absoluteSpeed / minimumSpeed, MIN_OPERATION_SPEED, MAX_OPERATION_SPEED);
    }

    private void startOperation(Level level, float kineticSpeed) {
        operationRecipeGeneration = CCBRecipeReloads.getGeneration(level.getRecipeManager());
        operationSpeed = kineticSpeed;
        operationCycle++;
        operating = true;
        operatingTicks = 0;
        press.sendData();
    }

    private void update(boolean scheduleUpdate) {
        resetTransientOperation();
        press.sendData();
        Level level = press.getLevel();
        if (!scheduleUpdate || level == null || level.isClientSide && !press.isVirtual()) {
            return;
        }

        press.scheduleUpdate();
    }

    private void resetTransientOperation() {
        operating = false;
        operatingTicks = 0;
        operationSpeed = 0;
        operationRecipeGeneration = null;
        clearRecipes();
    }

    private void clearRecipes() {
        currentRecipe = null;
        currentPressingRecipe = null;
        currentCrushingRecipe = null;
        currentSmithingRecipe = null;
    }

    private void spawnParticles(ItemStack particleStack) {
        Level level = press.getLevel();
        if (!(level instanceof ServerLevel serverLevel) || press.isVirtual() || particleStack.isEmpty()) {
            return;
        }

        Vec3 particlePosition = VecHelper.getCenterOf(press.getBlockPos()).add(0, -0.625, 0);
        serverLevel.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, particleStack), particlePosition.x, particlePosition.y, particlePosition.z, 16, 0.15, 0.05, 0.15, 0.08);
    }
}
