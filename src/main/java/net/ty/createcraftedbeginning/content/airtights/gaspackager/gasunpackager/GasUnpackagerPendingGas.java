package net.ty.createcraftedbeginning.content.airtights.gaspackager.gasunpackager;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.handler.GasHandler;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonContents;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonGasTransferPlan;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonGasTransferPlan.PartialResult;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonGasTransferPlan.TransferPolicy;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonItem;
import net.ty.createcraftedbeginning.content.airtights.balloon.PendingBalloonCargo;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasUnpackagerPendingGas extends PendingBalloonCargo {
    boolean canStage(ItemStack balloon, GasHandler handler, long sourcePressurePa) {
        return BalloonItem.getContentsOfBalloon(balloon).gases().stream().anyMatch(gas -> BalloonGasTransferPlan.plan(handler, gas, sourcePressurePa, TransferPolicy.BEST_EFFORT).canTransfer());
    }

    InsertionResult insertInto(@Nullable GasHandler handler, ItemStack previouslyUnwrapped, long sourcePressurePa) {
        if (isEmpty()) {
            return InsertionResult.NO_OP;
        }

        ItemStack returned = BalloonItem.isBalloon(previouslyUnwrapped) ? previouslyUnwrapped.copyWithCount(1) : ItemStack.EMPTY;
        if (handler == null || sourcePressurePa <= GasPressure.VACUUM_PA || returned.isEmpty()) {
            return new InsertionResult(returned, BalloonContents.EMPTY);
        }

        PartialResult result = BalloonGasTransferPlan.unloadAvailable(handler, contents, sourcePressurePa);
        if (result.remainder().isEmpty()) {
            return new InsertionResult(ItemStack.EMPTY, result.transferred());
        }

        BalloonItem.setContents(returned, result.remainder());
        return new InsertionResult(returned, result.transferred());
    }

    record InsertionResult(ItemStack returnedBalloon, BalloonContents transferred) {
        private static final InsertionResult NO_OP = new InsertionResult(ItemStack.EMPTY, BalloonContents.EMPTY);
    }
}
