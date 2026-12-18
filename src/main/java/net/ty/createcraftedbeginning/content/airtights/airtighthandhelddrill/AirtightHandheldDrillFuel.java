package net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.entity.player.Player;
import net.ty.createcraftedbeginning.api.drillhandlers.AirtightDrillHandlers;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerConsumers;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerConsumers.AffordableFuel;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerSuppliers;
import net.ty.createcraftedbeginning.gas.interaction.GasInteractionFeedback;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Optional;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AirtightHandheldDrillFuel {
    private AirtightHandheldDrillFuel() {
    }

    static double getBlockCost(Gas gasType) {
        int baseCost = CCBConfig.server().equipment.airtightHandheldDrill.gasPerBlock.get();
        return baseCost * AirtightDrillHandlers.resolveForEquipment(gasType).getConsumptionMultiplier();
    }

    static Optional<AffordableFuel> findAffordableDrillFuel(Player player, int billableBlocks) {
        return CanisterContainerConsumers.findAffordableEquipmentFuel(player, context -> getBlockCost(context.gasType()) * billableBlocks);
    }

    static AirtightHandheldDrillMiningContext limitToAffordableTargets(Player player, AirtightHandheldDrillMiningContext context) {
        int billableBlocks = context.breakSpeedPos().size();
        if (context.destructionPos().size() <= 1 || billableBlocks == 0 || findAffordableDrillFuel(player, billableBlocks).isPresent()) {
            return context;
        }

        int affordableCount = 0;
        int upperLimit = billableBlocks - 1;
        while (affordableCount < upperLimit) {
            int candidateCount = (affordableCount + upperLimit + 1) / 2;
            if (findAffordableDrillFuel(player, candidateCount).isEmpty()) {
                upperLimit = candidateCount - 1;
                continue;
            }

            affordableCount = candidateCount;
        }
        return context.withBillableBlockLimit(affordableCount);
    }

    static void displayInsufficientGasWarning(Player player) {
        GasInteractionFeedback.sendInsufficientEquipmentFuelWarning(player, CanisterContainerSuppliers.getFirstEquipmentFuel(player));
    }
}
