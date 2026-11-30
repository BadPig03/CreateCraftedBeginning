package net.ty.createcraftedbeginning.gas.network.custody;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService.TransferCustody;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class UnresolvedGasCustody extends SavedData {
    private static final String DATA_NAME = "createcraftedbeginning_unresolved_gas_custody";
    private static final String COMPOUND_KEY_ENTRIES = "Entries";
    private static final String COMPOUND_KEY_POSITION = "Position";
    private static final String COMPOUND_KEY_CONNECTION = "Connection";
    private static final String COMPOUND_KEY_DESTINATION = "Destination";
    private static final String COMPOUND_KEY_STAGE = "TransferStage";
    private static final String COMPOUND_KEY_GAS = "Gas";
    private static final String COMPOUND_KEY_DRAINED = "Drained";
    private static final String COMPOUND_KEY_FILLED = "ConfirmedFilled";
    private static final String COMPOUND_KEY_UNCONFIRMED = "UnconfirmedAmount";
    private static final String COMPOUND_KEY_HELD = "ConfirmedHeldAmount";
    private static final Factory<UnresolvedGasCustody> FACTORY = new Factory<>(() -> new UnresolvedGasCustody(new ListTag()), (tag, provider) -> new UnresolvedGasCustody(tag.getList(COMPOUND_KEY_ENTRIES, Tag.TAG_COMPOUND)));

    private final ListTag entries;

    private UnresolvedGasCustody(ListTag entries) {
        this.entries = entries;
    }

    public static void retainTransfer(ServerLevel level, BlockPos source, BlockPos target, TransferCustody custody) {
        CompoundTag data = new CompoundTag();
        data.putLong(COMPOUND_KEY_DESTINATION, target.asLong());
        data.putString(COMPOUND_KEY_STAGE, custody.stage().name());
        data.put(COMPOUND_KEY_GAS, custody.gas().saveOptional(level.registryAccess()));
        data.putLong(COMPOUND_KEY_DRAINED, custody.drained());
        data.putLong(COMPOUND_KEY_FILLED, custody.filled());
        data.putLong(COMPOUND_KEY_UNCONFIRMED, custody.unconfirmed());
        data.putLong(COMPOUND_KEY_HELD, custody.held());
        retain(level, source, data);
    }

    static void retain(ServerLevel level, BlockPos pos, CompoundTag connection) {
        UnresolvedGasCustody custody = level.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
        CompoundTag entry = new CompoundTag();
        entry.putLong(COMPOUND_KEY_POSITION, pos.asLong());
        entry.put(COMPOUND_KEY_CONNECTION, connection);
        custody.entries.add(entry);
        custody.setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, Provider provider) {
        tag.put(COMPOUND_KEY_ENTRIES, entries.copy());
        return tag;
    }
}
