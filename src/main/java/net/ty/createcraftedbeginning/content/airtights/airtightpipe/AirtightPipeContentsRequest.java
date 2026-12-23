package net.ty.createcraftedbeginning.content.airtights.airtightpipe;

import io.netty.buffer.ByteBuf;
import net.createmod.catnip.net.base.ServerboundPacketPayload;
import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.GasUnits;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AirtightPipeContentsPacket.Readout;
import net.ty.createcraftedbeginning.foundation.BoundedMath;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.gas.network.segment.SegmentGasNetworkRuntime;
import net.ty.createcraftedbeginning.registry.CCBPackets;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Optional;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record AirtightPipeContentsRequest(ResourceLocation dimension, BlockPos pos) implements ServerboundPacketPayload {
    public static final StreamCodec<ByteBuf, AirtightPipeContentsRequest> STREAM_CODEC = StreamCodec.composite(ResourceLocation.STREAM_CODEC, AirtightPipeContentsRequest::dimension, BlockPos.STREAM_CODEC, AirtightPipeContentsRequest::pos, AirtightPipeContentsRequest::new);

    @Override
    public void handle(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (!level.dimension().location().equals(dimension) || !player.canInteractWithBlock(pos, 0) || !level.isLoaded(pos)) {
            return;
        }

        BlockEntity entity = level.getBlockEntity(pos);
        if (!(entity instanceof AirtightPipeBlockEntity)) {
            return;
        }

        Optional<Readout> readout = SegmentGasNetworkRuntime.readPipeContents(level, pos).map(contents -> {
            GasStack gas = contents.gas();
            if (gas.isEmpty()) {
                return new Readout(CCBLang.translateDirect("gui.gas_container.empty"), 0, false);
            }

            long amountGu = BoundedMath.saturatedMultiplyDivideNonNegative(gas.getAmount(), GasUnits.LITERS_PER_PIPE, contents.volumeLiters());
            return new Readout(gas.getHoverName(), amountGu, amountGu == 0);
        });
        CatnipServices.NETWORK.sendToClient(player, new AirtightPipeContentsPacket(dimension, pos, readout));
    }

    @Override
    public PacketTypeProvider getTypeProvider() {
        return CCBPackets.AIRTIGHT_PIPE_CONTENTS_REQUEST;
    }
}
