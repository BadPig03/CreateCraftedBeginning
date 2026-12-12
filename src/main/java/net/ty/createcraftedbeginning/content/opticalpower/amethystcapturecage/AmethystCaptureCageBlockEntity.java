package net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities.ItemHandler;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.ty.createcraftedbeginning.advancement.CCBAdvancementBehaviour;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.UUID;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AmethystCaptureCageBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    private static final String COMPOUND_KEY_DEATH_MOB = "CageDeathMob";
    private static final String COMPOUND_KEY_DEATH_TICKS = "CageDeathTicks";
    private static final String COMPOUND_KEY_RECEIVED_FLUX_LM = "ReceivedFluxLm";

    AmethystCaptureConveyor conveyor;
    final AmethystCaptureCageInventory inventory = new AmethystCaptureCageInventory(this);
    final AmethystCaptureProcessing processing = new AmethystCaptureProcessing();
    private @Nullable AmethystCaptureBurn occupant;
    private long deathEndsAt;
    private @Nullable UUID deadMob;
    private double receivedFluxLm;

    public AmethystCaptureCageBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(ItemHandler.BLOCK, CCBBlockEntities.AMETHYST_CAPTURE_CAGE.get(), (cage, side) -> cage.inventory);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        conveyor = new AmethystCaptureConveyor(this);
        behaviours.add(conveyor);
        behaviours.add(new CCBAdvancementBehaviour(this, CCBAdvancements.METEOR_BEAM));
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, Provider registries) {
        loadWithComponents(tag, registries);
        receivedFluxLm = tag.getDouble(COMPOUND_KEY_RECEIVED_FLUX_LM);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this, (cage, registries) -> {
            CompoundTag tag = getUpdateTag(registries);
            if (deadMob == null || level == null) {
                return tag;
            }

            long remaining = deathEndsAt - level.getGameTime();
            if (remaining <= 0 || AmethystCaptureCageItem.isFilled(components())) {
                deadMob = null;
                return tag;
            }

            CompoundTag identity = new CompoundTag();
            identity.putUUID(Entity.UUID_TAG, deadMob);
            tag.put(COMPOUND_KEY_DEATH_MOB, identity);
            tag.putInt(COMPOUND_KEY_DEATH_TICKS, (int) remaining);
            return tag;
        });
    }

    @Override
    public CompoundTag getUpdateTag(Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        tag.putDouble(COMPOUND_KEY_RECEIVED_FLUX_LM, receivedFluxLm);
        return tag;
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, Provider registries) {
        CompoundTag tag = packet.getTag();
        CustomData previousMob = components().get(CCBDataComponents.CAGED_MOB);
        handleUpdateTag(tag, registries);
        if (level == null || !level.isClientSide) {
            return;
        }

        int remaining = tag.getInt(COMPOUND_KEY_DEATH_TICKS);
        if (remaining <= 0 || AmethystCaptureCageItem.isFilled(components())) {
            AmethystCaptureDeathPreview.clear(this);
            return;
        }

        CompoundTag identity = tag.getCompound(COMPOUND_KEY_DEATH_MOB);
        if (previousMob == null || !identity.hasUUID(Entity.UUID_TAG) || !previousMob.matchedBy(identity)) {
            return;
        }

        AmethystCaptureDeathPreview.start(this, previousMob, level.getGameTime() + remaining);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        if (level == null) {
            return false;
        }

        AmethystCaptureCageDisplay.addToGoggleTooltip(tooltip, components(), receivedFluxLm);
        return true;
    }

    @Internal
    public void updateReceivedFluxLm(double fluxLm) {
        if (receivedFluxLm == fluxLm) {
            return;
        }

        receivedFluxLm = fluxLm;
        sendData();
    }

    public void onLaserHit(ServerLevel level) {
        onLaserHit(level, 0);
    }

    public void onLaserHit(ServerLevel level, double receivedFlux) {
        ItemContainerContents item = components().get(CCBDataComponents.CAGED_ITEM);
        if (item != null) {
            if (!components().has(CCBDataComponents.CAGED_OUTPUT) && !conveyor.arriving(level.getGameTime())) {
                processing.process(level, this, item, receivedFlux);
            }
            return;
        }

        AmethystCaptureBurn burn = occupant(level);
        if (burn == null) {
            return;
        }

        burn.hit(level, this);
    }

    void clearDeadMob(ServerLevel level, UUID id) {
        deadMob = id;
        deathEndsAt = level.getGameTime() + LivingEntity.DEATH_DURATION;
        occupant = null;
        updateContents(level, CCBDataComponents.CAGED_MOB, null, true);
    }

    void tickBurn(ServerLevel level) {
        AmethystCaptureBurn burn = occupant(level);
        if (burn == null) {
            return;
        }

        burn.tick(level, this);
    }

    <T> void updateContents(ServerLevel level, DataComponentType<T> type, @Nullable T data, boolean sync) {
        setComponents(DataComponentMap.builder().addAll(components()).set(type, data).build());
        if (!sync) {
            level.blockEntityChanged(worldPosition);
            return;
        }

        setChanged();
        BlockState state = getBlockState();
        level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
    }

    private @Nullable AmethystCaptureBurn occupant(ServerLevel level) {
        CustomData data = components().get(CCBDataComponents.CAGED_MOB);
        if (data == null) {
            occupant = null;
            return null;
        }

        if (occupant == null || !occupant.matches(data)) {
            occupant = AmethystCaptureBurn.load(level, worldPosition, data);
        }
        return occupant;
    }
}
