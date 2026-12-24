package net.ty.createcraftedbeginning.content.airtights.gasexchangechamber;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.api.blockgasinjectionhandlers.BlockGasInjectionHandlers;
import net.ty.createcraftedbeginning.api.blockgasinjectionhandlers.BlockGasInjectionHandlers.Rule;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import net.ty.createcraftedbeginning.foundation.transaction.ResourceTransaction;
import net.ty.createcraftedbeginning.recipe.gas.consumption.GasConsumptionPlan;
import net.ty.createcraftedbeginning.recipe.gas.consumption.GasConsumptionPlanner;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Optional;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasExchangeChamberBlockProcessor {
    private final GasExchangeChamberBlockEntity chamber;
    private final GasExchangeChamberOperationState operation;

    GasExchangeChamberBlockProcessor(GasExchangeChamberBlockEntity chamber, GasExchangeChamberOperationState operation) {
        this.chamber = chamber;
        this.operation = operation;
    }

    private static boolean hasClearance(Level level, BlockPos target) {
        BlockPos gap = target.above();
        return level.getBlockState(gap).getCollisionShape(level, gap).isEmpty();
    }

    private static boolean isValidOutput(Level level, BlockPos pos, BlockState input, @Nullable BlockState output) {
        return output != null && output != input && !output.isAir() && !output.hasBlockEntity() && output.canSurvive(level, pos);
    }

    void tryStartOperation(Level level, BlockPos pos, BlockState input, GasExchangeChamberWait wait) {
        if (input.isAir()) {
            return;
        }

        GasPressureCompartment tank = chamber.getGasTank();
        GasStack gas = tank.getGasStack();
        if (gas.isEmpty() || !hasClearance(level, pos)) {
            return;
        }

        long pressurePa = tank.getPressurePa();
        Rule rule = BlockGasInjectionHandlers.resolve(input, gas, pressurePa, candidate -> {
            if (!isValidOutput(level, pos, input, candidate.handler().apply(input))) {
                return;
            }

            wait.blockInjection(candidate.gas(), pressurePa);
        });
        if (rule == null) {
            return;
        }

        BlockState output = rule.handler().apply(input);
        if (!isValidOutput(level, pos, input, output)) {
            return;
        }

        if (GasConsumptionPlanner.plan(rule.gas(), tank).isEmpty()) {
            return;
        }

        BlockPlan plan = new BlockPlan(pos.immutable(), input, output, rule, gas.copyWithAmount(rule.gas().amount()));
        operation.startBlockProcessing(plan, level.getRecipeManager());
        chamber.setChanged();
        chamber.notifyUpdate();
    }

    boolean executeCurrentState(Level level) {
        BlockPlan plan = operation.getBlockPlan();
        if (plan == null || !plan.matchesTarget(level, chamber.getBlockPos())) {
            return false;
        }

        GasPressureCompartment tank = chamber.getGasTank();
        GasStack gas = tank.getGasStack();
        if (!GasStack.isSameGasSameComponents(plan.gas(), gas) || BlockGasInjectionHandlers.resolve(plan.input(), gas, tank.getPressurePa()) != plan.rule()) {
            return false;
        }

        Optional<GasConsumptionPlan> consumption = GasConsumptionPlanner.plan(plan.rule().gas(), tank);
        if (consumption.isEmpty()) {
            return false;
        }

        BlockPos pos = plan.pos();
        BlockState output = plan.output();
        ResourceTransaction transaction = new ResourceTransaction();
        transaction.add(GasExchangeChamberTransactions.gasParticipant(chamber, consumption.get()));
        transaction.add(ResourceTransaction.participant(() -> hasClearance(level, pos) && output.canSurvive(level, pos), plan::input, () -> plan.matchesTarget(level, chamber.getBlockPos()) && level.setBlockAndUpdate(pos, output), original -> {
            if (level.getBlockState(pos) != output) {
                return;
            }

            level.setBlockAndUpdate(pos, original);
        }));
        return transaction.commit();
    }

    record BlockPlan(BlockPos pos, BlockState input, BlockState output, Rule rule, GasStack gas) {
        boolean matchesTarget(Level level, BlockPos chamberPos) {
            return pos.equals(chamberPos.below(GasExchangeChamberBlockEntity.WORK_DISTANCE)) && level.isLoaded(pos) && level.getBlockState(pos) == input;
        }
    }
}
