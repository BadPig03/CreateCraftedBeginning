package net.ty.createcraftedbeginning.content.airtights.airtightregulatorpump;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.infrastructure.config.AllConfigs;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.advancement.CCBAdvancementBehaviour;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.gas.atmosphere.AtmosphereStateResolver;
import net.ty.createcraftedbeginning.gas.network.segment.SegmentGasNetworkRuntime;
import net.ty.createcraftedbeginning.gas.visual.GasPipeReadout.RegulatorConfiguration;
import net.ty.createcraftedbeginning.gas.visual.GasPipeReadoutSource;
import net.ty.createcraftedbeginning.gas.visual.GasPipeTooltips;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AirtightRegulatorPumpBlockEntity extends KineticBlockEntity implements GasPipeReadoutSource {
    private static final String COMPOUND_KEY_OUTLET_SET_PRESSURE = "OutletSetPressure";

    private final AirtightRegulatorPumpDisplay display;
    private AirtightRegulatorPumpTransportBehaviour transport;
    private long flowTick = Long.MIN_VALUE;
    private long usedFlow;
    private AirtightRegulatorPumpPressureBehaviour pressureBehaviour;
    private long outletSetPressurePa = AirtightRegulatorPumpPressureBehaviour.defaultOutletSetPressurePa();

    public AirtightRegulatorPumpBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        display = new AirtightRegulatorPumpDisplay(this);
    }

    @Override
    public RegulatorConfiguration getGasPipeReadout() {
        return new RegulatorConfiguration(getMaxPressureRisePa(), outletSetPressurePa);
    }

    @Override
    public void writeSafe(CompoundTag compoundTag, Provider provider) {
        super.writeSafe(compoundTag, provider);
        compoundTag.putLong(COMPOUND_KEY_OUTLET_SET_PRESSURE, outletSetPressurePa);
    }

    @Override
    protected void write(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.write(compoundTag, provider, clientPacket);
        compoundTag.putLong(COMPOUND_KEY_OUTLET_SET_PRESSURE, outletSetPressurePa);
    }

    @Override
    protected void read(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.read(compoundTag, provider, clientPacket);
        if (compoundTag.contains(COMPOUND_KEY_OUTLET_SET_PRESSURE)) {
            outletSetPressurePa = AirtightRegulatorPumpPressureBehaviour.normalizePressurePa(compoundTag.getLong(COMPOUND_KEY_OUTLET_SET_PRESSURE));
        }

        if (pressureBehaviour == null) {
            return;
        }

        pressureBehaviour.syncFromOwner();
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);

        behaviours.add(new CCBAdvancementBehaviour(this, CCBAdvancements.TAKE_A_DEEP_BREATH, CCBAdvancements.GASEOUS_VARIATIONS));
        transport = new AirtightRegulatorPumpTransportBehaviour(this);
        behaviours.add(transport);

        pressureBehaviour = new AirtightRegulatorPumpPressureBehaviour(this);
        behaviours.add(pressureBehaviour);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        return GasPipeTooltips.addReadings(tooltip, lines -> {
            display.appendReadings(lines);
            addStressImpactStats(lines, calculateStressApplied());
        });
    }

    @Override
    public void onSpeedChanged(float previousSpeed) {
        super.onSpeedChanged(previousSpeed);
        wakeGasPorts();
    }

    public void setOutletSetPressurePa(long outletSetPressurePa) {
        long normalizedPressurePa = AirtightRegulatorPumpPressureBehaviour.normalizePressurePa(outletSetPressurePa);
        if (this.outletSetPressurePa == normalizedPressurePa) {
            return;
        }

        this.outletSetPressurePa = normalizedPressurePa;
        if (pressureBehaviour != null) {
            pressureBehaviour.syncFromOwner();
        }

        onOutletSetPressureChanged();
    }

    public long remainingFlow(long now) {
        long used = flowTick == now ? usedFlow : 0;
        return Math.max(0, getFlowRateLimit() - used);
    }

    public void recordFlow(long now, long amount) {
        usedFlow = (flowTick == now ? usedFlow : 0) + amount;
        flowTick = now;
    }

    public long getReliefPressurePa() {
        Level level = getLevel();
        if (level == null) {
            return getOutletSetPressurePa();
        }

        long atmospherePressurePa = AtmosphereStateResolver.resolvePressurePa(level, getBlockPos());
        return Math.max(getOutletSetPressurePa(), Math.max(GasPressure.VACUUM_PA, atmospherePressurePa - getMaxPressureRisePa()));
    }

    public void releaseExhaust(ServerLevel server, GasStack gas, long sourcePressurePa) {
        transport.exhaust.release(server, gas, sourcePressurePa);
    }

    public long getFlowRateLimit() {
        if (!isRunning()) {
            return 0;
        }

        long configuredMaximum = Math.max(0, CCBConfig.server().machines.airtightRegulatorPump.maxFlowPerTick.get());
        if (configuredMaximum <= 0) {
            return 0;
        }

        return Math.max(1, Math.round(configuredMaximum * getSpeedProgress()));
    }

    public long getOutletSetPressurePa() {
        return outletSetPressurePa;
    }

    public long getMaxPressureRisePa() {
        double configuredMaximumAtm = Math.max(0, CCBConfig.server().machines.airtightRegulatorPump.maxPressureRise.getF());
        return GasPressure.pascals(configuredMaximumAtm);
    }

    void applyOutletSetPressureFromBehaviour(long outletSetPressurePa) {
        long normalizedPressurePa = AirtightRegulatorPumpPressureBehaviour.normalizePressurePa(outletSetPressurePa);
        if (this.outletSetPressurePa == normalizedPressurePa) {
            return;
        }

        this.outletSetPressurePa = normalizedPressurePa;
        onOutletSetPressureChanged();
    }

    private void onOutletSetPressureChanged() {
        setChanged();
        if (level == null) {
            return;
        }

        wakeGasPorts();
        notifyUpdate();
    }

    private void wakeGasPorts() {
        if (!(level instanceof ServerLevel server)) {
            return;
        }

        SegmentGasNetworkRuntime.deviceControlChanged(server, worldPosition);
    }

    private boolean hasRequiredSpeed() {
        float speed = Mth.abs(getSpeed());
        return speed > 0 && getBlockState().getBlock() instanceof AirtightRegulatorPumpBlock block && speed >= block.getMinimumRequiredSpeedLevel().getSpeedValue();
    }

    private boolean isRunning() {
        return level != null && !isRemoved() && hasRequiredSpeed();
    }

    private double getSpeedProgress() {
        double maximumSpeed = Math.max(1, AllConfigs.server().kinetics.maxRotationSpeed.get());
        return Mth.clamp(Mth.abs(getSpeed()) / maximumSpeed, 0, 1);
    }
}
