package net.ty.createcraftedbeginning.content.airtights.gasfilter;

import net.createmod.catnip.net.base.ServerboundPacketPayload;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.ty.createcraftedbeginning.registry.CCBPackets;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record GasFilterScreenPacket(int containerId, Action action) implements ServerboundPacketPayload {
    public static final StreamCodec<RegistryFriendlyByteBuf, GasFilterScreenPacket> STREAM_CODEC = StreamCodec.of((buffer, packet) -> {
        buffer.writeVarInt(packet.containerId);
        buffer.writeEnum(packet.action);
    }, buffer -> new GasFilterScreenPacket(buffer.readVarInt(), buffer.readEnum(Action.class)));

    @Override
    public void handle(ServerPlayer player) {
        if (!(player.containerMenu instanceof GasFilterMenu menu) || menu.containerId != containerId || !menu.stillValid(player)) {
            return;
        }

        menu.applyAction(action);
    }

    @Override
    public PacketTypeProvider getTypeProvider() {
        return CCBPackets.GAS_FILTER_SCREEN;
    }

    enum Action {
        WHITELIST,
        BLACKLIST,
        RESPECT_DATA,
        IGNORE_DATA,
        CLEAR
    }
}
