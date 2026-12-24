package net.ty.createcraftedbeginning.content.airtights.airtightregulatorpump;

import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.infrastructure.config.AllConfigs;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AirtightPipeTooltip;
import net.ty.createcraftedbeginning.content.airtights.airtightpump.AbstractAirtightPumpBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.pressureregulation.OutletPressureSetting;
import net.ty.createcraftedbeginning.content.airtights.pressureregulation.RegulatedGasTransport;
import net.ty.createcraftedbeginning.content.airtights.pressureregulation.RegulatedOutlet;
import net.ty.createcraftedbeginning.gas.atmosphere.AtmosphereStateResolver;
import net.ty.createcraftedbeginning.gas.network.segment.SegmentGasNetworkRuntime;
import net.ty.createcraftedbeginning.gas.visual.GasPipeReadout.RegulatorConfiguration;
import net.ty.createcraftedbeginning.gas.visual.GasPipeReadoutSource;
import net.ty.createcraftedbeginning.gas.visual.GasPipeTooltips;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AirtightRegulatorPumpBlockEntity extends AbstractAirtightPumpBlockEntity implements GasPipeReadoutSource, RegulatedOutlet {
    private final AirtightRegulatorPumpDisplay display;
    private RegulatedGasTransport transport;
    private OutletPressureSetting pressureBehaviour;

    public AirtightRegulatorPumpBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        display = new AirtightRegulatorPumpDisplay(this);
    }

    @Override
    public RegulatorConfiguration getGasPipeReadout() {
        return new RegulatorConfiguration(getMaxPressureRisePa(), getOutletSetPressurePa());
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);

        transport = new RegulatedGasTransport(this);
        behaviours.add(transport);

        pressureBehaviour = new OutletPressureSetting(this);
        behaviours.add(pressureBehaviour);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        return AirtightPipeTooltip.addReadings(this, tooltip, isPlayerSneaking, lines -> {
            display.appendReadings(lines);
            GasPipeTooltips.addStressImpact(lines, calculateStressApplied(), getTheoreticalSpeed());
        });
    }

    @Override
    public void onSpeedChanged(float previousSpeed) {
        super.onSpeedChanged(previousSpeed);
        if (!(level instanceof ServerLevel server)) {
            return;
        }

        SegmentGasNetworkRuntime.deviceControlChanged(server, worldPosition);
    }

    @Override
    public RegulatedGasTransport getRegulatedTransport() {
        return transport;
    }

    @Override
    public long getReliefPressurePa() {
        Level level = getLevel();
        if (level == null) {
            return getOutletSetPressurePa();
        }

        long atmospherePressurePa = AtmosphereStateResolver.resolvePressurePa(level, getBlockPos());
        return Math.max(getOutletSetPressurePa(), Math.max(GasPressure.VACUUM_PA, atmospherePressurePa - getMaxPressureRisePa()));
    }

    @Override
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

    @Override
    protected boolean canDrivePressureDifference() {
        return getMaxPressureRisePa() > 0 && getFlowRateLimit() > 0;
    }

    public long getOutletSetPressurePa() {
        return pressureBehaviour.pressurePa();
    }

    public long getMaxPressureRisePa() {
        double configuredMaximumAtm = Math.max(0, CCBConfig.server().machines.airtightRegulatorPump.maxPressureRise.getF());
        return GasPressure.pascals(configuredMaximumAtm);
    }

    public void setOutletSetPressurePa(long pressurePa) {
        pressureBehaviour.setPressurePa(pressurePa);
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
