package net.ty.createcraftedbeginning.content.opticalpower.amethystsoundsuppressor;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.content.opticalpower.amethystsoundsuppressor.AmethystSoundSuppressorSerialization.ClientSnapshot;
import net.ty.createcraftedbeginning.content.opticalpower.energy.OpticalEnergyStorage;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.CrystalLight;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserRuntime;
import net.ty.createcraftedbeginning.foundation.block.WrenchRemoval;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import org.jetbrains.annotations.ApiStatus.Internal;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public final class AmethystSoundSuppressorController {
    public static final double CAPACITY_LUMEN_SECONDS = 128;
    private static final double GROWTH_COST_LUMEN_SECONDS = 64;
    private static final int STORAGE_SYNC_INTERVAL_TICKS = 5;

    private final AmethystSoundSuppressorBlockEntity suppressor;
    private final AmethystSoundSuppressorIdentity identity;
    private final OpticalEnergyStorage storage = new OpticalEnergyStorage(CAPACITY_LUMEN_SECONDS);
    private long settledTick = Long.MIN_VALUE;
    private boolean placementPending;
    private boolean storageSyncPending;
    private double receivedFluxLm;
    private double qualifiedFluxLm;
    private long lastCrystalGrowthTick = -1;

    AmethystSoundSuppressorController(AmethystSoundSuppressorBlockEntity suppressor) {
        this.suppressor = suppressor;
        identity = new AmethystSoundSuppressorIdentity(suppressor.getBlockPos(), null);
    }

    void bind(Level level) {
        if (level.captureBlockSnapshots && level.capturedBlockSnapshots.stream().anyMatch(snapshot -> snapshot.getPos().equals(identity.blockPos()) && !snapshot.getState().is(suppressor.getBlockState().getBlock()))) {
            placementPending = true;
            return;
        }

        refresh();
    }

    void commitPlacement() {
        if (!placementPending) {
            return;
        }

        placementPending = false;
        refresh();
    }

    void refresh() {
        if (placementPending || !(suppressor.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }

        AmethystSoundSuppressorManager.update(serverLevel, identity, SubLevelBridge.resolve(serverLevel, suppressor.getBlockPos()).blockPos(), suppressor);
    }

    void tickServer(ServerLevel serverLevel) {
        if (placementPending) {
            return;
        }

        refresh();
        long gameTime = serverLevel.getGameTime();
        if (settledTick == gameTime) {
            return;
        }

        settledTick = gameTime;
        CrystalLight light = StraightLaserRuntime.crystalLightAt(serverLevel, suppressor.getBlockPos());
        double previousReceivedFluxLm = receivedFluxLm;
        double previousQualifiedFluxLm = qualifiedFluxLm;
        double previousQuantity = storage.getQuantityLumenSeconds();
        receivedFluxLm = light.receivedFluxLm();
        qualifiedFluxLm = light.qualifiedFluxLm();
        storage.receive(qualifiedFluxLm / 20);
        if (canGrowCrystal(gameTime)) {
            AmethystSoundSuppressorCrystalGrowth.tryGrow(serverLevel, suppressor);
            if (lastCrystalGrowthTick == gameTime) {
                return;
            }
        }
        double quantity = storage.getQuantityLumenSeconds();
        if (previousQuantity != quantity) {
            storageSyncPending = true;
            suppressor.setChanged();
        }
        if (receivedFluxLm == previousReceivedFluxLm && qualifiedFluxLm == previousQualifiedFluxLm && (!storageSyncPending || gameTime % STORAGE_SYNC_INTERVAL_TICKS != 0)) {
            return;
        }

        suppressor.sendData();
        storageSyncPending = false;
    }

    void write(CompoundTag tag, boolean clientPacket) {
        AmethystSoundSuppressorSerialization.write(tag, storage, lastCrystalGrowthTick, receivedFluxLm, qualifiedFluxLm, clientPacket);
    }

    void readSaved(CompoundTag tag) {
        storage.readSaved(tag, suppressor.getBlockPos());
        lastCrystalGrowthTick = AmethystSoundSuppressorSerialization.readGrowthTick(tag);
    }

    void restoreClientState(ClientSnapshot snapshot) {
        storage.restoreQuantity(snapshot.quantityLumenSeconds());
        lastCrystalGrowthTick = snapshot.lastGrowthTick();
        receivedFluxLm = snapshot.receivedFluxLm();
        qualifiedFluxLm = snapshot.qualifiedFluxLm();
    }

    double getReceivedFluxLm() {
        return receivedFluxLm;
    }

    double getQuantityLumenSeconds() {
        return storage.getQuantityLumenSeconds();
    }

    double getQualifiedFluxLm() {
        return qualifiedFluxLm;
    }

    boolean isIlluminated() {
        return qualifiedFluxLm > 0;
    }

    boolean canGrowCrystal(long gameTime) {
        return storage.hasAtLeast(GROWTH_COST_LUMEN_SECONDS) && lastCrystalGrowthTick != gameTime;
    }

    void recordCrystalGrowth(long gameTime) {
        storage.extract(GROWTH_COST_LUMEN_SECONDS);
        lastCrystalGrowthTick = gameTime;
        suppressor.setChanged();
        suppressor.sendData();
        storageSyncPending = false;
    }

    void remove() {
        receivedFluxLm = 0;
        qualifiedFluxLm = 0;
        if (!(suppressor.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }

        WrenchRemoval.afterBlockRemoval(serverLevel, identity.blockPos(), () -> AmethystSoundSuppressorManager.remove(serverLevel, identity, suppressor));
    }
}
