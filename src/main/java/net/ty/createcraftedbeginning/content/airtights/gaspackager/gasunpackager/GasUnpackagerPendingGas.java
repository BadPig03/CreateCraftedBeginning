package net.ty.createcraftedbeginning.content.airtights.gaspackager.gasunpackager;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.handler.GasHandler;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonContents;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonGasTransferPlan;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonGasTransferPlan.PartialResult;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonGasTransferPlan.TransferPolicy;
import net.ty.createcraftedbeginning.content.airtights.balloon.GasPackageCargo;
import net.ty.createcraftedbeginning.content.airtights.balloon.PendingBalloonCargo;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasUnpackagerPendingGas extends PendingBalloonCargo {
    private static final String COMPOUND_KEY_KETTLE_PORT = "KettleDeliveryPort";

    @Nullable
    private BlockPos kettlePort;

    @Override
    public void clear() {
        super.clear();
        kettlePort = null;
    }

    @Override
    public void read(CompoundTag tag, Provider provider, boolean clientPacket) {
        super.read(tag, provider, clientPacket);
        if (clientPacket) {
            return;
        }

        kettlePort = tag.contains(COMPOUND_KEY_KETTLE_PORT, Tag.TAG_LONG) ? BlockPos.of(tag.getLong(COMPOUND_KEY_KETTLE_PORT)) : null;
    }

    @Override
    public void write(CompoundTag tag, Provider provider, boolean clientPacket) {
        super.write(tag, provider, clientPacket);
        if (clientPacket || kettlePort == null) {
            return;
        }

        tag.putLong(COMPOUND_KEY_KETTLE_PORT, kettlePort.asLong());
    }

    @Nullable
    BlockPos kettlePort() {
        return kettlePort;
    }

    void stage(ItemStack box, @Nullable BlockPos port) {
        super.stage(box);
        kettlePort = port;
    }

    boolean canStage(ItemStack balloon, GasHandler handler, long sourcePressurePa) {
        return GasPackageCargo.read(balloon).gases().stream().anyMatch(gas -> BalloonGasTransferPlan.plan(handler, gas, sourcePressurePa, TransferPolicy.BEST_EFFORT).canTransfer());
    }

    InsertionResult insertInto(@Nullable GasHandler handler, ItemStack previouslyUnwrapped, long sourcePressurePa) {
        if (isEmpty()) {
            return InsertionResult.NO_OP;
        }

        if (!GasPackageCargo.containsGas(previouslyUnwrapped)) {
            return InsertionResult.NO_OP;
        }
        if (handler == null || sourcePressurePa <= GasPressure.VACUUM_PA) {
            return new InsertionResult(previouslyUnwrapped.copyWithCount(1), BalloonContents.EMPTY);
        }

        PartialResult result = BalloonGasTransferPlan.unloadAvailable(handler, contents, sourcePressurePa);
        return new InsertionResult(GasPackageCargo.withRemainingGas(previouslyUnwrapped, result.remainder()), result.transferred());
    }

    record InsertionResult(ItemStack returnedPackage, BalloonContents transferred) {
        private static final InsertionResult NO_OP = new InsertionResult(ItemStack.EMPTY, BalloonContents.EMPTY);
    }
}
