package net.ty.createcraftedbeginning.content.airtights.gaspackager.gasunpackager;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonContents;
import net.ty.createcraftedbeginning.content.airtights.balloon.GasPackageCargo;
import net.ty.createcraftedbeginning.content.airtights.balloon.PendingBalloonCargo;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.gasunpackager.GasUnpackagerInput.InsertionResult;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasUnpackagerPendingDelivery extends PendingBalloonCargo {
    private static final String COMPOUND_KEY_PORT = "KettleDeliveryPort";
    private static final String COMPOUND_KEY_TARGET = "DeliveryTarget";

    @Nullable
    private BlockPos port;
    private String targetBlockId = "";

    @Override
    public boolean isEmpty() {
        return port == null && super.isEmpty();
    }

    @Override
    public void clear() {
        super.clear();
        port = null;
        targetBlockId = "";
    }

    @Override
    public void read(CompoundTag tag, Provider provider, boolean clientPacket) {
        super.read(tag, provider, clientPacket);
        if (clientPacket) {
            return;
        }

        port = tag.contains(COMPOUND_KEY_PORT, Tag.TAG_LONG) ? BlockPos.of(tag.getLong(COMPOUND_KEY_PORT)) : null;
        targetBlockId = tag.getString(COMPOUND_KEY_TARGET);
    }

    @Override
    public void write(CompoundTag tag, Provider provider, boolean clientPacket) {
        super.write(tag, provider, clientPacket);
        if (clientPacket || port == null) {
            return;
        }

        tag.putLong(COMPOUND_KEY_PORT, port.asLong());
        tag.putString(COMPOUND_KEY_TARGET, targetBlockId);
    }

    void stage(BalloonContents gases, GasUnpackagerInput input) {
        contents = gases;
        port = input.port().immutable();
        targetBlockId = input.blockId();
    }

    InsertionResult deliver(@Nullable GasUnpackagerInput input, ItemStack box) {
        if (input == null || !contents.equals(GasPackageCargo.read(box))) {
            return new InsertionResult(box.copyWithCount(1), BalloonContents.EMPTY);
        }

        boolean moved = port != null && !port.equals(input.port());
        boolean replaced = !targetBlockId.isEmpty() && !targetBlockId.equals(input.blockId());
        if (moved || replaced) {
            return new InsertionResult(box.copyWithCount(1), BalloonContents.EMPTY);
        }

        return input.deliver(box, contents);
    }
}
