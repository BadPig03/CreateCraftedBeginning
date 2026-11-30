package net.ty.createcraftedbeginning.gas.visual;

import io.netty.buffer.ByteBuf;
import net.createmod.catnip.net.base.ClientboundPacketPayload;
import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import net.ty.createcraftedbeginning.registry.CCBPackets;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Optional;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record OpenPipeOutlinePacket(ResourceLocation dimension, BlockPos pos, @Nullable Direction face, Optional<Integer> releaseColor, long pressurePa, long amount) implements ClientboundPacketPayload {
    private static final StreamCodec<ByteBuf, Direction> FACE_CODEC = ByteBufCodecs.optional(Direction.STREAM_CODEC).map(face -> face.orElse(null), Optional::ofNullable);
    public static final StreamCodec<ByteBuf, OpenPipeOutlinePacket> STREAM_CODEC = StreamCodec.composite(ResourceLocation.STREAM_CODEC, OpenPipeOutlinePacket::dimension, BlockPos.STREAM_CODEC, OpenPipeOutlinePacket::pos, FACE_CODEC, OpenPipeOutlinePacket::face, ByteBufCodecs.optional(ByteBufCodecs.INT), OpenPipeOutlinePacket::releaseColor, ByteBufCodecs.VAR_LONG, OpenPipeOutlinePacket::pressurePa, ByteBufCodecs.VAR_LONG, OpenPipeOutlinePacket::amount, OpenPipeOutlinePacket::new);

    public static void send(ServerLevel level, BlockPos pos, @Nullable Direction face, Optional<Integer> releaseColor, long pressurePa, long amount) {
        OpenPipeOutlinePacket packet = new OpenPipeOutlinePacket(level.dimension().location(), pos, face, releaseColor, pressurePa, amount);
        CatnipServices.NETWORK.sendToClientsAround(level, SubLevelBridge.resolve(level, pos).blockPos(), 32, packet);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void handle(LocalPlayer player) {
        OpenPipeOutlineRenderer.receive(player, this);
    }

    @Override
    public PacketTypeProvider getTypeProvider() {
        return CCBPackets.OPEN_PIPE_OUTLINE;
    }
}
