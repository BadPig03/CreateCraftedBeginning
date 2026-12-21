package net.ty.createcraftedbeginning.content.end.endwarpgate;

import net.createmod.catnip.net.base.ClientboundPacketPayload;
import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.ty.createcraftedbeginning.registry.CCBPackets;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record EndWarpGateClosingPacket(ResourceLocation dimension, BlockPos origin, BlockPos end) implements ClientboundPacketPayload {
    public static final StreamCodec<RegistryFriendlyByteBuf, EndWarpGateClosingPacket> STREAM_CODEC = StreamCodec.composite(ResourceLocation.STREAM_CODEC, EndWarpGateClosingPacket::dimension, BlockPos.STREAM_CODEC, EndWarpGateClosingPacket::origin, BlockPos.STREAM_CODEC, EndWarpGateClosingPacket::end, EndWarpGateClosingPacket::new);
    private static final int RANGE_SQUARED = 2304;

    static void send(ServerLevel level, Gate gate) {
        BlockPos end = gate.at(gate.width() - 1, gate.height() - 1);
        EndWarpGateClosingPacket packet = new EndWarpGateClosingPacket(level.dimension().location(), gate.origin(), end);
        Vec3 center = packet.center();
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(center) > RANGE_SQUARED) {
                continue;
            }

            CatnipServices.NETWORK.sendToClient(player, packet);
        }
    }

    private Vec3 center() {
        return origin.getCenter().lerp(end.getCenter(), 0.5);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void handle(LocalPlayer player) {
        Level level = player.level();
        if (!level.dimension().location().equals(dimension)) {
            return;
        }

        EndWarpGateClientEvents.scatter(level, center(), end.subtract(origin));
    }

    @Override
    public PacketTypeProvider getTypeProvider() {
        return CCBPackets.END_WARP_GATE_CLOSING;
    }
}
