package net.ty.createcraftedbeginning.content.airtights.teslaturbine;

import io.netty.buffer.ByteBuf;
import net.createmod.catnip.net.base.ServerboundPacketPayload;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.ty.createcraftedbeginning.registry.CCBPackets;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record TeslaTurbineNozzlePressureRequest(ResourceLocation dimension, BlockPos pos) implements ServerboundPacketPayload {
    public static final StreamCodec<ByteBuf, TeslaTurbineNozzlePressureRequest> STREAM_CODEC = StreamCodec.composite(ResourceLocation.STREAM_CODEC, TeslaTurbineNozzlePressureRequest::dimension, BlockPos.STREAM_CODEC, TeslaTurbineNozzlePressureRequest::pos, TeslaTurbineNozzlePressureRequest::new);

    @Override
    public void handle(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (!level.dimension().location().equals(dimension) || !player.canInteractWithBlock(pos, 0) || !level.isLoaded(pos)) {
            return;
        }

        BlockEntity entity = level.getBlockEntity(pos);
        if (!(entity instanceof TeslaTurbineNozzleBlockEntity nozzle)) {
            return;
        }

        player.connection.send(ClientboundBlockEntityDataPacket.create(nozzle));
    }

    @Override
    public PacketTypeProvider getTypeProvider() {
        return CCBPackets.TESLA_TURBINE_NOZZLE_PRESSURE_REQUEST;
    }
}
