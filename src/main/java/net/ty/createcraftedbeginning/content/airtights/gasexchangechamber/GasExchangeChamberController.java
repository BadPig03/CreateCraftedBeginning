package net.ty.createcraftedbeginning.content.airtights.gasexchangechamber;

import com.simibubi.create.content.kinetics.belt.behaviour.BeltProcessingBehaviour.ProcessingResult;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberBlockProcessor.BlockPlan;
import net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberOperationState.OperationType;
import net.ty.createcraftedbeginning.gas.behaviour.SmartGasTankBehaviour;
import net.ty.createcraftedbeginning.registry.CCBSoundEvents;

import javax.annotation.ParametersAreNonnullByDefault;

import static net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberOperationState.OperationType.BASIN_RECIPE;
import static net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberOperationState.OperationType.NONE;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasExchangeChamberController {
    private final GasExchangeChamberBlockEntity chamber;
    private final GasExchangeChamberOperationState operation;
    private final GasExchangeChamberBeltProcessor beltProcessor;
    private final GasExchangeChamberBasinProcessor basinProcessor;
    private final GasExchangeChamberBlockProcessor blockProcessor;
    private final GasExchangeChamberVisualState visual;

    GasExchangeChamberController(GasExchangeChamberBlockEntity chamber, GasExchangeChamberOperationState operation, GasExchangeChamberBeltProcessor beltProcessor, GasExchangeChamberBasinProcessor basinProcessor, GasExchangeChamberBlockProcessor blockProcessor, GasExchangeChamberVisualState visual) {
        this.chamber = chamber;
        this.operation = operation;
        this.beltProcessor = beltProcessor;
        this.basinProcessor = basinProcessor;
        this.blockProcessor = blockProcessor;
        this.visual = visual;
    }

    void tick() {
        operation.capturePreviousProcessingTicks();
        Level level = chamber.getLevel();
        if (level == null) {
            return;
        }

        if (!level.isClientSide && !operation.isRunning() && operation.type == NONE && chamber.consumeTargetCheckScheduled()) {
            tryStartWorldOperation(level);
        }
        if (!operation.isRunning()) {
            return;
        }

        BlockPlan blockPlan = operation.getBlockPlan();
        if (!level.isClientSide && !operation.hasAttemptedExecution() && (!operation.isRecipeCurrent(level.getRecipeManager()) || blockPlan != null && !blockPlan.matchesTarget(level, chamber.getBlockPos()))) {
            OperationType cancelledOperationType = operation.type;
            chamber.clearOperationState();
            if (cancelledOperationType.usesWorldTarget()) {
                chamber.scheduleTargetCheck();
            }
            chamber.notifyUpdate();
            return;
        }

        operation.advanceProcessingTicks();
        if (!level.isClientSide && operation.type.usesWorldTarget() && !operation.hasAttemptedExecution() && operation.getProcessingTicks() <= GasExchangeChamberOperationState.RETURN_TICKS) {
            operation.markExecutionAttempted();
            executeWorldOperation(level);
        }
        if (operation.isRunning()) {
            return;
        }

        OperationType completedOperationType = operation.type;
        chamber.clearOperationState();
        if (!level.isClientSide && completedOperationType.usesWorldTarget()) {
            chamber.scheduleTargetCheck();
        }
        chamber.setChanged();
    }

    ProcessingResult onItemEntered(TransportedItemStack transported, TransportedItemStackHandlerBehaviour handler) {
        return beltProcessor.onItemEntered(transported, handler);
    }

    ProcessingResult onItemHeld(TransportedItemStack transported, TransportedItemStackHandlerBehaviour handler) {
        return beltProcessor.onItemHeld(transported, handler);
    }

    private void tryStartWorldOperation(Level level) {
        BlockPos target = chamber.getBlockPos().below(GasExchangeChamberBlockEntity.WORK_DISTANCE);
        if (!level.isLoaded(target)) {
            return;
        }

        BlockState input = level.getBlockState(target);
        if (input.hasBlockEntity()) {
            basinProcessor.tryStartOperation();
            return;
        }

        if (chamber.isExtracting()) {
            return;
        }

        blockProcessor.tryStartOperation(level, target, input);
    }

    private void executeWorldOperation(Level level) {
        int cloudColor = chamber.getGasInTank().getHint();
        boolean succeeded;
        SmartGasTankBehaviour tankBehaviour = chamber.getGasTankBehaviour();
        tankBehaviour.beginMutation();
        try {
            succeeded = operation.type == BASIN_RECIPE ? basinProcessor.executeCurrentState() : blockProcessor.executeCurrentState(level);
        }
        finally {
            tankBehaviour.endMutation();
        }

        if (!succeeded) {
            tankBehaviour.sendDataImmediately();
            return;
        }

        boolean extracting = operation.isExtracting();
        if (extracting) {
            cloudColor = chamber.getGasInTank().getHint();
        }
        visual.queueCloud(cloudColor, extracting);
        tankBehaviour.sendDataImmediately();
        CCBSoundEvents.INJECTING.playOnServer(level, chamber.getBlockPos(), 0.75f, 0.9f + 0.2f * level.random.nextFloat());
    }
}
