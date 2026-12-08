package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.createmod.catnip.net.base.ClientboundPacketPayload;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamContact;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamContact.Surface;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamPolygon;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile.Span;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.PortFootprint;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Fold;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Reflection;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Transmission;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamBoundary.Plane;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamShell.Cut;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamShell.Face;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamSkin.Material;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamSkin.Run;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record FoldedLaserColumn(List<List<Vec3>> faces, @Nullable BlockPos anchor, @Nullable ShipBeamBasis basis, List<Run> runs) implements LaserColumnSpan {
    FoldedLaserColumn {
        faces = List.copyOf(faces);
        runs = List.copyOf(runs);
    }

    static Map<Long, FoldedLaserColumn> split(StraightLaserBeam beam, @Nullable ShipBeamBasis basis, @Nullable BlockGetter blocks) {
        List<Leg> legs = new ArrayList<>();
        Vec3 beamStart = beam.start();
        BlockPos anchor = beam.mounted() == null ? null : BlockPos.containing(beamStart);
        Vec3 emitter = Vec3.atCenterOf(anchor == null ? beam.emitter() : anchor);
        Vec3 dir = beam.direction();
        Vec3 u = beam.transverse();
        StraightLaserHit end = beam.hit();
        Vec3 start = beamStart.subtract(emitter);
        Transmission lens = end.transmission();
        Reflection initialReflection = end.reflection();
        Fold initialFold = initialReflection == null ? null : initialReflection.fold();
        BeamWidthProfile first = BeamWidthProfile.ONE_PIXEL;
        if (lens != null) {
            first = lens.profile();
        }
        else if (initialFold != null) {
            first = initialFold.profile();
        }
        BeamWidthProfile profile = new BeamWidthProfile(first.widthAt(0), 0);
        Plane entry = null;
        PortFootprint light = null;
        BeamTip beamTip = BeamTip.of(beam);
        double travel = 0;
        double low = 0;
        boolean reflected = false;
        while (true) {
            Vec3 center = end.center();
            Vec3 contact = center.subtract(emitter);
            double distance = end.distance();
            Reflection reflection = end.reflection();
            if (reflection != null) {
                StraightLaserHit nextHit = reflection.end();
                Fold fold = reflection.fold();
                if (fold == null) {
                    Vec3 onward = nextHit.center().subtract(center).normalize();
                    if (onward.lengthSqr() == 0) {
                        addLeg(legs, start, dir, u, profile, reflected, travel, beamTip, low, distance, entry, null, null, false, false);
                        break;
                    }

                    fold = new Fold(onward.subtract(dir).normalize(), onward, BeamWidthProfile.ONE_PIXEL, nextHit.distance(), null);
                }
                Vec3 reflectedAcross = reflection.transverse();
                BeamWidthProfile reflectedProfile = fold.profile();
                double slope = reflectedProfile.slope();
                Plane mirror = new Plane(contact, fold.normal());
                double extra = Math.min(fold.range(), fold.crossingReach(reflectedAcross, slope));
                addLeg(legs, start, dir, u, profile, reflected, travel, beamTip, low, distance + extra, entry, mirror, null, false, end.reason() == Stop.BLOCK);
                reflected = !reflected;
                low = -Math.min(distance, fold.crossingReach(reflectedAcross, -slope));
                travel += distance;
                start = contact;
                dir = fold.direction();
                u = reflectedAcross;
                profile = reflectedProfile;
                entry = mirror;
                light = reflection.light();
                end = nextHit;
                continue;
            }

            Transmission transmission = end.transmission();
            double length = distance;
            Plane terminal = null;
            Plane exit = null;
            double nextLow = 0;
            Vec3 normal = transmission == null ? null : transmission.exitNormal();
            if (normal != null && normal.cross(dir).lengthSqr() > 0) {
                double depth = (Math.abs(normal.dot(u)) + Math.abs(normal.dot(dir.cross(u)))) / (2 * Math.abs(normal.dot(dir)));
                BeamWidthProfile outgoing = transmission.profile();
                double signed = outgoing.signedWidth();
                length += Math.min(transmission.end().distance(), BeamWidthProfile.crossingReach(signed, profile.slope(), depth));
                nextLow = -Math.min(distance, BeamWidthProfile.crossingReach(signed, -outgoing.slope(), depth));
                terminal = new Plane(contact, normal.scale(-1));
                exit = new Plane(contact, normal);
            }
            BeamContact impact = end.impact();
            Plane obstacle = Plane.of(end, emitter, dir);
            double remainingRange = beam.range() - travel;
            PortBeamEnd port = PortBeamEnd.of(end, light, start.add(emitter), dir, u, profile, remainingRange);
            if (port != null) {
                length = port.distance();
                Plane face = port.face();
                terminal = new Plane(face.point().subtract(emitter), face.normal());
                obstacle = terminal;
            }
            else if (impact != null && obstacle != null && BlockFaceEnd.ordinary(blocks, end)) {
                Surface surface = impact.surface();
                BlockFaceEnd wall = new BlockFaceEnd(obstacle, surface, obstacle.normal().cross(surface.tangent()));
                double depth = wall.fittedDepth(start, dir, u, profile, length, remainingRange);
                if (depth > length) {
                    length = depth;
                    terminal = obstacle;
                }
            }
            addLeg(legs, start, dir, u, profile, reflected, travel, beamTip, low, length, entry, terminal, obstacle, impact != null, false);
            if (transmission == null) {
                break;
            }

            travel += distance;
            start = contact;
            low = nextLow;
            entry = exit;
            light = transmission.light();
            profile = transmission.profile();
            end = transmission.end();
        }
        Map<Long, Part> pieces = new HashMap<>();
        for (int i = 0; i < legs.size(); i++) {
            Leg leg = legs.get(i);
            List<Cell> before = leg.joinStart() && i > 0 ? legs.get(i - 1).cells() : List.of();
            List<Cell> after = leg.joinEnd() && i + 1 < legs.size() ? legs.get(i + 1).cells() : List.of();
            leg.distribute(pieces, emitter, before, after);
        }
        Map<Long, FoldedLaserColumn> result = new HashMap<>();
        pieces.forEach((key, part) -> result.put(key, new FoldedLaserColumn(part.faces, anchor, basis, part.runs)));
        return result;
    }

    static List<Vec3> ring(Vec3 center, Vec3 u, Vec3 v, double width) {
        Vec3 x = u.scale(width / 2);
        Vec3 y = v.scale(width / 2);
        return List.of(center.subtract(x).subtract(y), center.add(x).subtract(y), center.add(x).add(y), center.subtract(x).add(y));
    }

    private static void addLeg(List<Leg> legs, Vec3 start, Vec3 dir, Vec3 u, BeamWidthProfile profile, boolean reflected, double travel, BeamTip beamTip, double low, double high, @Nullable Plane mirror, @Nullable Plane stop, @Nullable Plane obstacle, boolean cap, boolean joinEnd) {
        BeamSkin skin = new BeamSkin(start, dir, u, profile, travel, new BeamBoundary(BeamTip.at(beamTip.rangeTip(), travel + high, false), obstacle, true, beamTip.path()), reflected);
        Vec3 v = dir.cross(u).normalize();
        BeamWidthProfile shifted = new BeamWidthProfile(profile.signedWidth() + low * profile.slope(), profile.slope());
        List<Cell> cells = new ArrayList<>();
        boolean joinStart = !legs.isEmpty() && legs.getLast().joinEnd();
        boolean layeredHull = joinStart || joinEnd || obstacle != null;
        legs.add(new Leg(skin, cells, joinStart, joinEnd));
        double length = high - low;
        for (Span span : shifted.visualSpans(length)) {
            double a = Math.max(0, span.from());
            double b = Math.min(length, span.to());
            if (a >= b) {
                continue;
            }

            double nearWidth = shifted.visualWidthAt(a);
            double farWidth = shifted.visualWidthAt(b);
            List<Vec3> near = ring(start.add(dir.scale(low + a)), u, v, nearWidth);
            List<Vec3> far = ring(start.add(dir.scale(low + b)), u, v, farWidth);
            List<Face> faces = new ArrayList<>();
            if (nearWidth > 0 && (a == 0 || layeredHull)) {
                faces.add(new Face(near.reversed(), false, a != 0));
            }
            if (farWidth > 0 && (b == length || layeredHull)) {
                faces.add(new Face(far, cap && b == length, b != length));
            }
            for (int i = 0, corners = near.size(); i < corners; i++) {
                int k = (i + 1) % corners;
                if (nearWidth == 0) {
                    faces.add(new Face(List.of(near.get(i), far.get(k), far.get(i)), false));
                }
                else if (farWidth == 0) {
                    faces.add(new Face(List.of(near.get(i), near.get(k), far.get(i)), false));
                }
                else {
                    faces.add(new Face(List.of(near.get(i), near.get(k), far.get(k), far.get(i)), false));
                }
            }
            if (mirror != null) {
                faces = mirror.cut(faces);
            }
            if (stop != null) {
                faces = stop.cut(faces, cap && stop == obstacle);
            }
            if (faces.isEmpty()) {
                continue;
            }

            if (!layeredHull) {
                cells.add(new Cell(faces, List.of()));
                continue;
            }

            List<Cut> cuts = BeamShell.cuts(skin, faces.stream().map(Face::vertices).toList()).stream().filter(cut -> cut.clipsSide(dir)).toList();
            List<MirrorSeam> shells = new ArrayList<>(BeamShell.LAYERS.size());
            for (BeamShell layer : BeamShell.LAYERS) {
                List<Face> hull = new ArrayList<>(faces.size());
                for (Face face : faces) {
                    List<Vec3> vertices = face.vertices();
                    boolean internal = face.internal() || joinStart && mirror != null && mirror.contains(vertices) || joinEnd && stop != null && stop.contains(vertices);
                    hull.add(new Face(vertices.stream().map(point -> layer.offset(skin, point, cuts)).toList(), face.cap(), internal));
                }
                if (obstacle != null && layer != BeamShell.CORE) {
                    hull = obstacle.cut(hull);
                }
                shells.add(new MirrorSeam(hull, layer));
            }
            cells.add(new Cell(faces, shells));
        }
    }

    @Override
    public ClientboundPacketPayload packet(ServerLevel level, long column, BlockPos source, boolean remove) {
        BlockPos packetAnchor = Objects.requireNonNullElse(anchor, source);
        if (remove) {
            return new FoldedLaserPacket(level.dimension().location(), source, column, List.of(), packetAnchor, null, List.of());
        }

        return new FoldedLaserPacket(level.dimension().location(), source, column, faces, packetAnchor, basis, runs);
    }

    private static final class Part {
        private final List<List<Vec3>> faces = new ArrayList<>();
        private final List<Run> runs = new ArrayList<>();

        private void add(List<Vec3> face, BeamSkin skin, boolean cap, Material material) {
            faces.add(List.copyOf(face));
            Run last = runs.isEmpty() ? null : runs.getLast();
            if (last != null && last.skin() == skin && last.material() == material && (!cap || last.capIndex() < 0)) {
                int count = last.count();
                runs.set(runs.size() - 1, new Run(count + 1, skin, cap ? count : last.capIndex(), material));
                return;
            }

            runs.add(new Run(1, skin, cap ? 0 : -1, material));
        }
    }

    private record Leg(BeamSkin skin, List<Cell> cells, boolean joinStart, boolean joinEnd) {
        private void distribute(Map<Long, Part> pieces, Vec3 emitter, List<Cell> before, List<Cell> after) {
            for (Cell cell : cells) {
                List<MirrorSeam> shells = cell.shells();
                Material faceMaterial = shells.isEmpty() ? Material.LAYERED : Material.FLOW;
                for (Face face : cell.faces()) {
                    if (face.internal()) {
                        continue;
                    }

                    distributeFace(pieces, emitter, face.vertices(), face.cap(), faceMaterial);
                }
                for (int layer = 0; layer < shells.size(); layer++) {
                    MirrorSeam shell = shells.get(layer);
                    for (Face face : shell.faces()) {
                        if (face.internal()) {
                            continue;
                        }

                        List<List<Vec3>> fragments = List.of(face.vertices());
                        for (Cell peer : before) {
                            fragments = peer.shells().get(layer).outside(fragments, false);
                        }
                        for (Cell peer : after) {
                            fragments = peer.shells().get(layer).outside(fragments, true);
                        }
                        for (List<Vec3> fragment : fragments) {
                            distributeFace(pieces, emitter, fragment, face.cap(), shell.material());
                        }
                    }
                }
            }
        }

        private void distributeFace(Map<Long, Part> pieces, Vec3 emitter, List<Vec3> face, boolean cap, Material material) {
            double x0 = Double.POSITIVE_INFINITY;
            double x1 = Double.NEGATIVE_INFINITY;
            double z0 = Double.POSITIVE_INFINITY;
            double z1 = Double.NEGATIVE_INFINITY;
            for (Vec3 point : face) {
                x0 = Math.min(x0, point.x);
                x1 = Math.max(x1, point.x);
                z0 = Math.min(z0, point.z);
                z1 = Math.max(z1, point.z);
            }
            final double columnWidth = SectionPos.SECTION_SIZE;
            int minX = Mth.floor((emitter.x + x0) / columnWidth);
            int minZ = Mth.floor((emitter.z + z0) / columnWidth);
            int maxX = Math.max(minX, Mth.ceil((emitter.x + x1) / columnWidth) - 1);
            int maxZ = Math.max(minZ, Mth.ceil((emitter.z + z1) / columnWidth) - 1);
            for (int x = minX; x <= maxX; x++) {
                double left = x * columnWidth - emitter.x;
                List<Vec3> strip = BeamPolygon.clip(face, q -> q.x - left);
                strip = BeamPolygon.clip(strip, q -> left + columnWidth - q.x);
                for (int z = minZ; z <= maxZ; z++) {
                    double front = z * columnWidth - emitter.z;
                    List<Vec3> polygon = BeamPolygon.clip(strip, q -> q.z - front);
                    polygon = BeamPolygon.clip(polygon, q -> front + columnWidth - q.z);
                    if (polygon.size() < 3) {
                        continue;
                    }

                    pieces.computeIfAbsent(ChunkPos.asLong(x, z), ignored -> new Part()).add(polygon, skin, cap, material);
                }
            }
        }
    }

    private record Cell(List<Face> faces, List<MirrorSeam> shells) {
    }
}
