package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamContact.Surface;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamPolygon;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticalSection;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticalSection.End;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticalSection.Patch;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamBoundary.Path;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamBoundary.Plane;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamShell.Cut;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamShell.Face;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamSkin.Material;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamSkin.Run;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.ImpactSite.Section;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongPredicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class OpticalLaserMesh {
    private static final double MIN_AREA_SQUARED = 1.0E-28;
    private static final double SEAM_TOLERANCE = 1.0E-9;

    private final Vec3 origin;
    private final int chunkX;
    private final int chunkZ;
    private final double minX;
    private final double maxX;
    private final double minZ;
    private final double maxZ;
    private final List<List<Vec3>> faces = new ArrayList<>();
    private final List<Run> runs = new ArrayList<>();

    private OpticalLaserMesh(BlockPos source, long column) {
        origin = Vec3.atCenterOf(source);
        chunkX = ChunkPos.getX(column);
        chunkZ = ChunkPos.getZ(column);
        minX = SectionPos.sectionToBlockCoord(chunkX) - origin.x;
        minZ = SectionPos.sectionToBlockCoord(chunkZ) - origin.z;
        maxX = minX + SectionPos.SECTION_SIZE;
        maxZ = minZ + SectionPos.SECTION_SIZE;
    }

    static @Nullable FoldedLaserMesh project(BlockPos anchor, StraightLaserBeam beam, LongPredicate loaded) {
        List<OpticalLaserMesh> targets = new ArrayList<>();
        for (long column : OpticalSnapshot.split(beam).keySet()) {
            if (!loaded.test(column)) {
                continue;
            }

            targets.add(new OpticalLaserMesh(anchor, column));
        }
        if (targets.isEmpty()) {
            return null;
        }

        collect(beam.range(), beam.hit().opticalSections(), targets);
        List<List<Vec3>> faces = new ArrayList<>();
        List<Run> runs = new ArrayList<>();
        for (OpticalLaserMesh target : targets) {
            faces.addAll(target.faces);
            runs.addAll(target.runs);
        }
        if (faces.isEmpty()) {
            return null;
        }

        return FoldedLaserMesh.of(anchor, faces, runs);
    }

    static Map<Long, FoldedLaserMesh> buildVisible(BlockPos anchor, int range, Map<Long, AxialLaserColumn> columns) {
        if (columns.isEmpty()) {
            return Map.of();
        }

        List<OpticalSection> path = columns.values().iterator().next().sections();
        List<OpticalLaserMesh> targets = new ArrayList<>(columns.size());
        for (long key : columns.keySet()) {
            targets.add(new OpticalLaserMesh(anchor, key));
        }
        collect(range, path, targets);
        Map<Long, FoldedLaserMesh> meshes = new HashMap<>();
        for (OpticalLaserMesh target : targets) {
            if (target.faces.isEmpty()) {
                continue;
            }

            long column = ChunkPos.asLong(target.chunkX, target.chunkZ);
            meshes.put(column, FoldedLaserMesh.of(anchor, target.faces, target.runs));
        }
        return meshes;
    }

    static @Nullable ImpactSite impact(BlockPos source, List<OpticalSection> sections) {
        Vec3 origin = Vec3.atCenterOf(source);
        double largest = MIN_AREA_SQUARED;
        ImpactSite hit = null;
        for (OpticalSection section : sections) {
            Vec3 direction = section.direction();
            Vec3 start = section.start().subtract(origin);
            Vec3 across = section.transverse();
            BeamWidthProfile profile = section.profile();
            for (Patch patch : section.patches()) {
                if (patch.end() != End.BLOCK) {
                    continue;
                }

                List<Vec3> face = contact(section, start, patch);
                Vec3 area = areaVector(face);
                double size = area.lengthSqr();
                if (size <= largest) {
                    continue;
                }

                largest = size;
                Vec3 normal = area.scale(-1 / Math.sqrt(size));
                if (normal.dot(direction) > 0) {
                    normal = normal.scale(-1);
                }

                Vec3 center = Vec3.ZERO;
                for (Vec3 point : face) {
                    center = center.add(point);
                }
                center = center.scale(1.0 / face.size());
                Vec3 delta = center.subtract(start);
                double depth = delta.dot(direction);
                Vec3 offset = delta.subtract(direction.scale(depth));
                Vec3 side = normal.cross(across);
                if (side.lengthSqr() < SEAM_TOLERANCE) {
                    side = normal.cross(direction.cross(across));
                }

                side = side.normalize();
                Vec3 tangent = side.cross(normal);
                double radius = Double.POSITIVE_INFINITY;
                Vec3 previous = face.getLast();
                for (Vec3 point : face) {
                    Vec3 edge = point.subtract(previous);
                    previous = point;
                    if (edge.lengthSqr() == 0) {
                        continue;
                    }

                    radius = Math.min(radius, edge.cross(center.subtract(point)).length() / edge.length());
                }
                Surface surface = new Surface(tangent, profile.widthAt(depth), -radius, radius, -radius, radius);
                Section light = new Section(across, offset, depth, profile.signedWidth() + depth * profile.slope(), profile.slope());
                hit = new ImpactSite(center.add(origin), normal, direction, surface, light);
            }
        }
        return hit;
    }

    private static List<Vec3> contact(OpticalSection section, Vec3 start, Patch patch) {
        BeamWidthProfile profile = section.profile();
        Vec3 direction = section.direction();
        Vec3 across = section.transverse();
        Vec3 side = direction.cross(across);
        double sign = OpticalCut.orientation(profile, patch);
        List<Vec3> vertices = patch.vertices();
        List<Vec3> points = new ArrayList<>(vertices.size());
        for (Vec3 point : vertices) {
            double width = sign * profile.widthAt(point.z);
            points.add(start.add(direction.scale(point.z)).add(across.scale(width * point.x)).add(side.scale(width * point.y)));
        }
        return points;
    }

    private static Vec3 areaVector(List<Vec3> polygon) {
        if (polygon.size() < 3) {
            return Vec3.ZERO;
        }

        Vec3 origin = polygon.getFirst();
        Vec3 area = Vec3.ZERO;
        Vec3 previous = polygon.get(1).subtract(origin);
        for (int i = 2; i < polygon.size(); i++) {
            Vec3 edge = polygon.get(i).subtract(origin);
            area = area.add(previous.cross(edge));
            previous = edge;
        }
        return area;
    }

    private static void collect(int range, List<OpticalSection> sections, List<OpticalLaserMesh> columns) {
        List<Patch> terminal = sections.getLast().patches();
        boolean reachesRange = terminal.stream().anyMatch(patch -> patch.end() == End.RANGE);
        boolean hitsBlock = terminal.stream().anyMatch(patch -> patch.end() == End.PORT || patch.end() == End.BLOCK);
        Path path = new Path((byte) range, hitsBlock);
        BeamBoundary boundary = new BeamBoundary(reachesRange ? (byte) range : BeamTip.NONE, null, true, path);
        List<Leg> legs = new ArrayList<>();
        Leg previous = null;
        boolean reflected = false;
        Vec3 origin = columns.getFirst().origin;
        for (int index = 0; index < sections.size(); index++) {
            OpticalSection section = sections.get(index);
            boolean turns = previous != null && previous.skin.direction().distanceToSqr(section.direction()) > SEAM_TOLERANCE * SEAM_TOLERANCE;
            reflected ^= turns;
            BeamSkin skin = new BeamSkin(section.start().subtract(origin), section.direction(), section.transverse(), section.profile(), section.travel(), boundary, reflected);
            Leg leg = new Leg(skin, section, previous, turns);
            legs.add(leg);
            previous = leg;

            OpticalEnvelope envelope = OpticalEnvelope.of(sections, index, range);
            for (OpticalLaserMesh column : columns) {
                if (!envelope.intersects(column.chunkX, column.chunkZ)) {
                    continue;
                }

                leg.include(column);
            }
        }

        for (BeamShell layer : BeamShell.LAYERS) {
            for (Leg leg : legs) {
                if (leg.targets.isEmpty()) {
                    continue;
                }

                leg.build(layer);
            }
            for (int i = 0; i < legs.size(); i++) {
                Leg leg = legs.get(i);
                Leg next = i + 1 < legs.size() ? legs.get(i + 1) : null;
                for (Target target : leg.targets) {
                    for (Hull hull : leg.cells) {
                        target.column.draw(leg, hull, next, hull.afterFocus ? target.flipped : target.forward);
                    }
                }
            }
        }
        for (Leg leg : legs) {
            for (Target target : leg.targets) {
                target.append(target.forward);
                target.append(target.flipped);
            }
        }
    }

    private static double snap(double value, double low, double high) {
        if (Math.abs(value - low) < SEAM_TOLERANCE) {
            return low;
        }
        if (Math.abs(value - high) < SEAM_TOLERANCE) {
            return high;
        }

        return value;
    }

    private List<Vec3> align(List<Vec3> vertices) {
        List<Vec3> result = vertices;
        for (int i = 0; i < vertices.size(); i++) {
            Vec3 point = vertices.get(i);
            double x = snap(point.x, minX, maxX);
            double z = snap(point.z, minZ, maxZ);
            if (x == point.x && z == point.z) {
                continue;
            }

            if (result == vertices) {
                result = new ArrayList<>(vertices);
            }
            result.set(i, new Vec3(x, point.y, z));
        }
        return result;
    }

    private void draw(Leg leg, Hull hull, @Nullable Leg next, Batch batch) {
        AABB bounds = hull.bounds;
        if (bounds.maxX < minX || bounds.minX >= maxX || bounds.maxZ < minZ || bounds.minZ >= maxZ) {
            return;
        }

        boolean contained = bounds.minX >= minX && bounds.maxX < maxX && bounds.minZ >= minZ && bounds.maxZ < maxZ;
        Material material = hull.shape.material();
        for (Face face : hull.shape.faces()) {
            if (face.internal()) {
                continue;
            }

            List<Vec3> vertices = face.vertices();
            if (!contained) {
                vertices = align(vertices);
                if (vertices.stream().allMatch(p -> p.x >= maxX) || vertices.stream().allMatch(p -> p.z >= maxZ)) {
                    continue;
                }

                vertices = BeamPolygon.clip(vertices, p -> p.x - minX);
                vertices = BeamPolygon.clip(vertices, p -> maxX - p.x);
                vertices = BeamPolygon.clip(vertices, p -> p.z - minZ);
                vertices = BeamPolygon.clip(vertices, p -> maxZ - p.z);
            }
            if (areaVector(vertices).lengthSqr() <= MIN_AREA_SQUARED) {
                continue;
            }

            List<List<Vec3>> visible = List.of(vertices);
            boolean cap = face.cap();
            if (!cap) {
                visible = leg.outside(hull, visible, false);
                if (leg.turns && leg.previous != null) {
                    visible = leg.previous.outside(hull, visible, false);
                }
                if (next != null && next.turns) {
                    visible = next.outside(hull, visible, true);
                }
            }
            for (List<Vec3> fragment : visible) {
                if (material == Material.CORE && !cap) {
                    batch.add(fragment, -1, Material.FLOW);
                }
                batch.add(fragment, cap ? 0 : -1, material);
            }
        }
    }

    private static final class Leg {
        private final BeamSkin skin;
        private final OpticalSection section;
        private final @Nullable Leg previous;
        private final boolean turns;
        private final Vec3 side;
        private final List<Patch> lensEntrance;
        private final List<Cap> caps = new ArrayList<>();
        private final List<Plane> rangePlanes = new ArrayList<>();
        private final List<Hull> cells = new ArrayList<>();
        private final List<Target> targets = new ArrayList<>();

        private Leg(BeamSkin skin, OpticalSection section, @Nullable Leg previous, boolean turns) {
            this.skin = skin;
            this.section = section;
            this.previous = previous;
            this.turns = turns;
            side = skin.direction().cross(skin.across());
            Vec3 entrance = section.entrance();
            if (previous != null && !turns && entrance != null && entrance.cross(skin.direction()).lengthSqr() > SEAM_TOLERANCE * SEAM_TOLERANCE) {
                lensEntrance = previous.section.patches().stream().filter(patch -> patch.end() == End.JOINT).toList();
            }
            else {
                lensEntrance = List.of();
            }
        }

        private void include(OpticalLaserMesh column) {
            BeamWidthProfile profile = skin.profile();
            double slope = profile.slope();
            if (targets.isEmpty()) {
                int range = skin.boundary().path().range();
                boolean mixed = section.exit() == null && skin.tip() > 0 && section.blockers().isEmpty();
                for (Patch patch : section.patches()) {
                    End stop = patch.end();
                    if (stop != End.BLOCK && stop != End.PORT) {
                        caps.add(Cap.OPEN);
                        continue;
                    }

                    List<Vec3> points = patch.vertices();
                    boolean narrow = slope != 0 && points.stream().anyMatch(p -> profile.visualWidthAt(p.z) < profile.widthAt(p.z));
                    Cap cap = new Cap(contact(section, skin.start(), patch), OpticalCut.of(section, patch, range), narrow);
                    caps.add(cap);
                    if (!mixed) {
                        continue;
                    }

                    cap.collectRangePlanes(skin, section, points, rangePlanes);
                }
            }

            BeamSkin inverted = new BeamSkin(skin.start(), skin.direction(), skin.across().scale(-1), profile, skin.travel(), skin.boundary(), skin.reflected());
            double width = profile.signedWidth();
            boolean negative = width < 0 || width == 0 && slope < 0;
            Batch forward = new Batch(negative ? inverted : skin);
            Batch flipped = new Batch(negative ? skin : inverted);
            targets.add(new Target(column, forward, flipped));
        }

        private void build(BeamShell layer) {
            cells.clear();
            BeamWidthProfile profile = skin.profile();
            double slope = profile.slope();
            double focus = slope == 0 ? Double.POSITIVE_INFINITY : -profile.signedWidth() / slope;
            double limit = skin.boundary().path().range() - skin.travel();
            Vec3 entrance = section.entrance();
            Vec3 exit = section.exit();
            boolean finite = layer != BeamShell.CORE && !section.blockers().isEmpty();
            List<Patch> surfaces = section.patches();
            if (finite) {
                OpticalSection incoming = previous == null ? null : previous.section;
                surfaces = section.shell(incoming, turns, layer.radius(2));
            }

            double join = joinLens(surfaces, finite, layer, focus);
            for (int i = 0; i < surfaces.size(); i++) {
                Patch patch = surfaces.get(i);
                Cap cap = finite ? Cap.OPEN : caps.get(i);
                List<Vec3> points = patch.vertices();
                End stop = patch.end();
                OpticalCut cut = layer == BeamShell.CORE && !cap.narrow ? null : cap.cut;
                List<Plane> clips = List.of();
                if (cut != null && exit == null && cut.exceedsRange(points, layer, limit)) {
                    clips = List.of(cut.plane(skin, cap.face.getFirst(), points.getFirst()));
                }
                else if (!finite && stop == End.RANGE && layer != BeamShell.CORE) {
                    clips = rangePlanes;
                }

                List<Vec3> start = new ArrayList<>(points.size());
                List<Vec3> end = new ArrayList<>(points.size());
                for (Vec3 p : points) {
                    if (join > 0 || previous == null) {
                        start.add(project(p.x, p.y, join, join > 0 ? null : entrance, layer));
                    }
                    else {
                        start.add(previous.project(p.x, turns ? -p.y : p.y, previous.section.distance(), previous.section.exit(), layer));
                    }
                    if (cut == null) {
                        end.add(project(p.x, p.y, p.z, stop == End.JOINT ? exit : null, layer));
                        continue;
                    }

                    if (!clips.isEmpty()) {
                        end.add(project(p.x, p.y, limit, null, layer));
                        continue;
                    }

                    Vec3 hit = cut.project(p, layer);
                    end.add(skin.start().add(skin.direction().scale(hit.z)).add(skin.across().scale(hit.x)).add(side.scale(hit.y)));
                }

                List<Vec3> highlight = List.of();
                if (layer == BeamShell.CORE && clips.isEmpty() && !cap.face.isEmpty()) {
                    highlight = cap.narrow ? end : cap.face;
                }
                boolean reachesFocus = focus > 0 && Double.isFinite(focus) && points.stream().anyMatch(p -> p.z > focus);
                if (reachesFocus) {
                    Vec3 tip = skin.start().add(skin.direction().scale(focus));
                    addHull(start, List.of(tip), previous != null, true, List.of(), layer, false, List.of());
                    start = List.of(tip);
                }
                addHull(start, end, reachesFocus || previous != null, stop == End.JOINT, highlight, layer, reachesFocus, clips);
            }
        }

        private double joinLens(List<Patch> surfaces, boolean finite, BeamShell layer, double focus) {
            if (lensEntrance.isEmpty() || previous == null || surfaces.isEmpty()) {
                return 0;
            }

            Vec3 start = skin.start();
            Vec3 direction = skin.direction();
            double nearest = focus > 0 ? focus : Double.POSITIVE_INFINITY;
            for (int i = 0; i < surfaces.size(); i++) {
                Patch patch = surfaces.get(i);
                OpticalCut cut = finite ? null : caps.get(i).cut;
                for (Vec3 p : patch.vertices()) {
                    double depth = p.z;
                    if (cut != null) {
                        depth = Math.min(depth, cut.project(p, layer).z);
                    }
                    else if (patch.end() == End.JOINT) {
                        depth = project(p.x, p.y, p.z, section.exit(), layer).subtract(start).dot(direction);
                    }
                    nearest = Math.min(nearest, depth);
                }
            }

            double distance = previous.section.distance();
            Vec3 exit = previous.section.exit();
            double reach = 0;
            List<List<Vec3>> rims = new ArrayList<>(lensEntrance.size());
            for (Patch patch : lensEntrance) {
                List<Vec3> rim = new ArrayList<>(patch.vertices().size());
                for (Vec3 p : patch.vertices()) {
                    Vec3 point = previous.project(p.x, p.y, distance, exit, layer);
                    reach = Math.max(reach, point.subtract(start).dot(direction));
                    rim.add(point);
                }
                rims.add(rim);
            }
            if (nearest <= reach + SEAM_TOLERANCE) {
                return 0;
            }

            double radius = layer.radius(skin.profile().visualWidthAt(0));
            double depth = Math.min((nearest + reach) * 0.5, reach + radius);
            for (int i = 0; i < lensEntrance.size(); i++) {
                List<Vec3> ring = lensEntrance.get(i).vertices().stream().map(p -> project(p.x, p.y, depth, null, layer)).toList();
                addHull(rims.get(i), ring, true, true, List.of(), layer, false, List.of());
            }
            return depth;
        }

        private Vec3 project(double u, double v, double depth, @Nullable Vec3 plane, BeamShell layer) {
            Vec3 direction = skin.direction();
            BeamWidthProfile profile = skin.profile();
            double slope = profile.slope();
            double width = Math.copySign(profile.visualWidthAt(depth), profile.signedWidth() + depth * slope);
            Vec3 radial = skin.across().scale(u).add(side.scale(v));
            Vec3 center = skin.start().add(direction.scale(depth));
            if (plane == null || width == 0) {
                return center.add(radial.scale(width * 2 * layer.radius(1)));
            }

            Vec3 point = center.add(radial.scale(width));
            Vec3 ray = direction.add(radial.scale(slope));
            double incidence = ray.dot(plane);
            if (incidence != 0) {
                point = point.subtract(ray.scale(width * radial.dot(plane) / incidence));
            }
            return layer.jointOffset(skin, point, side, new Cut(center, plane));
        }

        private void addHull(List<Vec3> near, List<Vec3> far, boolean openStart, boolean openEnd, List<Vec3> cap, BeamShell layer, boolean afterFocus, List<Plane> clips) {
            List<Face> boundary = new ArrayList<>();
            if (near.size() > 1) {
                boundary.add(new Face(near.reversed(), false, openStart));
            }
            if (far.size() > 1) {
                boundary.add(new Face(far, false, openEnd || !cap.isEmpty()));
            }
            if (!cap.isEmpty()) {
                boundary.add(new Face(cap, true));
            }
            int count = Math.max(near.size(), far.size());
            for (int i = 0; i < count; i++) {
                int j = (i + 1) % count;
                List<Vec3> sideFace;
                if (near.size() == 1) {
                    sideFace = List.of(near.getFirst(), far.get(j), far.get(i));
                }
                else if (far.size() == 1) {
                    sideFace = List.of(near.get(i), near.get(j), far.getFirst());
                }
                else {
                    Vec3 a = near.get(i);
                    Vec3 b = near.get(j);
                    Vec3 c = far.get(j);
                    Vec3 d = far.get(i);
                    if (!lensEntrance.isEmpty()) {
                        Vec3 normal = b.subtract(a).cross(c.subtract(a));
                        double offset = d.subtract(a).dot(normal);
                        if (offset * offset > SEAM_TOLERANCE * SEAM_TOLERANCE * normal.lengthSqr()) {
                            boundary.add(new Face(List.of(a, b, c), false));
                            boundary.add(new Face(List.of(a, c, d), false));
                            continue;
                        }
                    }
                    sideFace = List.of(a, b, c, d);
                }
                boundary.add(new Face(sideFace, false));
            }
            for (Plane clip : clips) {
                if (far.stream().noneMatch(point -> clip.inside(point) < -SEAM_TOLERANCE)) {
                    continue;
                }

                boundary = clip.cut(boundary, layer == BeamShell.CORE);
                if (boundary.isEmpty()) {
                    return;
                }
            }

            cells.add(new Hull(new MirrorSeam(boundary, layer), afterFocus, near, far, cap));
        }

        private List<List<Vec3>> outside(Hull own, List<List<Vec3>> visible, boolean ownsCoplanar) {
            for (Hull other : cells) {
                if (other == own || !other.bounds.intersects(own.bounds)) {
                    continue;
                }

                visible = other.shape.outside(visible, ownsCoplanar);
                if (visible.isEmpty()) {
                    break;
                }
            }
            return visible;
        }
    }

    private record RangeEdge(Vec3 a, Vec3 b) {
        private boolean bounds(List<Patch> patches) {
            double dx = b.x - a.x;
            double dy = b.y - a.y;
            double length = Math.hypot(dx, dy);
            if (length <= SEAM_TOLERANCE) {
                return false;
            }

            double tolerance = SEAM_TOLERANCE * length;
            boolean shared = false;
            for (Patch patch : patches) {
                if (patch.end() != End.RANGE) {
                    continue;
                }

                double first = Double.POSITIVE_INFINITY;
                double last = Double.NEGATIVE_INFINITY;
                for (Vec3 point : patch.vertices()) {
                    double x = point.x - a.x;
                    double y = point.y - a.y;
                    double side = dx * y - dy * x;
                    if (side > tolerance) {
                        return false;
                    }

                    if (side < -tolerance) {
                        continue;
                    }

                    double along = dx * x + dy * y;
                    first = Math.min(first, along);
                    last = Math.max(last, along);
                }
                shared |= Math.min(last, length * length) - Math.max(first, 0) > tolerance;
            }
            return shared;
        }
    }

    private record Cap(List<Vec3> face, @Nullable OpticalCut cut, boolean narrow) {
        private static final Cap OPEN = new Cap(List.of(), null, false);

        private void collectRangePlanes(BeamSkin skin, OpticalSection section, List<Vec3> points, List<Plane> planes) {
            if (cut == null) {
                return;
            }

            double distance = section.distance();
            int count = points.size();
            for (int i = 0; i < count; i++) {
                Vec3 first = points.get(i);
                Vec3 point = points.get((i + 1) % count);
                if (Math.abs(first.z - distance) > SEAM_TOLERANCE || Math.abs(point.z - distance) > SEAM_TOLERANCE) {
                    continue;
                }

                Plane plane = cut.plane(skin, face.getFirst(), point);
                if (planes.stream().anyMatch(other -> other.normal().distanceToSqr(plane.normal()) <= SEAM_TOLERANCE * SEAM_TOLERANCE && Math.abs(other.inside(plane.point())) <= SEAM_TOLERANCE)) {
                    return;
                }

                RangeEdge edge = new RangeEdge(first, point);
                if (!edge.bounds(section.patches())) {
                    continue;
                }

                planes.add(plane);
                return;
            }
        }
    }

    private static final class Hull {
        private final MirrorSeam shape;
        private final AABB bounds;
        private final boolean afterFocus;

        private Hull(MirrorSeam shape, boolean afterFocus, List<Vec3> near, List<Vec3> far, List<Vec3> cap) {
            this.shape = shape;
            this.afterFocus = afterFocus;
            Vec3 first = near.getFirst();
            double minX = first.x;
            double minY = first.y;
            double minZ = first.z;
            double maxX = first.x;
            double maxY = first.y;
            double maxZ = first.z;
            for (List<Vec3> ring : List.of(near, far, cap)) {
                for (Vec3 point : ring) {
                    minX = Math.min(minX, point.x);
                    minY = Math.min(minY, point.y);
                    minZ = Math.min(minZ, point.z);
                    maxX = Math.max(maxX, point.x);
                    maxY = Math.max(maxY, point.y);
                    maxZ = Math.max(maxZ, point.z);
                }
            }
            bounds = new AABB(minX, minY, minZ, maxX, maxY, maxZ).inflate(SEAM_TOLERANCE);
        }
    }

    private record Target(OpticalLaserMesh column, Batch forward, Batch flipped) {
        private void append(Batch batch) {
            column.faces.addAll(batch.faces);
            column.runs.addAll(batch.runs);
        }
    }

    private static final class Batch {
        private final BeamSkin skin;
        private final List<List<Vec3>> faces = new ArrayList<>();
        private final List<Run> runs = new ArrayList<>();

        private Batch(BeamSkin skin) {
            this.skin = skin;
        }

        private void add(List<Vec3> vertices, int cap, Material material) {
            faces.add(vertices);
            runs.add(new Run(1, skin, cap, material));
        }
    }
}
