package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import io.netty.handler.codec.DecoderException;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticalSection;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record OpticalDelta(Direction facing, int range, int count, Map<Integer, OpticalSection> edits) {
    OpticalDelta {
        edits = Map.copyOf(edits);
    }

    static OpticalDelta between(@Nullable AxialLaserColumn previous, AxialLaserColumn next) {
        List<OpticalSection> old = previous == null ? List.of() : previous.sections();
        List<OpticalSection> sections = next.sections();
        Map<Integer, OpticalSection> edits = new HashMap<>();
        for (int i = 0; i < sections.size(); i++) {
            OpticalSection section = sections.get(i);
            if (i >= old.size() || !old.get(i).equals(section)) {
                edits.put(i, section);
            }
        }
        return new OpticalDelta(next.facing(), next.range(), sections.size(), edits);
    }

    static OpticalDelta read(RegistryFriendlyByteBuf buf) {
        int face = buf.readUnsignedByte();
        int range = buf.readUnsignedByte();
        int count = buf.readVarInt();
        int size = buf.readVarInt();
        if (face > Direction.EAST.get3DDataValue() || range < 1 || range > StraightLaserBeam.MAX_RANGE || count < 1 || count > OpticalSnapshot.MAX_SECTIONS || size < 0 || size > count) {
            throw new DecoderException("Invalid optical delta header.");
        }

        int budget = OpticalSnapshot.MAX_VERTICES;
        Map<Integer, OpticalSection> edits = new HashMap<>();
        for (int i = 0; i < size; i++) {
            int index = buf.readVarInt();
            if (index < 0 || index >= count || edits.containsKey(index)) {
                throw new DecoderException("Invalid optical delta index: " + index);
            }

            double travel = buf.readDouble();
            Vec3 entrance = buf.readBoolean() ? OpticalSnapshot.unit(buf) : null;
            OpticalSection section = OpticalSnapshot.readSection(buf, range, index, count, travel, entrance, budget);
            budget -= OpticalSnapshot.vertices(section);
            edits.put(index, section);
        }
        return new OpticalDelta(Direction.from3DDataValue(face), range, count, edits);
    }

    void write(RegistryFriendlyByteBuf buf) {
        buf.writeByte(facing.get3DDataValue());
        buf.writeByte(range);
        buf.writeVarInt(count);
        buf.writeVarInt(edits.size());
        edits.forEach((index, section) -> {
            buf.writeVarInt(index);
            buf.writeDouble(section.travel());
            buf.writeBoolean(section.entrance() != null);
            if (section.entrance() != null) {
                buf.writeVec3(section.entrance());
            }
            OpticalSnapshot.writeSection(buf, section);
        });
    }

    AxialLaserColumn apply(@Nullable AxialLaserColumn previous) {
        List<OpticalSection> old = previous == null ? List.of() : previous.sections();
        List<OpticalSection> sections = new ArrayList<>(count);
        int budget = OpticalSnapshot.MAX_VERTICES;
        Vec3 expected = null;
        Vec3 entrance = null;
        double travel = 0;
        for (int i = 0; i < count; i++) {
            OpticalSection section = edits.get(i);
            if (section == null && i < old.size()) {
                section = old.get(i);
            }
            if (section == null || !Objects.equals(section.entrance(), entrance) || (section.exit() == null) != (i == count - 1) || Math.abs(section.travel() - travel) > OpticalSnapshot.TOLERANCE || expected != null && section.start().distanceToSqr(expected) > OpticalSnapshot.TOLERANCE * OpticalSnapshot.TOLERANCE) {
                throw new DecoderException("Broken optical delta seam: " + i);
            }

            budget -= OpticalSnapshot.vertices(section);
            travel += section.distance();
            if (budget < 0 || travel > range + OpticalSnapshot.TOLERANCE) {
                throw new DecoderException("Optical delta exceeds the path budget.");
            }

            entrance = section.exit();
            expected = section.start().add(section.direction().scale(section.distance()));
            sections.add(section);
        }
        return OpticalSnapshot.column(facing, range, sections);
    }
}
