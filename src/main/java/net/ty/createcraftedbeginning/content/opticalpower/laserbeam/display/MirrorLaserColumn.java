package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.createmod.catnip.net.base.ClientboundPacketPayload;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Reflection;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamBoundary.Plane;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record MirrorLaserColumn(List<Span> spans, boolean mountedDirect) implements LaserColumnSpan {
    MirrorLaserColumn {
        spans = List.copyOf(spans);
    }

    static Map<Long, MirrorLaserColumn> split(StraightLaserBeam beam) {
        Map<Long, List<Span>> pieces = new HashMap<>();
        Vec3 face = beam.start();
        StraightLaserHit firstHit = beam.hit();
        Vec3 turn = firstHit.center();
        Vec3 transverse = beam.transverse();
        boolean mounted = beam.mounted() != null;
        if (!mounted && firstHit.port() != null) {
            PortBeamEnd port = PortBeamEnd.of(firstHit, null, face, beam.direction(), transverse, BeamWidthProfile.ONE_PIXEL, beam.range());
            if (port != null) {
                turn = face.relative(beam.facing(), port.distance());
            }
        }
        BeamTip beamTip = BeamTip.of(beam);
        distribute(pieces, face, turn, transverse, 0, beamTip, firstHit, false);
        double travel = face.distanceTo(turn);
        boolean reflected = false;
        Reflection leg = firstHit.reflection();
        while (leg != null) {
            reflected = !reflected;
            StraightLaserHit hit = leg.end();
            Vec3 stop = hit.center();
            distribute(pieces, turn, stop, leg.transverse(), travel, beamTip, hit, reflected);
            travel += turn.distanceTo(stop);
            turn = stop;
            leg = hit.reflection();
        }
        boolean mountedDirect = mounted && firstHit.outgoing() == null;
        Map<Long, MirrorLaserColumn> columns = new HashMap<>();
        pieces.forEach((key, segments) -> columns.put(key, new MirrorLaserColumn(segments, mountedDirect)));
        return columns;
    }

    private static void distribute(Map<Long, List<Span>> pieces, Vec3 start, Vec3 end, Vec3 transverse, double travel, BeamTip beamTip, StraightLaserHit hit, boolean reflected) {
        if (start.equals(end)) {
            return;
        }

        Plane plane = Plane.of(hit, Vec3.ZERO, end.subtract(start).normalize());
        boolean impact = hit.impact() != null;
        double dx = end.x - start.x;
        double dz = end.z - start.z;
        int x = firstColumn(start.x, dx);
        int z = firstColumn(start.z, dz);
        double crossX = nextCrossing(start.x, dx, x);
        double crossZ = nextCrossing(start.z, dz, z);
        Vec3 from = start;
        double fromTravel = travel;
        while (true) {
            double t = Math.min(1, Math.min(crossX, crossZ));
            boolean atEnd = t == 1;
            Vec3 to = atEnd ? end : start.lerp(end, t);
            if (!from.equals(to)) {
                double toTravel = travel + start.distanceTo(to);
                byte tip = BeamTip.at(beamTip.rangeTip(), toTravel, impact && atEnd);
                BeamBoundary boundary = BeamBoundary.piece(beamTip.path(), tip, plane, atEnd, from, 0.0625, to, 0.0625);
                pieces.computeIfAbsent(ChunkPos.asLong(x, z), ignored -> new ArrayList<>(2)).add(new Span(from, to, transverse, fromTravel, boundary, reflected));
                fromTravel = toTravel;
            }
            if (atEnd) {
                return;
            }

            if (t == crossX) {
                x += dx > 0 ? 1 : -1;
                crossX = nextCrossing(start.x, dx, x);
            }
            if (t == crossZ) {
                z += dz > 0 ? 1 : -1;
                crossZ = nextCrossing(start.z, dz, z);
            }
            from = to;
        }
    }

    private static int firstColumn(double origin, double delta) {
        int column = (int) Math.floor(origin / SectionPos.SECTION_SIZE);
        if (delta < 0 && origin == SectionPos.sectionToBlockCoord(column)) {
            return column - 1;
        }

        return column;
    }

    private static double nextCrossing(double origin, double delta, int column) {
        if (delta == 0) {
            return Double.POSITIVE_INFINITY;
        }

        int plane = SectionPos.sectionToBlockCoord(column + (delta > 0 ? 1 : 0));
        return (plane - origin) / delta;
    }

    @Override
    public ClientboundPacketPayload packet(ServerLevel level, long column, BlockPos source, boolean remove) {
        List<Span> segments = remove ? List.of() : spans;
        return new MirrorLaserPacket(level.dimension().location(), source, column, segments, mountedDirect);
    }

    record Span(Vec3 start, Vec3 end, Vec3 transverse, double travel, BeamBoundary boundary, boolean reflected) {
        Span(Vec3 start, Vec3 end, Vec3 transverse) {
            this(start, end, transverse, 0, new BeamBoundary(BeamTip.NONE), false);
        }

        byte tip() {
            return boundary.tip();
        }
    }
}
