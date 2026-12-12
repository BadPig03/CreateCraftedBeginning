package net.ty.createcraftedbeginning.content.airtights.portablegasinterface;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.actors.psi.PortableStorageInterfaceBlockEntity;
import com.simibubi.create.content.redstone.thresholdSwitch.ThresholdSwitchObservable;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.ty.createcraftedbeginning.api.gas.GasCapabilities;
import net.ty.createcraftedbeginning.api.gas.handler.GasHandler;
import net.ty.createcraftedbeginning.api.gas.handler.GasStorageHandler;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import net.ty.createcraftedbeginning.gas.mounted.MountedGasStorageAccess;
import net.ty.createcraftedbeginning.gas.network.segment.SegmentGasNetworkRuntime;
import net.ty.createcraftedbeginning.gas.storage.GasTank;
import net.ty.createcraftedbeginning.gas.visual.GasStorageReadout;
import net.ty.createcraftedbeginning.gas.visual.GasStorageReadoutSource;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.UUID;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class PortableGasInterfaceBlockEntity extends PortableStorageInterfaceBlockEntity implements ThresholdSwitchObservable, GasStorageReadoutSource {
    private static final String COMPOUND_KEY_DOCKED_CARRIER = "DockedCarrier";
    private static final String COMPOUND_KEY_DOCKED_ACTOR = "DockedActor";

    private final PortableGasInterfaceDisplay display;
    private PortableGasInterfaceGasHandler capability;
    private @Nullable UUID clientCarrier;
    private @Nullable BlockPos dockedActor;

    public PortableGasInterfaceBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        capability = createEmptyHandler();
        display = new PortableGasInterfaceDisplay(this);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(GasCapabilities.BLOCK, CCBBlockEntities.PORTABLE_GAS_INTERFACE.get(), (blockEntity, context) -> blockEntity.capability);
    }

    @Override
    public void startTransferringTo(Contraption contraption, float distance) {
        tryDock(contraption, null, distance);
    }

    @Override
    protected void stopTransferring() {
        dockedActor = null;
        capability = createEmptyHandler();
        invalidateCapability();
        super.stopTransferring();
        connectionChanged();
    }

    @Override
    public void tick() {
        boolean connected = isConnected();
        super.tick();
        if (connectedEntity == null || connected == isConnected()) {
            return;
        }

        connectionChanged();
    }

    @Override
    protected void write(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (!clientPacket || connectedEntity == null || dockedActor == null) {
            return;
        }

        tag.putUUID(COMPOUND_KEY_DOCKED_CARRIER, connectedEntity.getUUID());
        tag.putLong(COMPOUND_KEY_DOCKED_ACTOR, dockedActor.asLong());
    }

    @Override
    protected void read(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (!clientPacket) {
            return;
        }

        clientCarrier = null;
        dockedActor = null;
        if (!tag.hasUUID(COMPOUND_KEY_DOCKED_CARRIER)) {
            return;
        }

        clientCarrier = tag.getUUID(COMPOUND_KEY_DOCKED_CARRIER);
        dockedActor = BlockPos.of(tag.getLong(COMPOUND_KEY_DOCKED_ACTOR));
    }

    @Override
    protected void invalidateCapability() {
        invalidateCapabilities();
    }

    @Override
    public int getMaxValue() {
        return display.getMaxValue();
    }

    @Override
    public int getMinValue() {
        return 0;
    }

    @Override
    public int getCurrentValue() {
        return display.getCurrentValue();
    }

    @Override
    public MutableComponent format(int value) {
        return display.format(value);
    }

    @Override
    public GasStorageReadout getGasStorageReadout() {
        if (level instanceof ServerLevel && (connectedEntity == null || !connectedEntity.isAlive())) {
            return GasStorageReadout.AMOUNT_ONLY;
        }

        return GasStorageReadout.PRESSURE_ONLY;
    }

    public @Nullable GasPressureCompartment getDockedCompartment(int slot) {
        if (slot < 0 || slot >= capability.getTanks()) {
            return null;
        }

        return capability.localCompartment(slot);
    }

    public void transferCommitted(GasStorageHandler session, Object inventory) {
        if (!(session instanceof PortableGasInterfaceGasHandler handler)) {
            return;
        }

        handler.transferCommitted(inventory);
    }

    boolean isDockedBy(Contraption carrier, BlockPos actor) {
        AbstractContraptionEntity entity = carrier.entity;
        if (entity == null || !actor.equals(dockedActor)) {
            return false;
        }

        if (level != null && level.isClientSide) {
            return entity.getUUID().equals(clientCarrier);
        }

        return connectedEntity == entity;
    }

    boolean tryDock(Contraption carrier, @Nullable BlockPos actor, float distance) {
        if (powered || carrier.entity == null || !carrier.entity.isAlive() || !(level instanceof ServerLevel)) {
            return false;
        }

        if (connectedEntity != null && connectedEntity.isAlive()) {
            if (connectedEntity != carrier.entity || actor != null && dockedActor != null && !dockedActor.equals(actor)) {
                return false;
            }

            if (actor != null && dockedActor == null) {
                dockedActor = actor.immutable();
                sendData();
            }
            return true;
        }

        if (!(carrier.getStorage() instanceof MountedGasStorageAccess storage)) {
            return false;
        }

        if (actor != null) {
            dockedActor = actor.immutable();
        }
        else {
            dockedActor = null;
        }
        capability = new PortableGasInterfaceGasHandler(this, storage.ccb$getGasStorage(), carrier);
        invalidateCapability();
        super.startTransferringTo(carrier, distance);
        connectionChanged();
        return true;
    }

    void releaseDock() {
        keepAlive = 0;
        transferTimer = ANIMATION - 1;
        stopTransferring();
        sendData();
    }

    GasStorageHandler getGasCapability() {
        return capability;
    }

    boolean canAccessGasStorage(GasHandler gasHandler) {
        return capability == gasHandler && canTransfer();
    }

    boolean isConnected() {
        int transferTimeout = getTransferTimeout();
        return transferTimer >= ANIMATION && transferTimer <= transferTimeout + ANIMATION;
    }

    void onFacingChanged() {
        if (level == null || level.isClientSide) {
            return;
        }

        if (connectedEntity != null || keepAlive > 0) {
            releaseDock();
        }
        level.getEntitiesOfClass(AbstractContraptionEntity.class, new AABB(worldPosition).inflate(3)).forEach(AbstractContraptionEntity::refreshPSIs);
    }

    float getConnectionAnimationValue(float partialTicks) {
        return connectionAnimation.getValue(partialTicks);
    }

    float getExtensionDistance(float partialTicks) {
        return display.getExtensionDistance(partialTicks);
    }

    float getDistance() {
        return distance;
    }

    private void connectionChanged() {
        if (!(level instanceof ServerLevel server)) {
            return;
        }

        SegmentGasNetworkRuntime.connectionChanged(server, worldPosition);
    }

    private PortableGasInterfaceGasHandler createEmptyHandler() {
        return new PortableGasInterfaceGasHandler(this, new GasTank(0), null);
    }
}
