package net.ty.createcraftedbeginning.content.opticalpower.amethystmirror;

import net.createmod.catnip.net.base.ServerboundPacketPayload;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.registry.CCBPackets;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record AmethystMirrorSelectionPacket(ResourceLocation dimension, BlockPos pos, @Nullable Vec3 point) implements ServerboundPacketPayload {
    public static final StreamCodec<RegistryFriendlyByteBuf, AmethystMirrorSelectionPacket> STREAM_CODEC = StreamCodec.of((buffer, packet) -> {
        buffer.writeResourceLocation(packet.dimension);
        buffer.writeBlockPos(packet.pos);
        Vec3 point = packet.point;
        buffer.writeBoolean(point != null);
        if (point == null) {
            return;
        }

        buffer.writeVec3(point);
    }, buffer -> new AmethystMirrorSelectionPacket(buffer.readResourceLocation(), buffer.readBlockPos(), buffer.readNullable(FriendlyByteBuf::readVec3)));

    public AmethystMirrorSelectionPacket {
        pos = pos.immutable();
    }

    @Override
    public void handle(ServerPlayer player) {
        if (!player.serverLevel().dimension().location().equals(dimension)) {
            return;
        }

        if (point != null) {
            AmethystMirrorAimSelection.begin(player, pos, point);
            return;
        }

        AmethystMirrorAimSelection.end(player);
    }

    @Override
    public PacketTypeProvider getTypeProvider() {
        return CCBPackets.AMETHYST_MIRROR_SELECTION;
    }
}
