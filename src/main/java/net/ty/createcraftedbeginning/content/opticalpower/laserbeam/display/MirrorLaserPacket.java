package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import io.netty.handler.codec.DecoderException;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.MirrorLaserColumn.Span;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class MirrorLaserPacket implements LaserPiece {
    static final StreamCodec<RegistryFriendlyByteBuf, MirrorLaserPacket> STREAM_CODEC = StreamCodec.ofMember(MirrorLaserPacket::write, MirrorLaserPacket::read);

    private final ResourceLocation dimension;
    private final BlockPos source;
    private final long column;
    private final List<Span> spans;
    private final boolean mountedDirect;

    MirrorLaserPacket(ResourceLocation dimension, BlockPos source, long column, List<Span> spans, boolean mountedDirect) {
        this.dimension = dimension;
        this.source = source;
        this.column = column;
        this.spans = List.copyOf(spans);
        this.mountedDirect = mountedDirect;
    }

    private static MirrorLaserPacket read(RegistryFriendlyByteBuf buf) {
        ResourceLocation dimension = buf.readResourceLocation();
        BlockPos source = buf.readBlockPos();
        long column = buf.readLong();
        int header = buf.readVarInt();
        boolean mountedDirect = header < 0;
        int count = mountedDirect ? ~header : header;
        int remainingBytes = buf.readableBytes();
        int maxSpans = remainingBytes / 82;
        if (count > maxSpans) {
            throw new DecoderException("Mirror laser span count must be at most " + maxSpans + " for " + remainingBytes + " remaining bytes; got " + count + '.');
        }

        List<Span> spans = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            spans.add(new Span(buf.readVec3(), buf.readVec3(), buf.readVec3(), buf.readDouble(), BeamBoundary.read(buf), buf.readBoolean()));
        }
        return new MirrorLaserPacket(dimension, source, column, spans, mountedDirect);
    }

    @Override
    public boolean equals(@Nullable Object other) {
        return other instanceof MirrorLaserPacket packet && column == packet.column && mountedDirect == packet.mountedDirect && Objects.equals(dimension, packet.dimension) && Objects.equals(source, packet.source) && spans.equals(packet.spans);
    }

    @Override
    public int hashCode() {
        return Objects.hash(dimension, source, column, spans, mountedDirect);
    }

    @Override
    public String toString() {
        return "MirrorLaserPacket[dimension=" + dimension + ", source=" + source + ", column=" + column + ", spans=" + spans + ", mountedDirect=" + mountedDirect + ']';
    }

    public ResourceLocation dimension() {
        return dimension;
    }

    public BlockPos source() {
        return source;
    }

    public long column() {
        return column;
    }

    public boolean mountedDirect() {
        return mountedDirect;
    }

    List<Span> spans() {
        return spans;
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeResourceLocation(dimension);
        buf.writeBlockPos(source);
        buf.writeLong(column);
        int count = spans.size();
        buf.writeVarInt(mountedDirect ? ~count : count);
        for (Span span : spans) {
            buf.writeVec3(span.start());
            buf.writeVec3(span.end());
            buf.writeVec3(span.transverse());
            buf.writeDouble(span.travel());
            span.boundary().write(buf);
            buf.writeBoolean(span.reflected());
        }
    }
}
