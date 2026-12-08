package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.createmod.catnip.net.base.ClientboundPacketPayload;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.ty.createcraftedbeginning.registry.CCBPackets;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record StraightLaserSpanPacket(ResourceLocation dimension, BlockPos source, Direction facing, short start, short end, BeamBoundary boundary) implements ClientboundPacketPayload {
    public static final StreamCodec<RegistryFriendlyByteBuf, StraightLaserSpanPacket> STREAM_CODEC = StreamCodec.composite(ResourceLocation.STREAM_CODEC, StraightLaserSpanPacket::dimension, BlockPos.STREAM_CODEC, StraightLaserSpanPacket::source, Direction.STREAM_CODEC, StraightLaserSpanPacket::facing, ByteBufCodecs.SHORT, StraightLaserSpanPacket::start, ByteBufCodecs.SHORT, StraightLaserSpanPacket::end, BeamBoundary.CODEC, StraightLaserSpanPacket::boundary, StraightLaserSpanPacket::new);

    StraightLaserSpanPacket(ResourceLocation dimension, BlockPos source, Direction facing, short start, short end, byte tip) {
        this(dimension, source, facing, start, end, new BeamBoundary(tip));
    }

    static StraightLaserSpanPacket of(ServerLevel level, BlockPos source, StraightLaserSpan span, boolean remove) {
        ResourceLocation dimension = level.dimension().location();
        Direction facing = span.facing();
        short start = (short) span.start();
        if (remove) {
            return new StraightLaserSpanPacket(dimension, source, facing, start, (short) 0, BeamTip.NONE);
        }

        return new StraightLaserSpanPacket(dimension, source, facing, start, (short) span.end(), span.boundary());
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void handle(LocalPlayer player) {
        if (!(player.level() instanceof ClientLevel level) || !level.dimension().location().equals(dimension)) {
            return;
        }

        StraightLaserRenderer.receive(level, this);
    }

    @Override
    public PacketTypeProvider getTypeProvider() {
        return CCBPackets.STRAIGHT_LASER_SPAN;
    }

    public byte tip() {
        return boundary.tip();
    }

    public boolean cap() {
        return tip() == BeamTip.IMPACT;
    }

    long column() {
        return ChunkPos.asLong(source.relative(facing, 1 + start / 16));
    }
}
