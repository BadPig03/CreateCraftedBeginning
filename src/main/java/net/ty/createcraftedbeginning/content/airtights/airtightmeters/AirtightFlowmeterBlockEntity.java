package net.ty.createcraftedbeginning.content.airtights.airtightmeters;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.api.gas.GasUnits;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AirtightPipeTooltip;
import net.ty.createcraftedbeginning.foundation.NbtValues;
import net.ty.createcraftedbeginning.gas.network.segment.SegmentGasNetworkRuntime;
import net.ty.createcraftedbeginning.gas.network.segment.SegmentGasNetworkRuntime.PipeOutflow;
import net.ty.createcraftedbeginning.gas.visual.GasPipeReadout.Flow;
import net.ty.createcraftedbeginning.gas.visual.GasPipeReadoutSource;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AirtightFlowmeterBlockEntity extends AbstractAirtightMeterBlockEntity implements GasPipeReadoutSource {
    private static final long MAX_FLOW_RATE = 16000;
    private static final float NEEDLE_MIN_ANGLE = -85;
    private static final float NEEDLE_MAX_ANGLE = 85;
    private static final String COMPOUND_KEY_FLOW_RATE = "MeterFlowRate";
    private static final String COMPOUND_KEY_AVERAGE_FLOW_RATE = "MeterAverageFlowRate";

    private final AirtightFlowmeterDisplay display;
    private long sampleTick = Long.MIN_VALUE;
    private MeterReadingWindow window = MeterReadingWindow.startingAtZero();
    private long receiptTick = Long.MIN_VALUE;
    private long received;
    private @Nullable Axis shareAxis;
    private int shareHalfOffset;
    private int shareHalfCells;
    private long shareRemainder;
    private long averageFlowRate;
    private long flowRate;

    public AirtightFlowmeterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, NEEDLE_MIN_ANGLE);
        display = new AirtightFlowmeterDisplay(this);
    }

    private static float flowProgress(long flowRate) {
        return Mth.clamp((float) flowRate / MAX_FLOW_RATE, 0, 1);
    }

    private static long flowDisplayBucket(long flowRate) {
        if (flowRate < GasUnits.GU_PER_KGU) {
            return flowRate;
        }

        if (flowRate < GasUnits.GU_PER_MGU) {
            return GasUnits.GU_PER_KGU + roundNonNegative(flowRate, GasUnits.GU_PER_KGU / 100);
        }

        if (flowRate < GasUnits.GU_PER_GGU) {
            return GasUnits.GU_PER_MGU + roundNonNegative(flowRate, GasUnits.GU_PER_MGU / 100);
        }

        return GasUnits.GU_PER_GGU + roundNonNegative(flowRate, GasUnits.GU_PER_GGU / 100);
    }

    private static long roundNonNegative(long value, long divisor) {
        long quotient = value / divisor;
        long remainder = value % divisor;
        if (remainder >= (divisor + 1) / 2) {
            return quotient + 1;
        }

        return quotient;
    }

    @Override
    public Flow getGasPipeReadout() {
        return new Flow(getFlowRate(), getAverageFlowRate());
    }

    @Override
    protected float getNeedleTargetAngle() {
        return Mth.lerp(flowProgress(averageFlowRate), NEEDLE_MIN_ANGLE, NEEDLE_MAX_ANGLE);
    }

    @Override
    public int getComparatorOutput() {
        return calculateComparatorSignal(flowProgress(getAverageFlowRate()));
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        return AirtightPipeTooltip.addReadings(this, tooltip, isPlayerSneaking, display::appendReadings);
    }

    @Override
    protected void updateDisplayReading() {
        if (isVirtual() || !(level instanceof ServerLevel server)) {
            return;
        }

        long now = server.getGameTime();
        if (sampleTick == now) {
            return;
        }

        if (sampleTick != Long.MIN_VALUE && sampleTick != now - 1) {
            window = MeterReadingWindow.startingAtZero();
            shareRemainder = 0;
        }

        PipeOutflow outflow = SegmentGasNetworkRuntime.readPipeOutflow(server, worldPosition);
        if (outflow != null) {
            recordThroughput(now - 1, discharge(outflow));
        }

        sampleTick = now;
        acceptFlowTelemetry(receiptTick == now - 1 ? received : 0);

        long oldAverage = averageFlowRate;
        averageFlowRate = window.sample(flowRate);
        syncChangedRate(oldAverage, averageFlowRate);
    }

    @Override
    protected void write(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.write(compoundTag, provider, clientPacket);
        if (!clientPacket || sampleExpired()) {
            return;
        }

        if (flowRate > 0) {
            compoundTag.putLong(COMPOUND_KEY_FLOW_RATE, flowRate);
        }
        if (averageFlowRate == 0) {
            return;
        }

        compoundTag.putLong(COMPOUND_KEY_AVERAGE_FLOW_RATE, averageFlowRate);
    }

    @Override
    protected void read(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.read(compoundTag, provider, clientPacket);
        if (!clientPacket) {
            return;
        }

        flowRate = Math.max(0, NbtValues.getLongOrDefault(compoundTag, COMPOUND_KEY_FLOW_RATE, 0));
        averageFlowRate = Math.max(0, NbtValues.getLongOrDefault(compoundTag, COMPOUND_KEY_AVERAGE_FLOW_RATE, 0));
    }

    @Internal
    public void recordThroughput(long tick, long amount) {
        if (receiptTick != tick) {
            receiptTick = tick;
            received = 0;
        }

        received += amount;
    }

    public void setPreviewFlowRate(long rate) {
        if (!isVirtual()) {
            return;
        }

        acceptFlowTelemetry(rate);
        averageFlowRate = flowRate;
    }

    public long getFlowRate() {
        if (sampleExpired()) {
            return 0;
        }

        return flowRate;
    }

    long getAverageFlowRate() {
        if (sampleExpired()) {
            return 0;
        }

        return averageFlowRate;
    }

    private long discharge(PipeOutflow flow) {
        int halfCells = flow.halfCells();
        int begin = flow.halfOffset();
        Axis axis = flow.axis();
        if (shareHalfCells != halfCells || shareHalfOffset != begin || shareAxis != axis) {
            shareHalfCells = halfCells;
            shareHalfOffset = begin;
            shareAxis = axis;
            shareRemainder = 0;
        }

        if (halfCells == 2) {
            return flow.lowOut() + flow.highOut();
        }

        int end = begin + 2;
        long forward = share(flow.lowIn(), halfCells - end) + share(flow.highOut(), end);
        long reverse = share(flow.highIn(), begin) + share(flow.lowOut(), halfCells - begin);
        return forward + reverse;
    }

    private long share(long amount, int weight) {
        long scaledRemainder = amount % shareHalfCells * weight + shareRemainder;
        shareRemainder = scaledRemainder % shareHalfCells;
        return amount / shareHalfCells * weight + scaledRemainder / shareHalfCells;
    }

    private void acceptFlowTelemetry(long flowRate) {
        long previous = this.flowRate;
        this.flowRate = Math.max(0, flowRate);
        syncChangedRate(previous, this.flowRate);
    }

    private boolean sampleExpired() {
        return level != null && !level.isClientSide && !isVirtual() && sampleTick < level.getGameTime() - 1;
    }

    private void syncChangedRate(long previous, long current) {
        if (previous == current || flowDisplayBucket(previous) == flowDisplayBucket(current)) {
            return;
        }

        markTelemetryDirty(previous == 0 || current == 0);
    }
}
