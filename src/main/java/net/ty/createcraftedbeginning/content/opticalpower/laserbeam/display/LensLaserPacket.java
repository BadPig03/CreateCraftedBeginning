package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import io.netty.handler.codec.DecoderException;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.LensLaserColumn.Span;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record LensLaserPacket(ResourceLocation dimension, BlockPos source, long column, Direction facing, List<Span> spans) implements LaserPiece {
    static final StreamCodec<RegistryFriendlyByteBuf, LensLaserPacket> STREAM_CODEC = StreamCodec.ofMember(LensLaserPacket::write, LensLaserPacket::read);

    LensLaserPacket {
        spans = List.copyOf(spans);
    }

    private static LensLaserPacket read(RegistryFriendlyByteBuf buf) {
        ResourceLocation dimension = buf.readResourceLocation();
        BlockPos source = buf.readBlockPos();
        long column = buf.readLong();
        Direction facing = buf.readEnum(Direction.class);
        int count = buf.readVarInt();
        int remainingBytes = buf.readableBytes();
        int maxSpans = remainingBytes / 33;
        if (count < 0 || count > maxSpans) {
            throw new DecoderException("Lens laser span count must be between 0 and " + maxSpans + " for " + remainingBytes + " remaining bytes; got " + count + '.');
        }

        List<Span> spans = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            spans.add(new Span(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), BeamBoundary.read(buf)));
        }
        return new LensLaserPacket(dimension, source, column, facing, spans);
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeResourceLocation(dimension);
        buf.writeBlockPos(source);
        buf.writeLong(column);
        buf.writeEnum(facing);
        buf.writeCollection(spans, (out, span) -> {
            out.writeDouble(span.start());
            out.writeDouble(span.end());
            out.writeDouble(span.startWidth());
            out.writeDouble(span.endWidth());
            span.boundary().write(out);
        });
    }
}
