package net.ty.createcraftedbeginning.content.airtights.teslaturbine;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasCapabilities;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.GasUnits;
import net.ty.createcraftedbeginning.api.gas.handler.GasHandler;
import net.ty.createcraftedbeginning.gas.network.GasContactDependencies;
import net.ty.createcraftedbeginning.gas.network.segment.SegmentGasNetworkRuntime;
import net.ty.createcraftedbeginning.gas.storage.GasTank;
import net.ty.createcraftedbeginning.gas.storage.SmartGasTank;
import net.ty.createcraftedbeginning.gas.visual.GasStorageReadout;
import net.ty.createcraftedbeginning.gas.visual.GasStorageReadoutSource;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class TeslaTurbineNozzleBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, GasStorageReadoutSource, GasContactDependencies {
    private static final int MAX_JET_GU_PER_TICK = 256;
    private static final String COMPOUND_KEY_CHAMBER = "Chamber";

    private final SmartGasTank chamber = new SmartGasTank(GasUnits.LITERS_PER_PIPE, GasPressureLimits.SAFE_PRESSURE_PA, this::onChamberChanged);
    private final TeslaTurbineNozzleConnection connection;
    private final TeslaTurbineNozzleTooltip tooltip;
    private long lastSprayTick = Long.MIN_VALUE;
    private long sprayedThisTick;

    public TeslaTurbineNozzleBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        connection = new TeslaTurbineNozzleConnection(this);
        tooltip = new TeslaTurbineNozzleTooltip(this);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(GasCapabilities.BLOCK, CCBBlockEntities.TESLA_TURBINE_NOZZLE.get(), TeslaTurbineNozzleBlockEntity::getGasCapability);
    }

    @Override
    public GasStorageReadout getGasStorageReadout() {
        return GasStorageReadout.PRESSURE_ONLY;
    }

    @Override
    public void collectGasContactDependencies(Consumer<BlockPos> watch) {
        connection.collectDependencies(watch);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        this.tooltip.appendGoggleTooltip(tooltip);
        return true;
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    @Override
    public void invalidate() {
        connection.invalidate();
        super.invalidate();
        invalidateCapabilities();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        connection.scheduleValidation();
    }

    @Override
    protected void write(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.put(COMPOUND_KEY_CHAMBER, chamber.write(registries, new CompoundTag()));
    }

    @Override
    protected void read(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        chamber.readClampedToLimits(registries, tag.getCompound(COMPOUND_KEY_CHAMBER));
    }

    GasTank getChamber() {
        return chamber;
    }

    long remainingJetCapacity(long now) {
        if (lastSprayTick != now) {
            return MAX_JET_GU_PER_TICK;
        }

        return MAX_JET_GU_PER_TICK - sprayedThisTick;
    }

    GasStack spray(long requested, long now) {
        GasStack sprayed = chamber.drain(Math.min(requested, remainingJetCapacity(now)), GasAction.EXECUTE);
        if (sprayed.isEmpty()) {
            return GasStack.EMPTY;
        }

        if (lastSprayTick != now) {
            lastSprayTick = now;
            sprayedThisTick = 0;
        }

        sprayedThisTick += sprayed.getAmount();
        return sprayed;
    }

    boolean isMountedOn(TeslaTurbineBlockEntity turbine, boolean clockwise) {
        return connection.isMountedOn(turbine, clockwise);
    }

    void invalidateConnection() {
        connection.invalidate();
        invalidateCapabilities();
    }

    private void onChamberChanged() {
        setChanged();
        if (!(level instanceof ServerLevel server)) {
            return;
        }

        SegmentGasNetworkRuntime.portStorageChanged(server, worldPosition, chamber.getCompartmentIdentity());
    }

    private @Nullable GasHandler getGasCapability(@Nullable Direction accessDirection) {
        return connection.getGasCapability(accessDirection);
    }
}
