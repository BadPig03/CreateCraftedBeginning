package net.ty.createcraftedbeginning.content.airtights.airtightpump;

import com.simibubi.create.content.kinetics.base.IRotate.StressImpact;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AirtightPipeTooltip;
import net.ty.createcraftedbeginning.gas.network.segment.SegmentGasNetworkRuntime;
import net.ty.createcraftedbeginning.gas.visual.GasPipeReadout.PumpConfiguration;
import net.ty.createcraftedbeginning.gas.visual.GasPipeReadoutSource;
import net.ty.createcraftedbeginning.gas.visual.GasPipeTooltips;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AirtightPumpBlockEntity extends AbstractAirtightPumpBlockEntity implements GasPipeReadoutSource {
    private final AirtightPumpPerformanceController performanceController;
    private final AirtightPumpDisplay display;

    private long flowTick = Long.MIN_VALUE;
    private long delivered;

    public AirtightPumpBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        performanceController = new AirtightPumpPerformanceController(this);
        display = new AirtightPumpDisplay(this);
    }

    @Override
    public PumpConfiguration getGasPipeReadout() {
        return new PumpConfiguration(getPumpMaxPressureBoostPa());
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);

        behaviours.add(new AirtightPumpTransportBehaviour(this));
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        return AirtightPipeTooltip.addReadings(this, tooltip, isPlayerSneaking, lines -> {
            display.appendReadings(lines);
            if (!StressImpact.isEnabled()) {
                return;
            }

            float stressAtBase = calculateStressApplied();
            if (Mth.equal(stressAtBase, 0)) {
                return;
            }

            GasPipeTooltips.addStressImpact(lines, stressAtBase, getTheoreticalSpeed());
        });
    }

    @Override
    public void onSpeedChanged(float previousSpeed) {
        super.onSpeedChanged(previousSpeed);
        BlockState state = getBlockState();
        if (!(level instanceof ServerLevel server) || !state.hasProperty(AirtightPumpBlock.FACING)) {
            return;
        }

        SegmentGasNetworkRuntime.deviceControlChanged(server, worldPosition);
    }

    @Override
    protected boolean canDrivePressureDifference() {
        return getPumpMaxPressureBoostPa() > 0 && getPumpFlowRateLimit() > 0;
    }

    public long getPumpFlowRateLimit() {
        return performanceController.getPumpFlowRateLimit();
    }

    public long getDeliveredThisTick(long now) {
        if (flowTick != now) {
            return 0;
        }

        return delivered;
    }

    public void recordDelivery(long now, long amount) {
        delivered = getDeliveredThisTick(now) + amount;
        flowTick = now;
    }

    public long getPumpMaxPressureBoostPa() {
        return performanceController.getPumpMaxPressureBoostPa();
    }
}
