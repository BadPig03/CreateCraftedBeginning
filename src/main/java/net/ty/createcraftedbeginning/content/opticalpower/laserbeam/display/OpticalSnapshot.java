package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import io.netty.handler.codec.DecoderException;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticalSection;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticalSection.End;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticalSection.Patch;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class OpticalSnapshot {
    static final int MAX_SECTIONS = 256;
    static final int MAX_VERTICES = 8192;
    static final double TOLERANCE = 1.0E-7;
    private static final double WORLD_LIMIT = 30000000;
    private static final int HAS_EXIT = 1;
    private static final int HAS_BLOCKERS = 2;
    private static final int VALID_FLAGS = HAS_EXIT | HAS_BLOCKERS;
    private static final int MIN_POLYGON_VERTICES = 3;
    private static final int VERTEX_BYTES = 3 * Double.BYTES;
    private static final double MAX_ABS_WIDTH = 1024;
    private static final double MAX_ABS_SLOPE = 1024;
    private static final int BLOCKER_GRID = 16;
    private static final int BLOCKER_VERTICES = 2;
    private static final int MIN_BLOCKER_BYTES = 6;
    private static final End[] ENDS = End.values();

    private OpticalSnapshot() {
    }

    static Map<Long, AxialLaserColumn> split(StraightLaserBeam beam) {
        List<OpticalSection> path = beam.hit().opticalSections();
        int vertices = 0;
        for (OpticalSection section : path) {
            vertices += vertices(section);
        }
        if (path.size() > MAX_SECTIONS || vertices > MAX_VERTICES) {
            CCBAPI.LOGGER.warn("Withdrawing oversized laser display at {}: {} sections, {} vertices.", beam.emitter(), path.size(), vertices);
            return Map.of();
        }

        AxialLaserColumn span = column(beam.facing(), beam.range(), path);
        Map<Long, AxialLaserColumn> columns = new HashMap<>();
        for (int index = 0; index < path.size(); index++) {
            OpticalEnvelope envelope = OpticalEnvelope.of(path, index, beam.range());
            int x0 = SectionPos.blockToSectionCoord(envelope.minX());
            int x1 = SectionPos.blockToSectionCoord(envelope.maxX());
            int z0 = SectionPos.blockToSectionCoord(envelope.minZ());
            int z1 = SectionPos.blockToSectionCoord(envelope.maxZ());
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    if (!envelope.intersects(x, z)) {
                        continue;
                    }

                    columns.put(ChunkPos.asLong(x, z), span);
                }
            }
        }
        return columns;
    }

    static AxialLaserColumn column(Direction facing, int range, List<OpticalSection> path) {
        OpticalSection last = path.getLast();
        Stop reason = Stop.BLOCK;
        boolean port = false;
        for (Patch patch : last.patches()) {
            switch (patch.end()) {
                case PORT -> port = true;
                case RANGE -> reason = Stop.RANGE;
                case UNLOADED -> reason = Stop.UNLOADED;
            }
        }
        double length = last.travel() + last.distance();
        return new AxialLaserColumn(facing, range, length, length, port, reason, List.of(), path);
    }

    static void writeSection(RegistryFriendlyByteBuf buf, OpticalSection section) {
        Vec3 start = section.start();
        Vec3 exit = section.exit();
        List<AABB> blockers = section.blockers();
        buf.writeVec3(start);
        buf.writeVec3(section.direction());
        buf.writeVec3(section.transverse());
        buf.writeDouble(section.profile().signedWidth());
        buf.writeDouble(section.profile().slope());
        buf.writeDouble(section.distance());
        int flags = exit == null ? 0 : HAS_EXIT;
        buf.writeByte(blockers.isEmpty() ? flags : flags | HAS_BLOCKERS);
        if (exit != null) {
            buf.writeVec3(exit);
        }
        buf.writeVarInt(section.patches().size());
        for (Patch patch : section.patches()) {
            buf.writeByte(patch.end().ordinal());
            buf.writeVarInt(patch.vertices().size());
            for (Vec3 vertex : patch.vertices()) {
                buf.writeVec3(vertex);
            }
        }
        if (blockers.isEmpty()) {
            return;
        }

        buf.writeVarInt(blockers.size());
        for (AABB box : blockers) {
            writeBound(buf, start.x, box.minX);
            writeBound(buf, start.y, box.minY);
            writeBound(buf, start.z, box.minZ);
            writeBound(buf, start.x, box.maxX);
            writeBound(buf, start.y, box.maxY);
            writeBound(buf, start.z, box.maxZ);
        }
    }

    static int vertices(OpticalSection section) {
        int total = section.blockers().size() * BLOCKER_VERTICES;
        for (Patch patch : section.patches()) {
            total += patch.vertices().size();
        }
        return total;
    }

    static OpticalSection readSection(RegistryFriendlyByteBuf buf, int range, int i, int count, double travel, @Nullable Vec3 entrance, int budget) {
        Vec3 start = buf.readVec3();
        if (!(Math.abs(start.x) <= WORLD_LIMIT && Math.abs(start.z) <= WORLD_LIMIT && Math.abs(start.y) <= WORLD_LIMIT && travel >= 0 && travel <= range + TOLERANCE)) {
            throw new DecoderException("Invalid projected laser origin or travel.");
        }

        Vec3 direction = unit(buf);
        Vec3 transverse = unit(buf);
        double width = buf.readDouble();
        double slope = buf.readDouble();
        double distance = buf.readDouble();
        int flags = buf.readUnsignedByte();
        if ((flags & ~VALID_FLAGS) != 0) {
            throw new DecoderException("Invalid optical section flags: " + flags);
        }

        Vec3 exit = (flags & HAS_EXIT) != 0 ? unit(buf) : null;
        int size = buf.readVarInt();
        if (Math.abs(direction.dot(transverse)) > TOLERANCE || !(distance >= 0 && distance + travel <= range + TOLERANCE) || !(Math.abs(width) <= MAX_ABS_WIDTH && Math.abs(slope) <= MAX_ABS_SLOPE) || (exit == null) != (i == count - 1) || size < 1 || size > budget / MIN_POLYGON_VERTICES) {
            throw new DecoderException("Invalid clipped optical section " + i);
        }

        List<Patch> patches = new ArrayList<>(size);
        boolean hasJoint = false;
        for (int j = 0; j < size; j++) {
            int type = buf.readUnsignedByte();
            int n = buf.readVarInt();
            if (type >= ENDS.length || n < MIN_POLYGON_VERTICES || n > budget || n > buf.readableBytes() / VERTEX_BYTES) {
                throw new DecoderException("Invalid optical polygon header.");
            }
            End end = ENDS[type];
            if (exit != null && (end == End.RANGE || end == End.UNLOADED)) {
                throw new DecoderException("Optical polygon does not match the section boundary.");
            }

            hasJoint |= end == End.JOINT;
            budget -= n;
            List<Vec3> vertices = new ArrayList<>(n);
            for (int k = 0; k < n; k++) {
                Vec3 vertex = buf.readVec3();
                if (!(Math.abs(vertex.x) <= 0.5 + TOLERANCE && Math.abs(vertex.y) <= 0.5 + TOLERANCE && vertex.z >= 0 && vertex.z + travel <= range + TOLERANCE)) {
                    throw new DecoderException("Invalid optical vertex.");
                }
                vertices.add(vertex);
            }
            patches.add(new Patch(vertices, end));
        }
        if (hasJoint == (exit == null)) {
            throw new DecoderException("Optical joint does not match the section exit.");
        }

        List<AABB> blockers = List.of();
        if ((flags & HAS_BLOCKERS) != 0) {
            int n = buf.readVarInt();
            if (n < 1 || n > budget / BLOCKER_VERTICES || n > buf.readableBytes() / MIN_BLOCKER_BYTES) {
                throw new DecoderException("Invalid laser blocker count: " + n);
            }

            blockers = new ArrayList<>(n);
            for (int j = 0; j < n; j++) {
                double x0 = readBound(buf, start.x);
                double y0 = readBound(buf, start.y);
                double z0 = readBound(buf, start.z);
                double x1 = readBound(buf, start.x);
                double y1 = readBound(buf, start.y);
                double z1 = readBound(buf, start.z);
                if (!(x0 < x1 && y0 < y1 && z0 < z1)) {
                    throw new DecoderException("Invalid laser blocker bounds at index " + j);
                }

                blockers.add(new AABB(x0, y0, z0, x1, y1, z1));
            }
        }
        return new OpticalSection(start, direction, transverse, new BeamWidthProfile(width, slope), travel, distance, entrance, exit, patches, blockers);
    }

    static Vec3 unit(RegistryFriendlyByteBuf buf) {
        Vec3 vector = buf.readVec3();
        if (!(Math.abs(vector.lengthSqr() - 1) <= TOLERANCE)) {
            throw new DecoderException("Invalid optical basis.");
        }
        return vector;
    }

    private static void writeBound(RegistryFriendlyByteBuf buf, double origin, double offset) {
        double base = Math.floor(origin) - origin;
        int pixel = (int) Math.rint((offset - base) * BLOCKER_GRID);
        if (Double.compare(base + (double) pixel / BLOCKER_GRID, offset) != 0) {
            buf.writeVarInt(0);
            buf.writeDouble(offset);
            return;
        }

        buf.writeVarInt((pixel << 1 ^ pixel >> 31) + 1);
    }

    private static double readBound(RegistryFriendlyByteBuf buf, double origin) {
        int code = buf.readVarInt();
        if (code < 0 || code == 0 && buf.readableBytes() < Double.BYTES) {
            throw new DecoderException("Invalid laser blocker coordinate code: " + code);
        }

        int encoded = code - 1;
        int pixel = encoded >>> 1 ^ -(encoded & 1);
        double offset = code == 0 ? buf.readDouble() : Math.floor(origin) - origin + (double) pixel / BLOCKER_GRID;
        if (!(Math.abs(offset) <= WORLD_LIMIT)) {
            throw new DecoderException("Invalid laser blocker offset: " + offset);
        }

        return offset;
    }
}
