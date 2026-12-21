package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import io.netty.handler.codec.DecoderException;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record LaserPatch(Set<Long> removed, Map<Long, LaserPiece> changed, Set<Long> opened, @Nullable OpticalDelta optical, boolean changeImpact, @Nullable ImpactPacket impact) {
    private static final int MAX_COLUMNS = 4096;
    private static final int STRAIGHT = 1;
    private static final int MIRROR = 2;
    private static final int LENS = 3;
    private static final int FOLDED = 4;
    private static final int AXIAL = 5;

    LaserPatch {
        removed = Set.copyOf(removed);
        changed = Map.copyOf(changed);
        opened = Set.copyOf(opened);
    }

    static LaserPatch between(LaserFrame before, LaserFrame after) {
        Set<Long> removed = new HashSet<>(before.windows());
        removed.removeAll(after.windows());
        for (long key : before.pieces().keySet()) {
            if (!after.pieces().containsKey(key)) {
                removed.add(key);
            }
        }
        Map<Long, LaserPiece> changed = new HashMap<>();
        after.pieces().forEach((key, piece) -> {
            if (!piece.equals(before.pieces().get(key))) {
                changed.put(key, piece);
            }
        });
        Set<Long> opened = new HashSet<>(after.windows());
        opened.removeAll(before.windows());
        OpticalDelta optical = null;
        if (after.optical() != null && !after.optical().equals(before.optical())) {
            optical = OpticalDelta.between(before.optical(), after.optical());
        }
        boolean changeImpact = !Objects.equals(before.impact(), after.impact());
        return new LaserPatch(removed, changed, opened, optical, changeImpact, changeImpact ? after.impact() : null);
    }

    static LaserPatch read(RegistryFriendlyByteBuf buf) {
        Set<Long> removed = readColumns(buf);
        Set<Long> opened = readColumns(buf);
        OpticalDelta optical = buf.readBoolean() ? OpticalDelta.read(buf) : null;
        int count = size(buf);
        Map<Long, LaserPiece> changed = new HashMap<>();
        for (int i = 0; i < count; i++) {
            long column = buf.readLong();
            LaserPiece piece = switch (buf.readUnsignedByte()) {
                case STRAIGHT -> StraightLaserSpanPacket.STREAM_CODEC.decode(buf);
                case MIRROR -> MirrorLaserPacket.STREAM_CODEC.decode(buf);
                case LENS -> LensLaserPacket.STREAM_CODEC.decode(buf);
                case FOLDED -> FoldedLaserPacket.STREAM_CODEC.decode(buf);
                case AXIAL -> AxialLaserPacket.readVisible(buf, column);
                default -> throw new DecoderException("Unknown laser column format.");
            };
            if (changed.put(column, piece) != null) {
                throw new DecoderException("Duplicate laser column.");
            }
        }
        boolean changeImpact = buf.readBoolean();
        ImpactPacket impact = changeImpact && buf.readBoolean() ? ImpactPacket.STREAM_CODEC.decode(buf) : null;
        return new LaserPatch(removed, changed, opened, optical, changeImpact, impact);
    }

    private static Set<Long> readColumns(RegistryFriendlyByteBuf buf) {
        int count = size(buf);
        Set<Long> keys = new HashSet<>();
        for (int i = 0; i < count; i++) {
            if (!keys.add(buf.readLong())) {
                throw new DecoderException("Duplicate laser column key.");
            }
        }
        return keys;
    }

    private static int size(RegistryFriendlyByteBuf buf) {
        int count = buf.readVarInt();
        if (count < 0 || count > MAX_COLUMNS || count > buf.readableBytes() / Long.BYTES) {
            throw new DecoderException("Invalid laser column count: " + count);
        }

        return count;
    }

    void write(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(removed.size());
        removed.forEach(buf::writeLong);
        buf.writeVarInt(opened.size());
        opened.forEach(buf::writeLong);
        buf.writeBoolean(optical != null);
        if (optical != null) {
            optical.write(buf);
        }
        buf.writeVarInt(changed.size());
        changed.forEach((column, piece) -> {
            buf.writeLong(column);
            switch (piece) {
                case StraightLaserSpanPacket packet -> {
                    buf.writeByte(STRAIGHT);
                    StraightLaserSpanPacket.STREAM_CODEC.encode(buf, packet);
                }
                case MirrorLaserPacket packet -> {
                    buf.writeByte(MIRROR);
                    MirrorLaserPacket.STREAM_CODEC.encode(buf, packet);
                }
                case LensLaserPacket packet -> {
                    buf.writeByte(LENS);
                    LensLaserPacket.STREAM_CODEC.encode(buf, packet);
                }
                case FoldedLaserPacket packet -> {
                    buf.writeByte(FOLDED);
                    FoldedLaserPacket.STREAM_CODEC.encode(buf, packet);
                }
                case AxialLaserPacket packet -> {
                    buf.writeByte(AXIAL);
                    AxialLaserPacket.STREAM_CODEC.encode(buf, packet);
                }
            }
        });
        buf.writeBoolean(changeImpact);
        if (changeImpact) {
            buf.writeBoolean(impact != null);
            if (impact != null) {
                ImpactPacket.STREAM_CODEC.encode(buf, impact);
            }
        }
    }

    LaserFrame apply(LaserFrame before) {
        if (removed.isEmpty() && changed.isEmpty() && opened.isEmpty() && optical == null && !changeImpact) {
            return before;
        }

        Map<Long, LaserPiece> pieces = new HashMap<>(before.pieces());
        pieces.keySet().removeAll(removed);
        pieces.putAll(changed);
        Set<Long> windows = new HashSet<>(before.windows());
        windows.removeAll(removed);
        windows.addAll(opened);
        AxialLaserColumn path = before.optical();
        if (optical != null) {
            path = optical.apply(path);
        }
        if (!windows.isEmpty() && (path == null || !pieces.isEmpty()) || windows.size() + pieces.size() > MAX_COLUMNS) {
            throw new DecoderException("Inconsistent laser subscription.");
        }

        return new LaserFrame(pieces, windows, windows.isEmpty() ? null : path, changeImpact ? impact : before.impact());
    }
}
