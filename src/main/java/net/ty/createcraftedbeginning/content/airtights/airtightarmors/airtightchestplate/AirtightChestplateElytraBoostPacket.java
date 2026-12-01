package net.ty.createcraftedbeginning.content.airtights.airtightarmors.airtightchestplate;

import io.netty.buffer.ByteBuf;
import net.createmod.catnip.net.base.ServerboundPacketPayload;
import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.airtights.airtightarmors.airtightchestplate.upgrades.ElytraUpgrade;
import net.ty.createcraftedbeginning.registry.CCBPackets;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record AirtightChestplateElytraBoostPacket(int requestId) implements ServerboundPacketPayload {
    public static final StreamCodec<ByteBuf, AirtightChestplateElytraBoostPacket> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(AirtightChestplateElytraBoostPacket::new, AirtightChestplateElytraBoostPacket::requestId);

    @Override
    public void handle(ServerPlayer player) {
        float multiplier = ElytraUpgrade.tryApplySpeedBoost(player);
        Vec3 movement = multiplier > 0 ? player.getDeltaMovement() : player.getKnownMovement();
        CatnipServices.NETWORK.sendToClient(player, new AirtightChestplateBoostReplyPacket(requestId, multiplier, movement));
    }

    @Override
    public PacketTypeProvider getTypeProvider() {
        return CCBPackets.AIRTIGHT_BOOST_ELYTRA;
    }
}
