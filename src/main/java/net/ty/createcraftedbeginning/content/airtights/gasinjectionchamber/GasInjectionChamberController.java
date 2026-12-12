package net.ty.createcraftedbeginning.content.airtights.gasinjectionchamber;

import com.simibubi.create.content.kinetics.belt.behaviour.BeltProcessingBehaviour.ProcessingResult;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.content.airtights.gasinjectionchamber.GasInjectionChamberBlockProcessor.BlockPlan;
import net.ty.createcraftedbeginning.content.airtights.gasinjectionchamber.GasInjectionChamberOperationState.OperationType;
import net.ty.createcraftedbeginning.gas.behaviour.SmartGasTankBehaviour;
import net.ty.createcraftedbeginning.registry.CCBSoundEvents;

import javax.annotation.ParametersAreNonnullByDefault;

import static net.ty.createcraftedbeginning.content.airtights.gasinjectionchamber.GasInjectionChamberOperationState.OperationType.BASIN_RECIPE;
import static net.ty.createcraftedbeginning.content.airtights.gasinjectionchamber.GasInjectionChamberOperationState.OperationType.NONE;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasInjectionChamberController {
    private final GasInjectionChamberBlockEntity chamber;
    private final GasInjectionChamberOperationState operation;
    private final GasInjectionChamberBeltProcessor beltProcessor;
    private final GasInjectionChamberBasinProcessor basinProcessor;
    private final GasInjectionChamberBlockProcessor blockProcessor;
    private final GasInjectionChamberVisualState visual;

    GasInjectionChamberController(GasInjectionChamberBlockEntity chamber, GasInjectionChamberOperationState operation, GasInjectionChamberBeltProcessor beltProcessor, GasInjectionChamberBasinProcessor basinProcessor, GasInjectionChamberBlockProcessor blockProcessor, GasInjectionChamberVisualState visual) {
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
        if (!level.isClientSide && operation.type.usesWorldTarget() && !operation.hasAttemptedExecution() && operation.getProcessingTicks() <= GasInjectionChamberBlockEntity.INJECTION_EXECUTION_TICK) {
            operation.markExecutionAttempted();
            executeWorldInjection(level);
        }
        if (operation.getProcessingTicks() >= 0) {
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
        BlockPos target = chamber.getBlockPos().below(2);
        if (!level.isLoaded(target)) {
            return;
        }

        BlockState input = level.getBlockState(target);
        if (input.hasBlockEntity()) {
            basinProcessor.tryStartOperation();
            return;
        }

        blockProcessor.tryStartOperation(level, target, input);
    }

    private void executeWorldInjection(Level level) {
        int cloudColor = chamber.getGasInTank().getHint();
        boolean injectionSucceeded;
        SmartGasTankBehaviour tankBehaviour = chamber.getGasTankBehaviour();
        tankBehaviour.beginMutation();
        try {
            injectionSucceeded = operation.type == BASIN_RECIPE ? basinProcessor.executeCurrentState() : blockProcessor.executeCurrentState(level);
        }
        finally {
            tankBehaviour.endMutation();
        }

        if (!injectionSucceeded) {
            tankBehaviour.sendDataImmediately();
            return;
        }

        visual.queueCloud(cloudColor);
        tankBehaviour.sendDataImmediately();
        CCBSoundEvents.INJECTING.playOnServer(level, chamber.getBlockPos(), 0.75F, 0.9F + 0.2F * level.random.nextFloat());
    }
}
