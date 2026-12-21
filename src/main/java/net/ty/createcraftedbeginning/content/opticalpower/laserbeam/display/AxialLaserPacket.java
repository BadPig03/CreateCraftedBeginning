package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import io.netty.handler.codec.DecoderException;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.AxialCut;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record AxialLaserPacket(BlockPos source, long column, AxialLaserColumn span) implements LaserPiece {
    static final StreamCodec<RegistryFriendlyByteBuf, AxialLaserPacket> STREAM_CODEC = StreamCodec.ofMember(AxialLaserPacket::write, AxialLaserPacket::read);

    private static final int FORMAT = 2;
    private static final int BLOCK = 1;
    private static final int PORT = 2;
    private static final int RANGE = 3;
    private static final int UNLOADED = 4;
    private static final int GRID = 1024;
    private static final double MIN = 0.5 - BeamWidthProfile.ONE_PIXEL.signedWidth() / 2;
    private static final double MAX = 0.5 + BeamWidthProfile.ONE_PIXEL.signedWidth() / 2;
    private static final int MIN_CUT_BYTES = 5;

    AxialLaserPacket {
        source = source.immutable();
    }

    static AxialLaserPacket readVisible(RegistryFriendlyByteBuf buf, long column) {
        AxialLaserPacket packet = read(buf);
        AxialLaserColumn span = packet.span;
        if (column != packet.column) {
            Vec3 origin = Vec3.atCenterOf(packet.source);
            boolean start = span.from() == 0 && span.columnAt(origin, 0) == column;
            boolean end = span.to() == span.distance() && span.columnAt(origin, span.distance()) == column;
            if (!start && !end) {
                throw new DecoderException("Axial laser span does not reach its subscribed column.");
            }
        }
        return new AxialLaserPacket(packet.source, column, span.inColumn(column));
    }

    private static AxialLaserPacket read(RegistryFriendlyByteBuf buf) {
        int format = buf.readUnsignedByte();
        if (format != FORMAT) {
            throw new DecoderException("Unknown axial laser snapshot format: " + format);
        }

        BlockPos source = buf.readBlockPos();
        int terminal = buf.readUnsignedByte();
        Stop reason = switch (terminal) {
            case BLOCK, PORT -> Stop.BLOCK;
            case RANGE -> Stop.RANGE;
            case UNLOADED -> Stop.UNLOADED;
            default -> throw new DecoderException("Invalid axial laser terminal: " + terminal);
        };
        int face = buf.readUnsignedByte();
        int range = buf.readUnsignedByte();
        int start = buf.readUnsignedByte();
        double distance = readScalar(buf, 0);
        if (face > Direction.EAST.get3DDataValue() || range == 0 || range > StraightLaserBeam.MAX_RANGE || !(distance >= 0 && distance <= range) || reason == Stop.RANGE && distance != range) {
            throw new DecoderException("Invalid axial laser direction or extent.");
        }

        Direction facing = Direction.from3DDataValue(face);
        BlockPos first = source.relative(facing, start + 1);
        long column = ChunkPos.asLong(first);
        if (start != 0 && (start >= distance || column == ChunkPos.asLong(first.relative(facing.getOpposite())))) {
            throw new DecoderException("Axial laser span must begin at the source or at a column boundary.");
        }

        int count = buf.readVarInt();
        if (count < 1 || count > AxialLaserColumn.MAX_CUTS || count > buf.readableBytes() / MIN_CUT_BYTES) {
            throw new DecoderException("Invalid axial laser cut count: " + count);
        }

        List<AxialCut> cuts = new ArrayList<>(count);
        double previous = 0;
        for (int i = 0; i < count; i++) {
            double depth = readScalar(buf, 0);
            double minU = readScalar(buf, MIN);
            double minV = readScalar(buf, MIN);
            double maxU = readScalar(buf, MIN);
            double maxV = readScalar(buf, MIN);
            if (!(depth >= previous && depth <= distance && minU >= MIN && minU < maxU && maxU <= MAX && minV >= MIN && minV < maxV && maxV <= MAX)) {
                throw new DecoderException("Invalid axial laser cut at index " + i);
            }

            for (AxialCut cut : cuts) {
                if (cut.minU() < maxU && cut.maxU() > minU && cut.minV() < maxV && cut.maxV() > minV) {
                    throw new DecoderException("Overlapping axial laser cuts at index " + i);
                }
            }
            cuts.add(new AxialCut(depth, minU, minV, maxU, maxV));
            previous = depth;
        }
        if (terminal != RANGE && (terminal == BLOCK) != (previous == distance)) {
            throw new DecoderException("Axial laser cuts disagree with the terminal depth.");
        }

        double end = AxialLaserColumn.end(first, facing, start, distance);
        AxialLaserColumn span = new AxialLaserColumn(facing, range, start, end, distance, terminal == PORT, reason, cuts);
        return new AxialLaserPacket(source, column, span);
    }

    private static double readScalar(RegistryFriendlyByteBuf buf, double origin) {
        int code = buf.readVarInt();
        if (code == 0) {
            return buf.readDouble();
        }

        return origin + (code - 1.0) / GRID;
    }

    private static void writeScalar(RegistryFriendlyByteBuf buf, double origin, double value) {
        int index = (int) ((value - origin) * GRID);
        if (origin + (double) index / GRID == value) {
            buf.writeVarInt(index + 1);
            return;
        }

        buf.writeVarInt(0);
        buf.writeDouble(value);
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeByte(FORMAT);
        buf.writeBlockPos(source);
        int terminal = switch (span.reason()) {
            case BLOCK -> span.port() ? PORT : BLOCK;
            case RANGE -> RANGE;
            case UNLOADED -> UNLOADED;
            default -> throw new IllegalArgumentException("Invalid axial laser terminal: " + span.reason());
        };
        buf.writeByte(terminal);
        buf.writeByte(span.facing().get3DDataValue());
        buf.writeByte(span.range());
        buf.writeByte((int) span.from());
        writeScalar(buf, 0, span.distance());
        buf.writeVarInt(span.cuts().size());
        for (AxialCut cut : span.cuts()) {
            writeScalar(buf, 0, cut.distance());
            writeScalar(buf, MIN, cut.minU());
            writeScalar(buf, MIN, cut.minV());
            writeScalar(buf, MIN, cut.maxU());
            writeScalar(buf, MIN, cut.maxV());
        }
    }
}
