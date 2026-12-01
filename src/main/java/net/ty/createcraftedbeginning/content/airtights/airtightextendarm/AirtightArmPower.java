package net.ty.createcraftedbeginning.content.airtights.airtightextendarm;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.ty.createcraftedbeginning.api.armhandlers.AirtightArmHandler;
import net.ty.createcraftedbeginning.api.armhandlers.AirtightArmHandlers;
import net.ty.createcraftedbeginning.api.canister.GasConsumptionMath;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerClients;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerConsumers;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerConsumers.AffordableFuel;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerSuppliers;
import net.ty.createcraftedbeginning.registry.CCBItems;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AirtightArmPower {
    private static final int POWER_REFRESH_INTERVAL = 5;

    private AirtightArmPower() {
    }

    static void tick(Player player) {
        if (player.level().isClientSide) {
            return;
        }

        if (!isHoldingArms(player)) {
            AirtightArmAttributes.removeArmModifiers(player, null);
            return;
        }

        if (!Mth.isMultipleOf(player.tickCount, POWER_REFRESH_INTERVAL)) {
            return;
        }

        refreshArmModifiers(player);
    }

    static Optional<AffordableFuel> refreshArmModifiers(Player player) {
        return refreshArmModifiers(player, AirtightArmInteractions.retainedRange(player));
    }

    static boolean isHoldingArms(Player player) {
        return player.getMainHandItem().is(CCBItems.AIRTIGHT_EXTEND_ARM) || player.getOffhandItem().is(CCBItems.AIRTIGHT_EXTEND_ARM);
    }

    static PowerUseResult tryUseBlockPower(Player player, BlockPos blockPos) {
        return tryUseBlockPower(player, blockPos, false);
    }

    static PowerUseResult tryUseBlockPower(Player player, BlockPos blockPos, boolean retainRange) {
        return tryUsePower(player, () -> player.canInteractWithBlock(blockPos, 0), () -> AirtightArmAttributes.requiresExtendedBlockRange(player, blockPos), player::blockInteractionRange, true, retainRange ? InteractionRange.BLOCK : null);
    }

    static PowerUseResult tryUseEntityPower(Player player, Entity targetEntity) {
        return tryUsePower(player, () -> player.canInteractWithEntity(targetEntity, 0), () -> AirtightArmAttributes.requiresExtendedEntityRange(player, targetEntity), player::entityInteractionRange, true, InteractionRange.ENTITY);
    }

    static PowerUseResult tryUseAttackPower(Player player, Entity targetEntity) {
        return tryUsePower(player, () -> player.canInteractWithEntity(targetEntity, 0), () -> AirtightArmAttributes.requiresPoweredAttack(player, targetEntity), player::entityInteractionRange, false, null);
    }

    private static Optional<AffordableFuel> refreshArmModifiers(Player player, @Nullable InteractionRange retainedRange) {
        if (player.level().isClientSide) {
            return Optional.empty();
        }

        if (!isHoldingArms(player)) {
            AirtightArmAttributes.removeArmModifiers(player, null);
            return Optional.empty();
        }

        Optional<AffordableFuel> affordableFuel = CanisterContainerConsumers.findAffordableFuelAtCost(player, CanisterContainerClients.getStoredGasType(player), context -> {
            AirtightArmHandler armHandler = AirtightArmHandlers.resolveForEquipment(context.gasType());
            return GasConsumptionMath.roundUp(CCBConfig.server().equipment.airtightExtendArm.gasPerPoweredAction.get(), armHandler.getGasConsumptionMultiplier());
        });
        if (affordableFuel.isEmpty()) {
            AirtightArmAttributes.removeArmModifiers(player, retainedRange);
            return Optional.empty();
        }

        AffordableFuel selectedFuel = affordableFuel.get();
        AirtightArmAttributes.applyArmModifiers(player, AirtightArmHandlers.resolveForEquipment(selectedFuel.gasType()));
        return affordableFuel;
    }

    private static PowerUseResult tryUsePower(Player player, BooleanSupplier canReachWithCurrentPower, BooleanSupplier requiresCurrentPower, DoubleSupplier currentRange, boolean refreshAfterSuccess, @Nullable InteractionRange retainedRange) {
        if (player.level().isClientSide) {
            return PowerUseResult.pass();
        }

        if (!isHoldingArms(player)) {
            AirtightArmAttributes.removeArmModifiers(player, null);
            return PowerUseResult.pass();
        }

        CanisterContainerSuppliers.invalidateCache(player);
        Optional<AffordableFuel> fuel = refreshArmModifiers(player, null);
        if (!canReachWithCurrentPower.getAsBoolean()) {
            if (fuel.isPresent()) {
                return PowerUseResult.outOfRange();
            }

            return PowerUseResult.insufficient(CanisterContainerSuppliers.getFirstAvailableGasContent(player));
        }

        if (!requiresCurrentPower.getAsBoolean()) {
            return PowerUseResult.pass();
        }

        if (fuel.isEmpty()) {
            return PowerUseResult.insufficient(CanisterContainerSuppliers.getFirstAvailableGasContent(player));
        }

        AffordableFuel selectedFuel = fuel.get();
        double paidRange = currentRange.getAsDouble();
        boolean fuelConsumed = CanisterContainerConsumers.interactContainer(player, selectedFuel, () -> true, false);
        if (!fuelConsumed || refreshAfterSuccess) {
            refreshArmModifiers(player, fuelConsumed ? retainedRange : null);
        }

        if (!fuelConsumed) {
            return PowerUseResult.insufficient(selectedFuel.gasContent());
        }

        return PowerUseResult.consumed(paidRange);
    }

    enum InteractionRange {
        BLOCK,
        ENTITY
    }

    private enum PowerUseOutcome {
        PASS,
        CONSUMED,
        INSUFFICIENT_GAS,
        OUT_OF_RANGE
    }

    record PowerUseResult(PowerUseOutcome outcome, GasStack attemptedGas, double paidRange) {
        PowerUseResult {
            attemptedGas = attemptedGas.copy();
        }

        boolean allowed() {
            return outcome == PowerUseOutcome.PASS || outcome == PowerUseOutcome.CONSUMED;
        }

        boolean shouldWarn() {
            return outcome == PowerUseOutcome.INSUFFICIENT_GAS;
        }

        private static PowerUseResult pass() {
            return new PowerUseResult(PowerUseOutcome.PASS, GasStack.EMPTY, 0);
        }

        private static PowerUseResult consumed(double paidRange) {
            return new PowerUseResult(PowerUseOutcome.CONSUMED, GasStack.EMPTY, paidRange);
        }

        private static PowerUseResult insufficient(GasStack attemptedGas) {
            return new PowerUseResult(PowerUseOutcome.INSUFFICIENT_GAS, attemptedGas, 0);
        }

        private static PowerUseResult outOfRange() {
            return new PowerUseResult(PowerUseOutcome.OUT_OF_RANGE, GasStack.EMPTY, 0);
        }
    }
}
