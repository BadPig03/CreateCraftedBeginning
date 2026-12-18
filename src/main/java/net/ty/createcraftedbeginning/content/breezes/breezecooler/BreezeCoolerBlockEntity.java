package net.ty.createcraftedbeginning.content.breezes.breezecooler;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.api.equipment.goggles.IHaveHoveringInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour;
import com.simibubi.create.foundation.fluid.SmartFluidTank;
import net.createmod.catnip.animation.LerpedFloat;
import net.createmod.catnip.math.AngleHelper;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities.FluidHandler;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.ty.createcraftedbeginning.advancement.CCBAdvancementBehaviour;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.content.breezes.breezecooler.BreezeCoolerBlock.FrostLevel;
import net.ty.createcraftedbeginning.content.breezes.breezecooler.BreezeCoolerController.CoolingSyncMode;
import net.ty.createcraftedbeginning.content.breezes.breezecooler.coolerstates.BaseCoolerState;
import net.ty.createcraftedbeginning.content.breezes.breezecooler.coolerstates.InactiveCoolerState;
import net.ty.createcraftedbeginning.foundation.NbtValues;
import net.ty.createcraftedbeginning.recipe.CoolingRecipeLookup.CoolingData;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class BreezeCoolerBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, IHaveHoveringInformation {
    private static Consumer<BreezeCoolerBlockEntity> clientTicker = cooler -> {};
    private final LerpedFloat headAnimation;
    private final BreezeCoolerSerialization serialization;
    private final BreezeCoolerRecipeCache recipeCache;
    private final BreezeCoolerController controller;
    private final BreezeCoolerDisplay display;
    private final BreezeCoolerEffects effects;
    private final LerpedFloat headAngle;

    private CCBAdvancementBehaviour advancementBehaviour;
    private SmartFluidTankBehaviour tankBehaviour;
    private BaseCoolerState currentState;
    private boolean goggles;
    private boolean trainHat;
    private long clientCoolingSyncGameTime = Long.MIN_VALUE;

    public BreezeCoolerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        currentState = new InactiveCoolerState();
        headAngle = LerpedFloat.angular();
        headAngle.startWithValue((AngleHelper.horizontalAngle(state.getOptionalValue(BreezeCoolerBlock.FACING).orElse(Direction.NORTH)) + 180) % 360);
        headAnimation = LerpedFloat.linear();
        serialization = new BreezeCoolerSerialization();
        recipeCache = new BreezeCoolerRecipeCache(this);
        controller = new BreezeCoolerController(this);
        display = new BreezeCoolerDisplay(this);
        effects = new BreezeCoolerEffects(this);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(FluidHandler.BLOCK, CCBBlockEntities.BREEZE_COOLER.get(), (cooler, context) -> cooler.tankBehaviour.getCapability());
    }

    public static int getSnowballCoolingTime() {
        return Math.max(0, CCBConfig.server().machines.breezeCooler.coolingTicksPerSnowball.get());
    }

    public static int getDangerousFluidTemperature() {
        return Math.max(1, CCBConfig.server().machines.breezeCooler.destructionTemperatureKelvin.get());
    }

    public static int getMaxCoolantCapacity() {
        return Math.max(1, CCBConfig.server().machines.breezeCooler.maxCoolingTicks.get());
    }

    public static int getOverflowThreshold() {
        return (int) ((3L * getMaxCoolantCapacity() + 3) / 4);
    }

    public static void setClientTicker(Consumer<BreezeCoolerBlockEntity> ticker) {
        clientTicker = ticker;
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        tankBehaviour = new BreezeCoolerTankBehaviour(this, Math.max(1, CCBConfig.server().machines.breezeCooler.fluidCapacity.get()) * FluidType.BUCKET_VOLUME);
        advancementBehaviour = new CCBAdvancementBehaviour(this, CCBAdvancements.A_MURDER, CCBAdvancements.FROZEN_AMBROSIA);
        behaviours.add(tankBehaviour);
        behaviours.add(advancementBehaviour);
    }

    @Override
    public void tick() {
        super.tick();
        controller.tick();
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        controller.lazyTick();
    }

    @Override
    protected void write(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        serialization.write(this, compoundTag);
        super.write(compoundTag, provider, clientPacket);
    }

    @Override
    protected void read(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        serialization.read(this, compoundTag);
        super.read(compoundTag, provider, clientPacket);
        Level level = getLevel();
        if (clientPacket || level == null || level.isClientSide || !level.isLoaded(worldPosition) || level.getBlockEntity(worldPosition) != this) {
            return;
        }

        controller.syncFrostLevelBlockState();
    }

    @Override
    public void invalidate() {
        super.invalidate();
        invalidateCapabilities();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        controller.onLoad();
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        return display.addToGoggleTooltip(tooltip);
    }

    @Override
    public boolean addToTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        return display.addToTooltip(tooltip);
    }

    public void spawnParticles() {
        effects.spawnParticles();
    }

    public CoolingData getFluidCoolingData(FluidStack fluidStack) {
        return recipeCache.getFluidCoolingData(fluidStack);
    }

    public void onCoolingTimeChanged(CoolingSyncMode syncMode) {
        controller.onCoolingTimeChanged(syncMode);
    }

    public void playCoolingEffects() {
        controller.playCoolingEffects();
    }

    public boolean hasGoggles() {
        return goggles;
    }

    public boolean hasTrainHat() {
        return trainHat;
    }

    public boolean isStockKeeper() {
        return controller.isStockKeeper();
    }

    public boolean isCreative() {
        return currentState.isCreative();
    }

    public FrostLevel getFrostLevel() {
        Level level = getLevel();
        if (level != null && level.isClientSide && !isVirtual()) {
            return getFrostLevelFromBlock();
        }

        return currentState.getFrostLevel();
    }

    public FrostLevel getFrostLevelForRender() {
        if (!isStockKeeper()) {
            return getFrostLevelFromBlock();
        }

        return FrostLevel.CHILLED;
    }

    public FrostLevel getFrostLevelFromBlock() {
        return getBlockState().getValue(BreezeCoolerBlock.FROST_LEVEL);
    }

    public int getCoolRemainingTime() {
        int remainingTime = currentState.getRemainingTime();
        Level level = getLevel();
        if (level == null || !level.isClientSide || isVirtual()) {
            return remainingTime;
        }

        if (!getFrostLevelFromBlock().isAtLeast(FrostLevel.CHILLED)) {
            return 0;
        }

        if (remainingTime <= 0 || currentState.isCreative() || clientCoolingSyncGameTime == Long.MIN_VALUE) {
            return remainingTime;
        }

        long elapsedTicks = Math.max(0, level.getGameTime() - clientCoolingSyncGameTime);
        return (int) Math.max(1, (long) remainingTime - elapsedTicks);
    }

    public LerpedFloat getHeadAnimation() {
        return headAnimation;
    }

    public LerpedFloat getHeadAngle() {
        return headAngle;
    }

    public CCBAdvancementBehaviour getAdvancementBehaviour() {
        return advancementBehaviour;
    }

    public SmartFluidTank getTankInventory() {
        return tankBehaviour.getPrimaryHandler();
    }

    public void playSound() {
        effects.playSound();
    }

    public void setCoolerState(BaseCoolerState newState) {
        Level level = getLevel();
        if (level == null || level.isClientSide && !isVirtual()) {
            return;
        }

        currentState = newState;
        controller.onStateChanged();
    }

    public void spawnParticleBurst() {
        effects.spawnParticleBurst();
    }

    public void switchToChilledState() {
        controller.switchToChilledState();
    }

    public void tickAnimation(float targetAngle) {
        BreezeCoolerAnimation.tick(this, targetAngle);
    }

    InteractionResult tryUpdateCoolantByItem(ItemStack itemStack, boolean forceOverflow, boolean simulate) {
        return controller.tryUpdateCoolantByItem(itemStack, forceOverflow, simulate);
    }

    void setGoggles(boolean newGoggles) {
        goggles = newGoggles;
    }

    BaseCoolerState getCurrentState() {
        return currentState;
    }

    void runClientTicker() {
        clientTicker.accept(this);
    }

    void setCoolerStateFromSerialization(BaseCoolerState state) {
        currentState = state;
        refreshClientCoolingPredictionBase();
    }

    void refreshClientCoolingPredictionBase() {
        Level level = getLevel();
        if (level == null || !level.isClientSide || isVirtual()) {
            return;
        }

        clientCoolingSyncGameTime = level.getGameTime();
    }

    void setTrainHatFromSerialization(boolean trainHat) {
        this.trainHat = trainHat;
    }

    public enum CoolantType {
        NONE,
        NORMAL;

        static CoolantType fromTag(CompoundTag compoundTag) {
            try {
                return valueOf(NbtValues.getStringOrDefault(compoundTag, BreezeCoolerSerialization.COMPOUND_KEY_STATE_TYPE, NONE.name()));
            }
            catch (IllegalArgumentException ignored) {
                return NONE;
            }
        }
    }
}
