package net.ty.createcraftedbeginning.content.airtights.gasexchangechamber;

import com.simibubi.create.content.kinetics.belt.behaviour.BeltProcessingBehaviour.ProcessingResult;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberBlockProcessor.BlockPlan;
import net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberWait.PressureWarning;
import net.ty.createcraftedbeginning.registry.CCBSoundEvents;

import javax.annotation.ParametersAreNonnullByDefault;

import static net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberOperationState.OperationType.BASIN_RECIPE;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasExchangeChamberController {
    private final GasExchangeChamberBlockEntity chamber;
    private final GasExchangeChamberOperationState operation;
    private final GasExchangeChamberBeltProcessor beltProcessor;
    private final GasExchangeChamberBasinProcessor basinProcessor;
    private final GasExchangeChamberBlockProcessor blockProcessor;
    private final GasExchangeChamberVisualState visual;
    private final GasExchangeChamberWait worldWait = new GasExchangeChamberWait();

    GasExchangeChamberController(GasExchangeChamberBlockEntity chamber, GasExchangeChamberOperationState operation, GasExchangeChamberBeltProcessor beltProcessor, GasExchangeChamberBasinProcessor basinProcessor, GasExchangeChamberBlockProcessor blockProcessor, GasExchangeChamberVisualState visual) {
        this.chamber = chamber;
        this.operation = operation;
        this.beltProcessor = beltProcessor;
        this.basinProcessor = basinProcessor;
        this.blockProcessor = blockProcessor;
        this.visual = visual;
    }

    void tick() {
        Level level = chamber.getLevel();
        if (level == null) {
            return;
        }

        if (level.isClientSide || chamber.isVirtual()) {
            operation.tickNozzle();
            return;
        }

        if (operation.isReturning()) {
            operation.tickNozzle();
            if (!operation.isReturning()) {
                chamber.onNozzleReturned();
            }
            return;
        }

        if (!operation.isRunning() && !chamber.hasInstalledFilter() && chamber.consumeTargetCheckScheduled()) {
            tryStartWorldOperation(level);
        }

        BlockPlan blockPlan = operation.getBlockPlan();
        if (operation.isRunning() && (!operation.isRecipeCurrent(level.getRecipeManager()) || blockPlan != null && !blockPlan.matchesTarget(level, chamber.getBlockPos()))) {
            chamber.cancelBatch();
            return;
        }

        if (operation.isRunning() && operation.isReady()) {
            chamber.cancelBatch();
            return;
        }

        operation.tickNozzle();
        if (!operation.isReady() || !operation.type.usesWorldTarget()) {
            return;
        }

        chamber.settleBatch(() -> executeWorldOperation(level));
    }

    ProcessingResult onItemEntered(TransportedItemStack transported, TransportedItemStackHandlerBehaviour handler) {
        return beltProcessor.onItemEntered(transported, handler);
    }

    ProcessingResult onItemHeld(TransportedItemStack transported, TransportedItemStackHandlerBehaviour handler) {
        return beltProcessor.onItemHeld(transported, handler);
    }

    PressureWarning pollPressureWarning() {
        PressureWarning beltWarning = beltProcessor.consumePressureWarning();
        if (operation.isRunning() || operation.isReturning() || chamber.hasInstalledFilter()) {
            worldWait.clear();
            return PressureWarning.NONE;
        }

        if (beltWarning != PressureWarning.NONE) {
            return beltWarning;
        }

        return worldWait.getWarning();
    }

    private void tryStartWorldOperation(Level level) {
        worldWait.clear();
        BlockPos target = chamber.getBlockPos().below(GasExchangeChamberBlockEntity.WORK_DISTANCE);
        if (!level.isLoaded(target)) {
            return;
        }

        BlockState input = level.getBlockState(target);
        if (input.hasBlockEntity()) {
            basinProcessor.tryStartOperation(worldWait);
            return;
        }

        if (chamber.isExtracting()) {
            return;
        }

        blockProcessor.tryStartOperation(level, target, input, worldWait);
    }

    private void executeWorldOperation(Level level) {
        int cloudColor = chamber.getGasInTank().getHint();
        boolean succeeded = operation.type == BASIN_RECIPE ? basinProcessor.executeCurrentState() : blockProcessor.executeCurrentState(level);
        if (!succeeded) {
            return;
        }

        boolean extracting = operation.isExtracting();
        if (extracting) {
            cloudColor = chamber.getGasInTank().getHint();
        }
        visual.queueCloud(cloudColor, extracting);
        CCBSoundEvents.INJECTING.playOnServer(level, chamber.getBlockPos(), 0.75f, 0.9f + 0.2f * level.random.nextFloat());
    }
}
