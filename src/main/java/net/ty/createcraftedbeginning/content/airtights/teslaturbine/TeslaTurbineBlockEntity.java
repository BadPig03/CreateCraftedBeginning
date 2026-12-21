package net.ty.createcraftedbeginning.content.airtights.teslaturbine;

import com.simibubi.create.api.stress.BlockStressValues;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.infrastructure.config.AllConfigs;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.advancement.CCBAdvancementBehaviour;
import net.ty.createcraftedbeginning.api.gas.handler.GasHandler;
import net.ty.createcraftedbeginning.foundation.NbtValues;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;
import net.ty.createcraftedbeginning.registry.CCBBlocks;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class TeslaTurbineBlockEntity extends GeneratingKineticBlockEntity {
    private static final int LAZY_TICK_RATE = 4;
    private static final int ROTOR_REFUND_RETRY_TICKS = 20;
    private static final String COMPOUND_KEY_STEAM_SOURCE_SPEED = "SteamSourceSpeed";
    private static final String COMPOUND_KEY_PLACEMENT_PAYMENT = "PlacementPayment";
    static final String COMPOUND_KEY_CORE = "Core";
    private final TeslaTurbineCore core;

    private CCBAdvancementBehaviour advancementBehaviour;
    private ItemStack placementPayment = ItemStack.EMPTY;
    private int rotorsInRefund;
    private float savedSteamSourceSpeed;
    private boolean rejoiningNetwork;

    public TeslaTurbineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        core = new TeslaTurbineCore(this);
        setLazyTickRate(LAZY_TICK_RATE);
    }

    static float calculateStressCapacity(float generatedSpeed) {
        float absoluteSpeed = Mth.abs(generatedSpeed);
        int maxRotationSpeed = AllConfigs.server().kinetics.maxRotationSpeed.get();
        float baseStressCapacity = (float) BlockStressValues.getCapacity(CCBBlocks.TESLA_TURBINE_BLOCK.get());
        return absoluteSpeed * baseStressCapacity / maxRotationSpeed;
    }

    @Override
    public void tick() {
        rejoiningNetwork = savedSteamSourceSpeed != 0;
        try {
            super.tick();
        }
        finally {
            rejoiningNetwork = false;
            savedSteamSourceSpeed = 0;
        }
        core.tick();
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        return core.addToGoggleTooltip(tooltip);
    }

    @Override
    public boolean addToTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        return super.addToTooltip(tooltip, isPlayerSneaking) || core.addToTooltip(tooltip);
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        core.lazyTick();
    }

    @Override
    public void initialize() {
        super.initialize();
        core.initialize();
    }

    @Override
    public void removeSource() {
        super.removeSource();
        if (!reActivateSource) {
            return;
        }

        TeslaTurbineKineticUpdates.schedule(this);
    }

    @Override
    public void updateGeneratedRotation() {
        TeslaTurbineKineticUpdates.schedule(this);
    }

    @Override
    public float calculateAddedStressCapacity() {
        float stressCapacity = calculateStressCapacity(getGeneratedSpeed());
        lastCapacityProvided = stressCapacity;
        return stressCapacity;
    }

    @Override
    public void onSpeedChanged(float previousSpeed) {
        super.onSpeedChanged(previousSpeed);
        core.onSpeedChanged();
    }

    @Override
    protected void write(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.write(compoundTag, provider, clientPacket);
        compoundTag.put(COMPOUND_KEY_CORE, core.write(provider, clientPacket));
        if (!clientPacket && core.getFlowMeter().isSteam() && hasNetwork()) {
            compoundTag.putFloat(COMPOUND_KEY_STEAM_SOURCE_SPEED, savedSteamSourceSpeed != 0 ? savedSteamSourceSpeed : getGeneratedSpeed());
        }
        if (clientPacket || placementPayment.isEmpty()) {
            return;
        }

        compoundTag.put(COMPOUND_KEY_PLACEMENT_PAYMENT, placementPayment.save(provider));
    }

    @Override
    protected void read(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        if (!clientPacket && wasMoved && level instanceof ServerLevel && hasNetwork() && core.getFlowMeter().isSteam()) {
            detachKinetics();
            setNetwork(null);
        }
        super.read(compoundTag, provider, clientPacket);
        CompoundTag coreTag = NbtValues.getCompoundOrEmpty(compoundTag, COMPOUND_KEY_CORE);
        core.read(coreTag, provider, clientPacket);
        if (clientPacket) {
            return;
        }

        savedSteamSourceSpeed = 0;
        if (hasNetwork() && lastCapacityProvided > 0 && core.getFlowMeter().isSteam()) {
            savedSteamSourceSpeed = compoundTag.contains(COMPOUND_KEY_STEAM_SOURCE_SPEED) ? compoundTag.getFloat(COMPOUND_KEY_STEAM_SOURCE_SPEED) : getTheoreticalSpeed();
        }
        placementPayment = ItemStack.parseOptional(provider, compoundTag.getCompound(COMPOUND_KEY_PLACEMENT_PAYMENT));
    }

    @Override
    public float getGeneratedSpeed() {
        if (rejoiningNetwork) {
            return savedSteamSourceSpeed;
        }

        return core.getGeneratedSpeed();
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        advancementBehaviour = new CCBAdvancementBehaviour(this, CCBAdvancements.MIRACLE_OF_ENGINEERING, CCBAdvancements.GENIUS_ENGINEER, CCBAdvancements.TESLA_TURBINE_EASY_AS_PIE, CCBAdvancements.THERMAL_CYCLE);
        behaviours.add(advancementBehaviour);
    }

    GasHandler createGasHandler(boolean clockwise) {
        return core.createGasHandler(clockwise);
    }

    CCBAdvancementBehaviour getAdvancementBehaviour() {
        return advancementBehaviour;
    }

    void refreshStructure() {
        core.getStructureManager().tick();
    }

    void recordPayment(ItemStack payment) {
        placementPayment = payment;
        setChanged();
    }

    void finishPlacement() {
        if (placementPayment.isEmpty()) {
            return;
        }

        placementPayment = ItemStack.EMPTY;
        setChanged();
    }

    void abortFormation(ServerLevel level) {
        if (level.getBlockEntity(worldPosition) != this) {
            return;
        }

        ItemStack payment = placementPayment;
        if (payment.isEmpty()) {
            level.destroyBlock(worldPosition, false);
            return;
        }

        BlockState state = getBlockState();
        BlockItemStateProperties properties = payment.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY);
        Integer embedded = properties.get(TeslaTurbineBlock.ROTOR);
        int retained = 0;
        if (embedded != null) {
            retained = Math.min(embedded, state.getValue(TeslaTurbineBlock.ROTOR));
            if (retained != embedded) {
                payment = payment.copy();
                payment.set(DataComponents.BLOCK_STATE, properties.with(TeslaTurbineBlock.ROTOR, retained));
            }
        }

        ItemEntity refund = new ItemEntity(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, payment.copy());
        refund.setDefaultPickUpDelay();
        if (!level.addFreshEntity(refund)) {
            level.scheduleTick(worldPosition, state.getBlock(), ROTOR_REFUND_RETRY_TICKS);
            return;
        }

        boolean removing = false;
        try {
            if (level.getBlockEntity(worldPosition) != this) {
                return;
            }
            if (getBlockState() != state || placementPayment.isEmpty()) {
                level.scheduleTick(worldPosition, state.getBlock(), 1);
                return;
            }

            rotorsInRefund = retained;
            removing = true;
            if (level.destroyBlock(worldPosition, false)) {
                return;
            }

            level.scheduleTick(worldPosition, state.getBlock(), ROTOR_REFUND_RETRY_TICKS);
        }
        finally {
            rotorsInRefund = 0;
            if (!removing || level.getBlockEntity(worldPosition) == this) {
                refund.discard();
            }
        }
    }

    int getLooseRotors(int installed) {
        return installed - rotorsInRefund;
    }

    void applyGeneratedRotation() {
        super.updateGeneratedRotation();
        reActivateSource = false;
        awardSteamPower();
    }

    void awardSteamPower() {
        if (!core.getFlowMeter().isSteam() || getGeneratedSpeed() == 0 || getSpeed() == 0 || isOverStressed()) {
            return;
        }

        advancementBehaviour.awardPlayer(CCBAdvancements.THERMAL_CYCLE);
    }
}
