package net.ty.createcraftedbeginning.content.magmacubeburner;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.createmod.catnip.animation.LerpedFloat;
import net.createmod.catnip.animation.LerpedFloat.Chaser;
import net.createmod.catnip.math.AngleHelper;
import net.createmod.ponder.api.level.PonderLevel;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities.FluidHandler;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.ty.createcraftedbeginning.foundation.block.StockKeeperInteraction;
import net.ty.createcraftedbeginning.platform.client.ClientContextBridge;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;
import net.ty.createcraftedbeginning.registry.CCBBlocks;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.function.Supplier;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class MagmaCubeBurnerBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    private static final int REFILL_INTERVAL = 20;
    private static final int SYNC_INTERVAL = 20;
    private static final int FLUID_EFFECT_INTERVAL = 10;
    private final LerpedFloat headAngle;
    private final MagmaCubeBurnerTimes times = new MagmaCubeBurnerTimes();
    private final MagmaCubeBurnerTank tank = new MagmaCubeBurnerTank(this);
    private Supplier<Vec3> particleOffset = () -> Vec3.ZERO;
    private boolean goggles;
    private boolean keeper;
    private boolean changed;
    private int refillDelay;
    private int syncDelay;
    private long lastFluidEffectTime = Long.MIN_VALUE;
    private long clientSyncTime = Long.MIN_VALUE;

    public MagmaCubeBurnerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        headAngle = LerpedFloat.angular().startWithValue(180 - state.getValue(MagmaCubeBurnerBlock.FACING).toYRot());
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(FluidHandler.BLOCK, CCBBlockEntities.MAGMA_CUBE_BURNER.get(), (burner, side) -> side == Direction.DOWN ? burner.tank : null);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    @Override
    public void onLoad() {
        super.onLoad();
        refreshClientSyncTime();
        keeper = StockKeeperInteraction.hasTicker(level, worldPosition);
        if (!(level instanceof ServerLevel server)) {
            return;
        }

        updateHeat(server);
    }

    @Override
    public void invalidate() {
        tank.clearSource();
        super.invalidate();
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (isVirtual()) {
            return;
        }

        keeper = StockKeeperInteraction.hasTicker(level, worldPosition);
    }

    @Override
    public void tick() {
        super.tick();
        if (level != null && level.isClientSide) {
            boolean virtual = isVirtual();
            if (virtual && !(level instanceof PonderLevel)) {
                return;
            }

            tickHeadAngle(virtual);
            BlockState state = virtual ? level.getBlockState(worldPosition) : getBlockState();
            MagmaCubeBurnerEffects.spawnParticles(level, worldPosition, state.getValue(BlazeBurnerBlock.HEAT_LEVEL), particleOffset.get());
            return;
        }

        if (!(level instanceof ServerLevel server)) {
            return;
        }

        if (!times.isCreative()) {
            if (isCold()) {
                extinguish(server);
                return;
            }

            boolean burning = times.heat() != HeatLevel.SMOULDERING;
            if (refillDelay == 0) {
                refillDelay = REFILL_INTERVAL;
                tank.refill(server, times);
            }
            refillDelay--;
            boolean converted = tank.convert(server, times);
            if (burning) {
                times.consume();
                setChanged();
            }
            boolean heatChanged = updateHeat(server);
            if (converted) {
                long gameTime = server.getGameTime();
                if (lastFluidEffectTime == Long.MIN_VALUE || gameTime - lastFluidEffectTime >= FLUID_EFFECT_INTERVAL) {
                    lastFluidEffectTime = gameTime;
                    MagmaCubeBurnerEffects.playEffects(server, worldPosition, times.heat());
                }
            }
            else if (heatChanged) {
                MagmaCubeBurnerEffects.playEffects(server, worldPosition, times.heat());
            }
            if (heatChanged || converted) {
                sync();
                return;
            }
        }

        if (syncDelay > 0) {
            syncDelay--;
        }
        if (syncDelay > 0 || !changed && (times.isCreative() || times.heat() == HeatLevel.SMOULDERING)) {
            return;
        }

        sync();
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        if (level == null || keeper) {
            return false;
        }

        MagmaCubeBurnerDisplay.addToGoggleTooltip(tooltip, level, getBlockState().getValue(BlazeBurnerBlock.HEAT_LEVEL), this, tank);
        return true;
    }

    @Override
    protected void write(CompoundTag tag, Provider provider, boolean clientPacket) {
        super.write(tag, provider, clientPacket);
        MagmaCubeBurnerSerialization.write(tag, provider, times, goggles, tank);
    }

    @Override
    protected void read(CompoundTag tag, Provider provider, boolean clientPacket) {
        super.read(tag, provider, clientPacket);
        goggles = MagmaCubeBurnerSerialization.read(tag, provider, times, tank);
        refreshClientSyncTime();
        if (clientPacket || !(level instanceof ServerLevel server) || !server.isLoaded(worldPosition) || server.getBlockEntity(worldPosition) != this) {
            return;
        }

        updateHeat(server);
    }

    public boolean hasGoggles() {
        return goggles;
    }

    public boolean isStockKeeper() {
        return keeper;
    }

    public boolean isCreative() {
        return times.isCreative();
    }

    public float getHeadAngle(float partialTicks) {
        return AngleHelper.rad(headAngle.getValue(partialTicks));
    }

    public int getRemainingTime(boolean blazing) {
        int remaining = times.remaining(blazing);
        if (remaining == 0 || times.isCreative() || clientSyncTime == Long.MIN_VALUE || level == null) {
            return remaining;
        }

        HeatLevel active = blazing ? HeatLevel.SEETHING : HeatLevel.KINDLED;
        if (getBlockState().getValue(BlazeBurnerBlock.HEAT_LEVEL) != active) {
            return remaining;
        }

        long elapsed = Math.max(0, level.getGameTime() - clientSyncTime);
        return (int) Math.max(1, remaining - elapsed);
    }

    public void setPonderParticleOffset(Supplier<Vec3> offset) {
        particleOffset = offset;
    }

    public void spawnParticleBurst(HeatLevel heat) {
        if (level == null || !level.isClientSide) {
            return;
        }

        MagmaCubeBurnerEffects.spawnParticleBurst(level, worldPosition, heat, particleOffset.get());
    }

    void onTankChanged() {
        changed = true;
        setChanged();
    }

    boolean feed(MagmaCubeBurnerFuel fuel, boolean automatic, boolean simulate) {
        if (!times.accepts(fuel.special(), fuel.ticks(), automatic) || isCold()) {
            return false;
        }

        if (!simulate && level instanceof ServerLevel server) {
            times.add(fuel.special(), fuel.ticks());
            updateHeat(server);
            MagmaCubeBurnerEffects.playEffects(server, worldPosition, times.heat());
            sync();
        }
        return true;
    }

    void cycleCreative() {
        if (!(level instanceof ServerLevel server)) {
            return;
        }

        times.cycleCreative();
        if (!times.isCreative() && isCold()) {
            extinguish(server);
            return;
        }

        updateHeat(server);
        MagmaCubeBurnerEffects.playEffects(server, worldPosition, times.heat());
        sync();
    }

    void setGoggles(boolean value) {
        goggles = value;
        notifyUpdate();
    }

    private void refreshClientSyncTime() {
        if (level == null || !level.isClientSide || isVirtual()) {
            return;
        }

        clientSyncTime = level.getGameTime();
    }

    private void tickHeadAngle(boolean virtual) {
        float target = 0;
        Player player = ClientContextBridge.getClientPlayer();
        if (player != null && !player.isInvisible()) {
            double dx = (virtual ? -4 : player.getX()) - (worldPosition.getX() + 0.5);
            double dz = (virtual ? -10 : player.getZ()) - (worldPosition.getZ() + 0.5);
            target = AngleHelper.deg(-Mth.atan2(dz, dx)) - 90;
        }

        float current = headAngle.getValue();
        headAngle.chase(current + AngleHelper.getShortestAngleDiff(current, target), 0.25f, Chaser.exp(5));
        headAngle.tickChaser();
    }

    private boolean isCold() {
        return !tank.isEmpty() && MagmaCubeBurnerFuel.isCold(tank.getFluid());
    }

    private void extinguish(ServerLevel server) {
        if (server.getBlockEntity(worldPosition) != this || !server.destroyBlock(worldPosition, false)) {
            return;
        }

        Containers.dropItemStack(server, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), new ItemStack(CCBBlocks.EMPTY_MAGMA_CUBE_BURNER));
        server.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.25f, 1);
        server.playSound(null, worldPosition, SoundEvents.MAGMA_CUBE_DEATH_SMALL, SoundSource.BLOCKS, 0.5f, 1);
    }

    private boolean updateHeat(ServerLevel server) {
        BlockState state = getBlockState();
        HeatLevel heat = times.heat();
        if (state.getValue(BlazeBurnerBlock.HEAT_LEVEL) == heat) {
            return false;
        }

        server.setBlockAndUpdate(worldPosition, state.setValue(BlazeBurnerBlock.HEAT_LEVEL, heat));
        server.updateNeighbourForOutputSignal(worldPosition, state.getBlock());
        return true;
    }

    private void sync() {
        changed = false;
        syncDelay = SYNC_INTERVAL;
        notifyUpdate();
    }
}
