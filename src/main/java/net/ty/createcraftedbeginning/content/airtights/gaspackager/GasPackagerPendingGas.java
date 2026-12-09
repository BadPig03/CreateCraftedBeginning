package net.ty.createcraftedbeginning.content.airtights.gaspackager;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.handler.GasHandler;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonContents;
import net.ty.createcraftedbeginning.content.airtights.balloon.GasPackageCargo;
import net.ty.createcraftedbeginning.content.airtights.balloon.PendingBalloonCargo;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasPackagerPendingGas extends PendingBalloonCargo {
    boolean canStage(ItemStack box, GasHandler handler, long sourcePressurePa) {
        BalloonContents cargo = GasPackageCargo.read(box);
        return !cargo.isEmpty() && sourcePressurePa > GasPressure.VACUUM_PA
                && handler.tryFillAtomicallyFromPressure(cargo.gases(), sourcePressurePa, GasAction.SIMULATE).isSuccess();
    }

    InsertionResult insertInto(@Nullable GasHandler handler, ItemStack previouslyUnwrapped, long sourcePressurePa) {
        if (isEmpty()) {
            return InsertionResult.NO_OP;
        }

        if (handler == null || sourcePressurePa <= GasPressure.VACUUM_PA
                || !handler.tryFillAtomicallyFromPressure(contents.gases(), sourcePressurePa, GasAction.EXECUTE).isSuccess()) {
            return new InsertionResult(previouslyUnwrapped.copy(), false);
        }

        return new InsertionResult(GasPackageCargo.withRemainingGas(previouslyUnwrapped, BalloonContents.EMPTY), true);
    }

    record InsertionResult(ItemStack returnedPackage, boolean inventoryChanged) {
        private static final InsertionResult NO_OP = new InsertionResult(ItemStack.EMPTY, false);
    }
}
