package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.createmod.catnip.net.base.ClientboundPacketPayload;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Transmission;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamBoundary.Plane;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record LensLaserColumn(Direction facing, List<Span> spans) implements LaserColumnSpan {
    LensLaserColumn {
        spans = List.copyOf(spans);
    }

    static boolean supports(Transmission first) {
        Transmission leg = first;
        while (leg != null) {
            if (leg.mountedNormal() != null) {
                return false;
            }

            StraightLaserHit hit = leg.end();
            if (hit.reflection() != null) {
                return false;
            }

            leg = hit.transmission();
        }
        return true;
    }

    static Map<Long, LensLaserColumn> split(StraightLaserBeam beam, Transmission first) {
        Map<Long, List<Span>> pieces = new HashMap<>();
        Direction facing = beam.facing();
        Vec3 face = Vec3.atCenterOf(beam.emitter()).relative(facing, 0.5);
        Vec3 direction = beam.direction();
        Vec3 across = beam.transverse();
        double travel = beam.hit().distance();
        double entryWidth = first.profile().widthAt(0);
        BeamTip beamTip = BeamTip.of(beam);
        distribute(pieces, face, facing, new Span(0, travel, entryWidth, entryWidth, new BeamBoundary(BeamTip.at(beamTip.rangeTip(), travel, false), null, true, beamTip.path())));
        Transmission current = first;
        while (current != null) {
            StraightLaserHit hit = current.end();
            BeamWidthProfile profile = current.profile();
            PortBeamEnd port = PortBeamEnd.of(hit, current.light(), face.relative(facing, travel), direction, across, profile, beam.range() - travel);
            double length = port == null ? hit.distance() : port.distance();
            Plane plane = Plane.of(hit, Vec3.ZERO, direction);
            for (BeamWidthProfile.Span span : profile.visualSpans(length)) {
                double from = Math.max(0, span.from());
                double to = Math.min(length, span.to());
                if (to <= from) {
                    continue;
                }

                double end = travel + to;
                boolean atEnd = to == length;
                BeamBoundary boundary = new BeamBoundary(BeamTip.at(beamTip.rangeTip(), end, atEnd && hit.impact() != null), plane, atEnd, beamTip.path());
                distribute(pieces, face, facing, new Span(travel + from, end, profile.visualWidthAt(from), profile.visualWidthAt(to), boundary));
            }
            travel += length;
            current = hit.transmission();
        }
        Map<Long, LensLaserColumn> columns = new HashMap<>();
        pieces.forEach((key, spans) -> columns.put(key, new LensLaserColumn(facing, spans)));
        return columns;
    }

    private static void distribute(Map<Long, List<Span>> pieces, Vec3 face, Direction facing, Span span) {
        double spanStart = span.start();
        double spanEnd = span.end();
        double nearWidth = span.startWidth();
        double farWidth = span.endWidth();
        AABB near = section(face, facing, spanStart, nearWidth);
        AABB far = section(face, facing, spanEnd, farWidth);
        TreeSet<Double> cuts = new TreeSet<>();
        cuts.add(1.0);
        crossings(cuts, near.minX, far.minX);
        crossings(cuts, near.maxX, far.maxX);
        crossings(cuts, near.minZ, far.minZ);
        crossings(cuts, near.maxZ, far.maxZ);
        BeamBoundary spanBoundary = span.boundary();
        byte spanTip = spanBoundary.tip();
        Plane plane = spanBoundary.plane();
        double t = 0;
        for (double next : cuts) {
            double mid = (t + next) / 2;
            int x0 = Mth.floor(Mth.lerp(mid, near.minX, far.minX) / SectionPos.SECTION_SIZE);
            int z0 = Mth.floor(Mth.lerp(mid, near.minZ, far.minZ) / SectionPos.SECTION_SIZE);
            int x1 = Math.max(x0, Mth.ceil(Mth.lerp(mid, near.maxX, far.maxX) / SectionPos.SECTION_SIZE) - 1);
            int z1 = Math.max(z0, Mth.ceil(Mth.lerp(mid, near.maxZ, far.maxZ) / SectionPos.SECTION_SIZE) - 1);
            double start = Mth.lerp(t, spanStart, spanEnd);
            double end = Mth.lerp(next, spanStart, spanEnd);
            double startWidth = Mth.lerp(t, nearWidth, farWidth);
            double endWidth = Mth.lerp(next, nearWidth, farWidth);
            boolean lastPiece = next == 1;
            byte tip = BeamTip.at(spanTip, end, lastPiece && span.cap());
            BeamBoundary boundary = BeamBoundary.piece(spanBoundary.path(), tip, plane, lastPiece && spanBoundary.end(), face.relative(facing, start), startWidth, face.relative(facing, end), endWidth);
            Span piece = new Span(start, end, startWidth, endWidth, boundary);
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    pieces.computeIfAbsent(ChunkPos.asLong(x, z), ignored -> new ArrayList<>()).add(piece);
                }
            }
            t = next;
        }
    }

    private static void crossings(TreeSet<Double> cuts, double a, double b) {
        double high = Math.max(a, b);
        for (double plane = (Math.floor(Math.min(a, b) / SectionPos.SECTION_SIZE) + 1) * SectionPos.SECTION_SIZE; plane < high; plane += SectionPos.SECTION_SIZE) {
            cuts.add((plane - a) / (b - a));
        }
    }

    private static AABB section(Vec3 face, Direction facing, double distance, double width) {
        Vec3 center = face.relative(facing, distance);
        Axis axis = facing.getAxis();
        double half = width / 2;
        AABB bounds = new AABB(center, center);
        return switch (axis) {
            case X -> bounds.inflate(0, half, half);
            case Y -> bounds.inflate(half, 0, half);
            case Z -> bounds.inflate(half, half, 0);
        };
    }

    @Override
    public ClientboundPacketPayload packet(ServerLevel level, long column, BlockPos source, boolean remove) {
        List<Span> outgoing = remove ? List.of() : spans;
        return new LensLaserPacket(level.dimension().location(), source, column, facing, outgoing);
    }

    record Span(double start, double end, double startWidth, double endWidth, BeamBoundary boundary) {
        Span(double start, double end, double startWidth, double endWidth, byte tip) {
            this(start, end, startWidth, endWidth, new BeamBoundary(tip));
        }

        boolean cap() {
            return boundary.tip() == BeamTip.IMPACT;
        }

        AABB clippedSection(Vec3 face, Direction facing, long column, boolean atEnd) {
            AABB box = section(face, facing, atEnd ? end : start, atEnd ? endWidth : startWidth);
            int x = SectionPos.sectionToBlockCoord(ChunkPos.getX(column));
            int z = SectionPos.sectionToBlockCoord(ChunkPos.getZ(column));
            int endX = x + SectionPos.SECTION_SIZE;
            int endZ = z + SectionPos.SECTION_SIZE;
            return new AABB(Mth.clamp(box.minX, x, endX), box.minY, Mth.clamp(box.minZ, z, endZ), Mth.clamp(box.maxX, x, endX), box.maxY, Mth.clamp(box.maxZ, z, endZ));
        }
    }
}
