package net.ty.createcraftedbeginning.content.airtights.gasexchangechamber;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.foundation.transaction.ResourceTransaction;
import net.ty.createcraftedbeginning.foundation.transaction.TransactionParticipant;
import net.ty.createcraftedbeginning.recipe.gas.consumption.GasConsumptionPlan;
import net.ty.createcraftedbeginning.recipe.transaction.MachineResourceSnapshots;
import net.ty.createcraftedbeginning.recipe.transaction.MachineResourceSnapshots.GasTankSnapshot;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasExchangeChamberTransactions {
    private GasExchangeChamberTransactions() {
    }

    static TransactionParticipant<GasTankSnapshot> gasParticipant(GasExchangeChamberBlockEntity chamber, GasConsumptionPlan plan) {
        return ResourceTransaction.participant(plan::canExecute, () -> MachineResourceSnapshots.snapshotGasTanks(chamber.getGasTankBehaviour()), plan::execute, snapshot -> MachineResourceSnapshots.restoreGasTanks(snapshot, chamber.getGasTankBehaviour()));
    }
}
