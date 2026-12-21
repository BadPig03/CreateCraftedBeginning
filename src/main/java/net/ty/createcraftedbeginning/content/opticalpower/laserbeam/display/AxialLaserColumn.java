package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticalSection;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.PortFootprint;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.AxialCut;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record AxialLaserColumn(Direction facing, int range, double from, double to, double distance, boolean port, Stop reason, List<AxialCut> cuts, List<OpticalSection> sections, @Nullable Long window) {
    static final int MAX_CUTS = 1024;

    AxialLaserColumn {
        cuts = List.copyOf(cuts);
        sections = List.copyOf(sections);
    }

    AxialLaserColumn(Direction facing, int range, double from, double to, double distance, boolean port, Stop reason, List<AxialCut> cuts) {
        this(facing, range, from, to, distance, port, reason, cuts, List.of(), null);
    }

    AxialLaserColumn(Direction facing, int range, double to, double distance, boolean port, Stop reason, List<AxialCut> cuts, List<OpticalSection> sections) {
        this(facing, range, 0, to, distance, port, reason, cuts, sections, null);
    }

    static double end(BlockPos first, Direction facing, int start, double distance) {
        Axis axis = facing.getAxis();
        if (axis == Axis.Y) {
            return distance;
        }

        int local = first.get(axis) & 15;
        int blocks = facing.getAxisDirection() == AxisDirection.POSITIVE ? 16 - local : local + 1;
        return Math.min(distance, start + blocks);
    }

    static Map<Long, AxialLaserColumn> splitVisible(StraightLaserBeam beam) {
        StraightLaserHit hit = beam.hit();
        List<AxialCut> cuts = hit.axialCuts();
        BlockPos source = beam.emitter();
        if (cuts.size() > MAX_CUTS) {
            CCBAPI.LOGGER.warn("Withdrawing the axial laser display at {}: {} cuts exceed the snapshot limit of {}.", source, cuts.size(), MAX_CUTS);
            return Map.of();
        }

        PortFootprint light = hit.portLight();
        double distance = light == null ? hit.distance() : light.near();
        Direction facing = beam.facing();
        Map<Long, AxialLaserColumn> spans = new HashMap<>();
        Vec3 origin = Vec3.atCenterOf(source);
        int start = 0;
        do {
            BlockPos first = source.relative(facing, start + 1);
            double end = end(first, facing, start, distance);
            long key = ChunkPos.asLong(first);
            AxialLaserColumn span = new AxialLaserColumn(facing, beam.range(), start, end, distance, hit.port() != null, hit.reason(), cuts, List.of(), key);
            spans.put(key, span);
            if (start == 0) {
                span.addCap(spans, origin, 0);
            }
            if (end == distance) {
                span.addCap(spans, origin, distance);
                break;
            }

            start = (int) end;
        }
        while (start < distance);

        return spans;
    }

    AxialLaserColumn inColumn(long column) {
        return new AxialLaserColumn(facing, range, from, to, distance, port, reason, cuts, sections, column);
    }

    long columnAt(Vec3 origin, double depth) {
        return ChunkPos.asLong(BlockPos.containing(origin.relative(facing, 0.5 + depth)));
    }

    private void addCap(Map<Long, AxialLaserColumn> spans, Vec3 origin, double depth) {
        long owner = columnAt(origin, depth);
        if (spans.containsKey(owner)) {
            return;
        }

        spans.put(owner, inColumn(owner));
    }
}
