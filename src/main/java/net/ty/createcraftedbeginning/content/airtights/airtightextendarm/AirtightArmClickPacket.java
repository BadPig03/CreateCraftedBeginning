package net.ty.createcraftedbeginning.content.airtights.airtightextendarm;

import io.netty.buffer.ByteBuf;
import net.createmod.catnip.net.base.ServerboundPacketPayload;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.ty.createcraftedbeginning.registry.CCBPackets;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record AirtightArmClickPacket(boolean starting) implements ServerboundPacketPayload {
    public static final StreamCodec<ByteBuf, AirtightArmClickPacket> STREAM_CODEC = ByteBufCodecs.BOOL.map(AirtightArmClickPacket::new, AirtightArmClickPacket::starting);

    @Override
    public void handle(ServerPlayer player) {
        if (!starting) {
            AirtightArmInteractions.finish(player);
            return;
        }

        AirtightArmInteractions.begin(player);
    }

    @Override
    public PacketTypeProvider getTypeProvider() {
        return CCBPackets.AIRTIGHT_ARM_CLICK;
    }
}
