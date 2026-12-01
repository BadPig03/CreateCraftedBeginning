package net.ty.createcraftedbeginning.content.airtights.airtightpump;

import com.simibubi.create.api.contraption.transformable.TransformableBlockEntity;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.kinetics.base.IRotate.StressImpact;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.gas.behaviour.GasTransportBehaviour;
import net.ty.createcraftedbeginning.gas.network.segment.SegmentGasNetworkRuntime;
import net.ty.createcraftedbeginning.gas.release.GasReleaseRequest;
import net.ty.createcraftedbeginning.gas.release.GasReleaseService;
import net.ty.createcraftedbeginning.gas.release.GasReleaseState;
import net.ty.createcraftedbeginning.gas.visual.GasPipeReadout.PumpConfiguration;
import net.ty.createcraftedbeginning.gas.visual.GasPipeReadoutSource;
import net.ty.createcraftedbeginning.gas.visual.GasPipeTooltips;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AirtightPumpBlockEntity extends KineticBlockEntity implements GasPipeReadoutSource, TransformableBlockEntity {
    private static final String COMPOUND_KEY_EXHAUST = "AtmosphericExhaust";

    private @Nullable GasReleaseState exhaustState;
    private final AirtightPumpPerformanceController performanceController;
    private final AirtightPumpDisplay display;
    private AirtightPumpAdvancements advancements;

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

        advancements = new AirtightPumpAdvancements(this);
        behaviours.add(advancements);
        behaviours.add(new AirtightPumpTransportBehaviour(this));
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        return GasPipeTooltips.addReadings(tooltip, lines -> {
            display.appendReadings(lines);
            if (!StressImpact.isEnabled()) {
                return;
            }

            float stressAtBase = calculateStressApplied();
            if (Mth.equal(stressAtBase, 0)) {
                return;
            }

            addStressImpactStats(lines, stressAtBase);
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
    protected void write(CompoundTag tag, Provider provider, boolean clientPacket) {
        super.write(tag, provider, clientPacket);
        if (clientPacket) {
            return;
        }

        if (level instanceof ServerLevel server) {
            getBehaviour(GasTransportBehaviour.TYPE).writeRecoveryContacts(tag, server);
        }

        if (exhaustState == null) {
            return;
        }

        tag.put(COMPOUND_KEY_EXHAUST, exhaustState.write(provider));
    }

    @Override
    protected void read(CompoundTag tag, Provider provider, boolean clientPacket) {
        super.read(tag, provider, clientPacket);
        if (clientPacket) {
            return;
        }

        exhaustState = tag.contains(COMPOUND_KEY_EXHAUST, Tag.TAG_COMPOUND) ? GasReleaseState.read(tag.getCompound(COMPOUND_KEY_EXHAUST), provider) : null;
    }

    @Override
    public void transform(BlockEntity entity, StructureTransform transform) {
        getBehaviour(GasTransportBehaviour.TYPE).transformConnections(transform);
    }

    public void releaseExhaust(ServerLevel server, GasReleaseRequest request) {
        if (exhaustState == null) {
            exhaustState = new GasReleaseState();
        }

        setChanged();
        GasReleaseService.release(server, request, exhaustState, false);
        getBehaviour(GasTransportBehaviour.TYPE).showExhaustOutline(server, request);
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

    @Internal
    public void awardAtmosphericIntakeAdvancement(Gas gas) {
        advancements.awardIntake(gas);
    }
}
