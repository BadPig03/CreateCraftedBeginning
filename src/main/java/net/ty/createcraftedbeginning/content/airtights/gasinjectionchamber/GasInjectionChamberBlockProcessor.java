package net.ty.createcraftedbeginning.content.airtights.gasinjectionchamber;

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
import net.ty.createcraftedbeginning.recipe.gas.consumption.GasRecipePressureSpeed;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Optional;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasInjectionChamberBlockProcessor {
    private final GasInjectionChamberBlockEntity chamber;
    private final GasInjectionChamberOperationState operation;

    GasInjectionChamberBlockProcessor(GasInjectionChamberBlockEntity chamber, GasInjectionChamberOperationState operation) {
        this.chamber = chamber;
        this.operation = operation;
    }

    private static boolean hasClearance(Level level, BlockPos target) {
        BlockPos gap = target.above();
        return level.getBlockState(gap).getCollisionShape(level, gap).isEmpty();
    }

    void tryStartOperation(Level level, BlockPos pos, BlockState input) {
        if (input.isAir()) {
            return;
        }

        GasPressureCompartment tank = chamber.getGasTank();
        GasStack gas = tank.getGasStack();
        if (gas.isEmpty()) {
            return;
        }

        Rule rule = BlockGasInjectionHandlers.resolve(input, gas, tank.getPressurePa());
        if (rule == null || !hasClearance(level, pos)) {
            return;
        }

        BlockState output = rule.handler().apply(input);
        if (output == null || output == input || output.isAir() || output.hasBlockEntity() || !output.canSurvive(level, pos)) {
            return;
        }

        Optional<GasConsumptionPlan> consumption = GasConsumptionPlanner.plan(rule.gas(), tank);
        if (consumption.isEmpty()) {
            return;
        }

        BlockPlan plan = new BlockPlan(pos.immutable(), input, output, rule, gas.copyWithAmount(rule.gas().amount()));
        operation.startBlockProcessing(plan, GasRecipePressureSpeed.multiplier(consumption.get()), level.getRecipeManager());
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
        transaction.add(GasInjectionChamberTransactions.gasParticipant(chamber, consumption.get()));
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
            return pos.equals(chamberPos.below(2)) && level.isLoaded(pos) && level.getBlockState(pos) == input;
        }
    }
}
