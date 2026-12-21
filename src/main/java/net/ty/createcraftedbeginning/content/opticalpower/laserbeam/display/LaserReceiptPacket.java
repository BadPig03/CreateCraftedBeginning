package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.createmod.catnip.net.base.ServerboundPacketPayload;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserRuntime;
import net.ty.createcraftedbeginning.registry.CCBPackets;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record LaserReceiptPacket(long session, long sequence, @Nullable BlockPos missing) implements ServerboundPacketPayload {
    public static final StreamCodec<RegistryFriendlyByteBuf, LaserReceiptPacket> STREAM_CODEC = StreamCodec.ofMember(LaserReceiptPacket::write, buf -> new LaserReceiptPacket(buf.readVarLong(), buf.readVarLong(), buf.readBoolean() ? buf.readBlockPos() : null));

    @Override
    public void handle(ServerPlayer player) {
        StraightLaserRuntime.received(player, this);
    }

    @Override
    public PacketTypeProvider getTypeProvider() {
        return CCBPackets.LASER_RECEIPT;
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeVarLong(session);
        buf.writeVarLong(sequence);
        buf.writeBoolean(missing != null);
        if (missing != null) {
            buf.writeBlockPos(missing);
        }
    }
}
