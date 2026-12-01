package net.ty.createcraftedbeginning.gas.network.custody;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasCapabilities;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.handler.GasTransferSnapshot;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseCause;
import net.ty.createcraftedbeginning.content.airtights.airtighttank.AbstractAirtightTankBlockEntity;
import net.ty.createcraftedbeginning.gas.network.GasConnectionResolver;
import net.ty.createcraftedbeginning.gas.network.GasNetworkChunks;
import net.ty.createcraftedbeginning.gas.release.GasReleaseRequest;
import net.ty.createcraftedbeginning.gas.release.GasReleaseService;
import net.ty.createcraftedbeginning.gas.storage.GasTank;
import net.ty.createcraftedbeginning.gas.transfer.GasTransferRollback;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasPipeConnection {
    private static final String COMPOUND_KEY_SIDE = "Side";
    private static final String COMPOUND_KEY_PENDING = "PendingTransfer";
    private static final String COMPOUND_KEY_ORIGIN = "PendingTransferOrigin";
    private static final String COMPOUND_KEY_UNCONFIRMED = "PendingTransferRecoveryUnconfirmed";
    private static final String COMPOUND_KEY_SOURCE_CONTACT = "PendingTransferSourceContact";
    private static final String COMPOUND_KEY_DIMENSION = "Dimension";
    private static final String COMPOUND_KEY_POSITION = "Position";
    private static final String EXTERNAL_ORIGIN = "external_handler";
    private static final String ATMOSPHERE_ORIGIN = "atmosphere";

    private final Direction side;
    private final CompoundTag data;

    private GasPipeConnection(Direction side, CompoundTag data) {
        this.side = side;
        this.data = data;
    }

    public static @Nullable GasPipeConnection read(CompoundTag ownerTag, Direction side) {
        CompoundTag data = ownerTag.getCompound(side.getName());
        if (data.isEmpty()) {
            return null;
        }

        return new GasPipeConnection(side, data.copy());
    }

    public static void captureExternalSource(CompoundTag data, ServerLevel level, BlockPos ownerPos, Direction side) {
        CompoundTag contact = claimSourceContact(data);
        if (contact == null) {
            return;
        }

        contact.putString(COMPOUND_KEY_DIMENSION, level.dimension().location().toString());
        contact.putLong(COMPOUND_KEY_POSITION, ownerPos.relative(side).asLong());
        contact.putInt(COMPOUND_KEY_SIDE, side.get3DDataValue());
    }

    public static void captureRetiredSource(CompoundTag data, ServerLevel level, BlockPos ownerPos) {
        Direction side = retiredSide(data);
        if (side == null) {
            return;
        }

        captureExternalSource(data, level, ownerPos, side);
    }

    public static void preventUnboundRefund(CompoundTag data) {
        claimSourceContact(data);
    }

    public static boolean recoverRetired(ServerLevel level, BlockEntity owner, CompoundTag data) {
        Direction side = retiredSide(data);
        if (side == null) {
            return false;
        }

        return recoverExternal(level, owner, side, data) && data.size() == 1;
    }

    public static void finishRemoval(ServerLevel level, BlockPos pos, CompoundTag data) {
        if (!data.contains(COMPOUND_KEY_PENDING)) {
            return;
        }

        GasStack pending = GasStack.parseOptional(level.registryAccess(), data.getCompound(COMPOUND_KEY_PENDING));
        CompoundTag custody = data.copy();
        clearPending(data);
        if (custody.getBoolean(COMPOUND_KEY_UNCONFIRMED) || pending.isEmpty()) {
            UnresolvedGasCustody.retain(level, pos, custody);
            return;
        }

        try {
            GasReleaseService.release(level, GasReleaseRequest.radial(pending, pos, GasReleaseCause.RUPTURE));
        }
        catch (RuntimeException | Error failure) {
            custody.putBoolean(COMPOUND_KEY_UNCONFIRMED, true);
            UnresolvedGasCustody.retain(level, pos, custody);
            throw failure;
        }
    }

    private static @Nullable CompoundTag claimSourceContact(CompoundTag data) {
        if (!data.contains(COMPOUND_KEY_PENDING) || !EXTERNAL_ORIGIN.equals(data.getString(COMPOUND_KEY_ORIGIN)) || data.contains(COMPOUND_KEY_SOURCE_CONTACT)) {
            return null;
        }

        CompoundTag contact = new CompoundTag();
        data.put(COMPOUND_KEY_SOURCE_CONTACT, contact);
        return contact;
    }

    private static @Nullable Direction retiredSide(CompoundTag data) {
        if (!data.contains(COMPOUND_KEY_SIDE, Tag.TAG_INT)) {
            return null;
        }

        int sideId = data.getInt(COMPOUND_KEY_SIDE);
        Direction side = Direction.from3DDataValue(sideId);
        if (side.get3DDataValue() != sideId) {
            return null;
        }

        return side;
    }

    @SuppressWarnings("ConstantValue")
    private static boolean recoverExternal(ServerLevel level, BlockEntity owner, Direction side, CompoundTag data) {
        if (data.getBoolean(COMPOUND_KEY_UNCONFIRMED) || !EXTERNAL_ORIGIN.equals(data.getString(COMPOUND_KEY_ORIGIN))) {
            return false;
        }

        GasStack pending = GasStack.parseOptional(level.registryAccess(), data.getCompound(COMPOUND_KEY_PENDING));
        if (pending.isEmpty()) {
            return false;
        }

        BlockPos ownerPos = owner.getBlockPos();
        BlockPos sourcePos = ownerPos.relative(side);
        if (data.contains(COMPOUND_KEY_SOURCE_CONTACT)) {
            CompoundTag contact = data.getCompound(COMPOUND_KEY_SOURCE_CONTACT);
            if (!level.dimension().location().toString().equals(contact.getString(COMPOUND_KEY_DIMENSION)) || !contact.contains(COMPOUND_KEY_POSITION, Tag.TAG_LONG) || contact.getLong(COMPOUND_KEY_POSITION) != sourcePos.asLong() || !contact.contains(COMPOUND_KEY_SIDE, Tag.TAG_INT) || contact.getInt(COMPOUND_KEY_SIDE) != side.get3DDataValue()) {
                return false;
            }
        }

        if (ChunkPos.asLong(ownerPos) != ChunkPos.asLong(sourcePos) || !GasNetworkChunks.isLoaded(level, sourcePos)) {
            return false;
        }

        if (!(level.getBlockEntity(sourcePos) instanceof AbstractAirtightTankBlockEntity tank) || !tank.isController() || !(tank.getTankInventory() instanceof GasTank inventory) || !GasCapabilities.hasBlockHandler(level, sourcePos, side.getOpposite()) || !inventory.supportsExactDrainRecovery()) {
            return false;
        }

        GasTransferSnapshot checkpoint = inventory.captureTransferSnapshot();
        if (checkpoint == null) {
            return false;
        }

        long restored;
        try {
            restored = inventory.restoreDrainedGas(pending.copy(), GasAction.EXECUTE);
        }
        catch (RuntimeException | Error failure) {
            if (!GasTransferRollback.restore(checkpoint, failure)) {
                data.putBoolean(COMPOUND_KEY_UNCONFIRMED, true);
                owner.setChanged();
            }
            throw failure;
        }

        if (restored <= 0) {
            return false;
        }

        pending.shrink(Math.min(restored, pending.getAmount()));
        boolean fullyRestored = pending.isEmpty();
        if (fullyRestored) {
            clearPending(data);
        }
        else {
            data.put(COMPOUND_KEY_PENDING, pending.saveOptional(level.registryAccess()));
        }
        owner.setChanged();

        return fullyRestored;
    }

    private static void clearPending(CompoundTag data) {
        data.remove(COMPOUND_KEY_PENDING);
        data.remove(COMPOUND_KEY_ORIGIN);
        data.remove(COMPOUND_KEY_SOURCE_CONTACT);
    }

    public boolean hasNoPendingTransfer() {
        return !data.contains(COMPOUND_KEY_PENDING);
    }

    public void captureExternalSource(ServerLevel level, BlockPos ownerPos) {
        captureExternalSource(data, level, ownerPos, side);
    }

    public GasPipeConnection onTransformedSide(Direction target) {
        preventUnboundRefund(data);
        if (target == side) {
            return this;
        }

        return new GasPipeConnection(target, data);
    }

    public boolean recoverActive(ServerLevel level, BlockEntity owner) {
        if (hasNoPendingTransfer() || data.getBoolean(COMPOUND_KEY_UNCONFIRMED)) {
            return false;
        }

        if (!ATMOSPHERE_ORIGIN.equals(data.getString(COMPOUND_KEY_ORIGIN))) {
            return recoverExternal(level, owner, side, data);
        }

        BlockPos position = owner.getBlockPos();
        BlockPos adjacent = position.relative(side);
        if (!GasNetworkChunks.isLoaded(level, adjacent) || !GasNetworkChunks.isLoaded(level, SubLevelBridge.resolve(level, adjacent).blockPos()) || !GasConnectionResolver.resolveAdjacentConnection(level, position, side).isAtmospheric() || GasStack.parseOptional(level.registryAccess(), data.getCompound(COMPOUND_KEY_PENDING)).isEmpty()) {
            return false;
        }

        clearPending(data);
        owner.setChanged();
        return true;
    }

    public void write(CompoundTag ownerTag) {
        if (data.isEmpty()) {
            return;
        }

        ownerTag.put(side.getName(), data.copy());
    }

    public void finishRemoval(ServerLevel level, BlockPos pos) {
        if (!data.contains(COMPOUND_KEY_PENDING)) {
            return;
        }

        data.putInt(COMPOUND_KEY_SIDE, side.get3DDataValue());
        finishRemoval(level, pos, data);
    }
}
