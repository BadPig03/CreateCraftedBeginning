package net.ty.createcraftedbeginning.content.airtights.airtightpipe;

import io.netty.buffer.ByteBuf;
import net.createmod.catnip.net.base.ServerboundPacketPayload;
import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.GasUnits;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AirtightPipeContentsPacket.Readout;
import net.ty.createcraftedbeginning.foundation.BoundedMath;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.gas.network.segment.SegmentGasNetworkRuntime;
import net.ty.createcraftedbeginning.gas.network.segment.SegmentGasNetworkRuntime.PipeContents;
import net.ty.createcraftedbeginning.registry.CCBPackets;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.Optional;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record AirtightPipeContentsRequest(ResourceLocation dimension, BlockPos pos) implements ServerboundPacketPayload {
    public static final StreamCodec<ByteBuf, AirtightPipeContentsRequest> STREAM_CODEC = StreamCodec.composite(ResourceLocation.STREAM_CODEC, AirtightPipeContentsRequest::dimension, BlockPos.STREAM_CODEC, AirtightPipeContentsRequest::pos, AirtightPipeContentsRequest::new);
    private static final long HALF_PIPE_LITERS = GasUnits.LITERS_PER_PIPE / 2;

    static Optional<Long> combinedAmount(PipeContents lower, PipeContents upper) {
        GasStack first = lower.gas();
        GasStack second = upper.gas();
        if (!first.isEmpty() && !second.isEmpty() && !GasStack.isSameGasSameComponents(first, second)) {
            return Optional.empty();
        }

        long lowerHalves = lower.volumeLiters() / HALF_PIPE_LITERS;
        long upperHalves = upper.volumeLiters() / HALF_PIPE_LITERS;
        long lowerGu = first.getAmount();
        long upperGu = second.getAmount();
        long total = BoundedMath.saturatedAdd(lowerGu / lowerHalves, upperGu / upperHalves);
        long lowerRemainder = lowerGu % lowerHalves;
        long upperRemainder = upperGu % upperHalves;
        if (lowerRemainder * upperHalves >= (upperHalves - upperRemainder) * lowerHalves) {
            total = BoundedMath.saturatedAdd(total, 1);
        }

        return Optional.of(total);
    }

    private static Readout readout(PipeContents contents, long volumeLiters) {
        GasStack gas = contents.gas();
        if (gas.isEmpty()) {
            return new Readout(CCBLang.translateDirect("gui.gas_container.empty"), 0, false, 0);
        }

        long amountGu = BoundedMath.saturatedMultiplyDivideNonNegative(gas.getAmount(), volumeLiters, contents.volumeLiters());
        return new Readout(gas.getHoverName(), amountGu, amountGu == 0, gas.getHint());
    }

    @Override
    public void handle(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (!level.dimension().location().equals(dimension) || !player.canInteractWithBlock(pos, 0) || !level.isLoaded(pos)) {
            return;
        }

        BlockState state = level.getBlockState(pos);
        if (!AirtightPipeConnections.isStoragePipe(state.getBlock())) {
            return;
        }

        CatnipServices.NETWORK.sendToClient(player, read(level, state));
    }

    @Override
    public PacketTypeProvider getTypeProvider() {
        return CCBPackets.AIRTIGHT_PIPE_CONTENTS_REQUEST;
    }

    private AirtightPipeContentsPacket read(ServerLevel level, BlockState state) {
        if (!AirtightPipeConnections.isSplitPipe(state.getBlock())) {
            Optional<PipeContents> contents = SegmentGasNetworkRuntime.readPipeContents(level, pos);
            List<Readout> readouts = List.of();
            if (contents.isPresent()) {
                readouts = List.of(readout(contents.get(), GasUnits.LITERS_PER_PIPE));
            }

            return new AirtightPipeContentsPacket(dimension, pos, state, readouts, Optional.empty());
        }

        Direction first = Direction.fromAxisAndDirection(AirtightPipeConnections.inlineAxis(state), AxisDirection.NEGATIVE);
        Optional<PipeContents> lower = SegmentGasNetworkRuntime.readPipeContents(level, pos, first);
        Optional<PipeContents> upper = SegmentGasNetworkRuntime.readPipeContents(level, pos, first.getOpposite());
        if (lower.isEmpty() || upper.isEmpty()) {
            return new AirtightPipeContentsPacket(dimension, pos, state, List.of(), Optional.empty());
        }

        PipeContents low = lower.get();
        PipeContents high = upper.get();
        List<Readout> sides = List.of(readout(low, HALF_PIPE_LITERS), readout(high, HALF_PIPE_LITERS));
        return new AirtightPipeContentsPacket(dimension, pos, state, sides, combinedAmount(low, high));
    }
}
