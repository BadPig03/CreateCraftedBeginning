package net.ty.createcraftedbeginning.content.opticalpower.laser.trace;

import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.AxisCycle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laser.beam.BeamFootprint;
import net.ty.createcraftedbeginning.content.opticalpower.laser.beam.BeamFrame;
import net.ty.createcraftedbeginning.content.opticalpower.laser.beam.BeamProfile;
import net.ty.createcraftedbeginning.content.opticalpower.laser.beam.BeamProfile.Span;
import net.ty.createcraftedbeginning.content.opticalpower.laser.beam.BeamRegion;
import net.ty.createcraftedbeginning.content.opticalpower.laser.beam.BeamRegion.Point;
import net.ty.createcraftedbeginning.content.opticalpower.laser.beam.BeamState;
import net.ty.createcraftedbeginning.content.opticalpower.laser.geometry.BeamContact;
import net.ty.createcraftedbeginning.content.opticalpower.laser.geometry.BeamContact.Density;
import net.ty.createcraftedbeginning.content.opticalpower.laser.geometry.BeamContact.Patch;
import net.ty.createcraftedbeginning.content.opticalpower.laser.geometry.BeamTerminal;
import net.ty.createcraftedbeginning.content.opticalpower.laser.geometry.BeamTerminal.Face;
import net.ty.createcraftedbeginning.content.opticalpower.laser.geometry.OpticalPlane;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.awt.geom.Area;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.UnaryOperator;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class BeamTerminalQuery {
    private static final double EPSILON = 1.0E-9;
    private static final int MAX_PATCHES = 4096;

    private final BeamState beam;
    private final BeamState relativeBeam;
    private final Vec3 localOrigin;
    private final LaserQuerySpace space;
    private final @Nullable OpticalPlane localStart;
    private final BlockPos pos;
    private final Vec3 anchor;
    private final List<BeamSweepSection> volumes;
    private final List<AABB> obstacles;
    private final List<AABB> receiving;
    private final int budget;
    private int tests;

    BeamTerminalQuery(BeamState beam, LaserQuerySpace space, BlockPos pos, double range, @Nullable OpticalPlane startPlane, List<AABB> obstacles, List<AABB> receiving, int budget) {
        this.beam = beam;
        this.space = space;
        this.pos = pos;
        anchor = Vec3.atLowerCornerOf(pos);
        BeamFrame frame = beam.frame();
        relativeBeam = new BeamState(new BeamFrame(Vec3.ZERO, frame.direction(), frame.transverseAxis()), beam.profile(), beam.fluxLm(), beam.footprint());
        localOrigin = space.localPosition(frame.origin()).subtract(anchor);
        List<BeamSweepSection> sections = new ArrayList<>();
        localStart = startPlane == null ? null : new OpticalPlane(space.localPosition(startPlane.point()).subtract(anchor), covector(startPlane.normal()));
        for (BeamSweepSection section : BeamSweepSection.create(relativeBeam, range, null)) {
            BeamSweepSection local = section.transform(point -> localOrigin.add(space.localVector(point)));
            if (localStart != null) {
                local = local.clip(localStart);
            }
            if (local == null) {
                continue;
            }

            sections.add(local);
        }
        volumes = List.copyOf(sections);
        this.obstacles = obstacles;
        this.receiving = receiving;
        this.budget = budget;
    }

    private static double cross(Point first, Point second, Point third) {
        double u = first.u();
        double v = first.v();
        return (second.u() - u) * (third.v() - v) - (second.v() - v) * (third.u() - u);
    }

    int tests() {
        return tests;
    }

    @Nullable BeamTerminal resolve(List<Obstruction> obstructions, double reach) {
        List<BeamSweepSection> shadows = new ArrayList<>();
        for (Obstruction obstruction : obstructions) {
            LaserQuerySpace obstacleSpace = obstruction.space();
            if (obstruction.distance() > reach || obstacleSpace == space && obstruction.pos().equals(pos)) {
                continue;
            }

            if (!takeShapeTest()) {
                return null;
            }

            BeamSweepSection shadow = obstruction.volume().transform(obstruction.toBox()).clip(obstruction.box());
            if (shadow == null) {
                continue;
            }

            shadows.add(shadow.transform(point -> {
                Vec3 local = obstruction.toSpace().apply(point);
                if (obstacleSpace == space) {
                    return local.subtract(anchor);
                }

                return space.localPosition(obstacleSpace.transformPosition(local), anchor);
            }));
        }
        List<Face> faces = new ArrayList<>();
        Area covered = new Area();
        BeamFrame frame = beam.frame();
        Vec3 worldDirection = frame.direction();
        Vec3 worldHorizontal = frame.transverseAxis();
        Vec3 worldVertical = frame.getSecondTransverseAxis();
        Vec3 direction = space.localVector(worldDirection);
        Vec3 horizontal = space.localVector(worldHorizontal);
        Vec3 vertical = space.localVector(worldVertical);
        BeamFootprint beamFootprint = beam.footprint();
        BeamProfile profile = beam.profile();
        double maxSlope = Math.abs(profile.widthSlope()) / 2;
        BeamRegion domain = beamFootprint.domain();
        Area source = domain.toArea();
        double sourceArea = domain.area();
        int patchCount = 0;
        for (AABB box : receiving) {
            for (Direction face : Iterate.directions) {
                Axis axis = face.getAxis();
                Vec3 normal = Vec3.atLowerCornerOf(face.getNormal());
                int step = face.getAxisDirection().getStep();
                double plane = step > 0 ? box.max(axis) : box.min(axis);
                Vec3 center = box.getCenter();
                Vec3 planePoint = center.add(normal.scale((plane - center.get(axis)) * step));
                AABB surfaceBox = switch (axis) {
                    case X -> new AABB(plane, box.minY, box.minZ, plane, box.maxY, box.maxZ);
                    case Y -> new AABB(box.minX, plane, box.minZ, box.maxX, plane, box.maxZ);
                    case Z -> new AABB(box.minX, box.minY, plane, box.maxX, box.maxY, plane);
                };
                List<Patch> patches = new ArrayList<>();
                Area faceCoverage = new Area();
                double forward = direction.dot(normal);
                double across = horizontal.dot(normal);
                double up = vertical.dot(normal);
                boolean approaches = volumes.size() > 1 && domain.vertices().stream().allMatch(point -> forward + maxSlope * Math.abs(across * point.u() + up * point.v()) < 0);
                for (int spanIndex = 0; spanIndex < volumes.size(); spanIndex++) {
                    BeamSweepSection volume = volumes.get(spanIndex);
                    if (!takeShapeTest()) {
                        return null;
                    }

                    BeamSweepSection contact = volume.clip(surfaceBox);
                    if (contact == null) {
                        continue;
                    }

                    Span span = volume.span();
                    double from = span.from();
                    double to = span.to();
                    double slope = span.radiusSlope();
                    BeamRegion footprint = clipAtDistance(domain, from, axis, plane, -step, horizontal, vertical);
                    footprint = clipAtDistance(footprint, to, axis, plane, step, horizontal, vertical);
                    if (footprint.vertices().isEmpty()) {
                        continue;
                    }

                    Area visible = footprint.clip(slope * across, slope * up, forward + EPSILON).toArea();
                    if (!receivesFootprint(footprint, from, to, box, face, plane)) {
                        visible.intersect(project(contact.points().stream().map(point -> point.subtract(normal.scale(point.subtract(planePoint).dot(normal)))).toList()).toArea());
                    }
                    if (visible.isEmpty()) {
                        continue;
                    }

                    OpticalPlane receivingPlane = new OpticalPlane(planePoint, normal);
                    OpticalPlane front = new OpticalPlane(planePoint.add(normal.scale(2 * BeamSweepSection.CONTACT_TOLERANCE)), normal);
                    for (int earlier = 0; earlier <= spanIndex; earlier++) {
                        BeamSweepSection upstream = volumes.get(earlier);
                        if (earlier == spanIndex || approaches) {
                            upstream = upstream.clip(front);
                        }
                        if (upstream == null) {
                            continue;
                        }

                        for (AABB obstacle : obstacles) {
                            if (!takeShapeTest()) {
                                return null;
                            }

                            BeamSweepSection shadow = upstream.clip(obstacle);
                            if (shadow == null) {
                                continue;
                            }

                            visible.subtract(project(shadow.points()).toArea());
                        }
                    }
                    for (BeamSweepSection shadow : shadows) {
                        double shadowStart = shadow.span().from();
                        if (shadowStart > from) {
                            continue;
                        }

                        BeamSweepSection upstream = shadow;
                        if (shadowStart == from || approaches) {
                            if (!takeShapeTest()) {
                                return null;
                            }

                            upstream = shadow.clip(receivingPlane);
                            if (upstream == null || upstream.points().stream().noneMatch(point -> point.subtract(planePoint).dot(normal) > BeamSweepSection.CONTACT_TOLERANCE)) {
                                continue;
                            }
                        }
                        visible.subtract(project(upstream.points()).toArea());
                    }
                    visible.subtract(covered);
                    if (visible.isEmpty() || BeamRegion.area(visible) <= 1.0E-12) {
                        continue;
                    }

                    List<BeamRegion> regions = patchCount < MAX_PATCHES && visible.equals(footprint.toArea()) ? List.of(footprint) : BeamRegion.partition(visible, MAX_PATCHES - patchCount);
                    if (regions.isEmpty()) {
                        return null;
                    }

                    Density density = null;
                    if (slope != 0) {
                        double radius = profile.advance(from).radius();
                        double initialRadius = profile.radius();
                        Vec3 focus = worldDirection.scale(from - radius / slope).subtract(worldHorizontal.scale(initialRadius * beamFootprint.horizontalOffset())).subtract(worldVertical.scale(initialRadius * beamFootprint.verticalOffset()));
                        density = new Density(localOrigin.add(space.localVector(focus)), covector(worldDirection), covector(worldHorizontal), covector(worldVertical), slope, 1 / sourceArea);
                    }
                    for (BeamRegion region : regions) {
                        List<Vec3> vertices = new ArrayList<>();
                        for (Point point : region.vertices()) {
                            Vec3 start = localPoint(from, point);
                            Vec3 end = localPoint(to, point);
                            Vec3 delta = end.subtract(start);
                            double fraction = planePoint.subtract(start).dot(normal) / delta.dot(normal);
                            vertices.add(start.add(delta.scale(fraction)));
                        }
                        Patch patch = new Patch(vertices, region.area() / sourceArea, density);
                        if (patch.area() <= EPSILON * EPSILON) {
                            continue;
                        }

                        patches.add(patch);
                        faceCoverage.add(region.toArea());
                        patchCount++;
                    }
                    covered.add(visible);
                }
                if (patches.isEmpty()) {
                    continue;
                }

                faces.add(new Face(face, plane, patches, faceCoverage.equals(source)));
            }
        }
        return new BeamTerminal(faces, space.transformPosition(anchor), space.x(), space.y(), space.z());
    }

    private BeamRegion clipAtDistance(BeamRegion region, double distance, Axis axis, double plane, int sign, Vec3 horizontal, Vec3 vertical) {
        double radius = beam.profile().advance(distance).radius();
        double center = localPoint(distance, new Point(0, 0)).get(axis);
        return region.clip(sign * radius * horizontal.get(axis), sign * radius * vertical.get(axis), sign * (center - plane));
    }

    private boolean receivesFootprint(BeamRegion region, double startDistance, double endDistance, AABB box, Direction face, double plane) {
        Axis axis = face.getAxis();
        Axis u = AxisCycle.FORWARD.cycle(axis);
        Axis v = AxisCycle.BACKWARD.cycle(axis);
        for (Point vertex : region.vertices()) {
            Vec3 from = localPoint(startDistance, vertex);
            Vec3 to = localPoint(endDistance, vertex);
            double start = from.get(axis);
            double travel = to.get(axis) - start;
            if (travel * face.getAxisDirection().getStep() >= 0) {
                return false;
            }

            double fraction = (plane - start) / travel;
            Vec3 hit = from.lerp(to, fraction);
            double hitU = hit.get(u);
            double hitV = hit.get(v);
            if (hitU < box.min(u) || hitU > box.max(u) || hitV < box.min(v) || hitV > box.max(v)) {
                return false;
            }

            if (localStart != null && hit.subtract(localStart.point()).dot(localStart.normal()) < 0) {
                return false;
            }
        }
        return true;
    }

    private Vec3 localPoint(double distance, Point point) {
        return localOrigin.add(space.localVector(BeamContact.point(relativeBeam, distance, point.u(), point.v())));
    }

    private boolean takeShapeTest() {
        if (tests >= budget) {
            return false;
        }

        tests++;
        return true;
    }

    private Vec3 covector(Vec3 vector) {
        return new Vec3(space.x().dot(vector), space.y().dot(vector), space.z().dot(vector));
    }

    private BeamRegion project(List<Vec3> vertices) {
        BeamFrame frame = beam.frame();
        double initialRadius = beam.profile().radius();
        Vec3 direction = covector(frame.direction());
        Vec3 horizontal = covector(frame.transverseAxis());
        Vec3 vertical = covector(frame.getSecondTransverseAxis());
        List<Point> points = new ArrayList<>();
        for (Vec3 local : vertices) {
            Vec3 delta = local.subtract(localOrigin);
            double distance = Math.max(0, delta.dot(direction));
            double radius = beam.profile().advance(distance).radius();
            points.add(new Point((delta.dot(horizontal) + initialRadius * beam.footprint().horizontalOffset()) / radius, (delta.dot(vertical) + initialRadius * beam.footprint().verticalOffset()) / radius));
        }
        points = points.stream().distinct().sorted(Comparator.comparingDouble(Point::u).thenComparingDouble(Point::v)).toList();
        if (points.size() < 3) {
            return new BeamRegion(List.of());
        }

        List<Point> hull = new ArrayList<>();
        for (Point point : points) {
            while (hull.size() >= 2 && cross(hull.get(hull.size() - 2), hull.getLast(), point) <= 0) {
                hull.removeLast();
            }
            hull.add(point);
        }
        int lower = hull.size();
        for (int index = points.size() - 2; index >= 0; index--) {
            Point point = points.get(index);
            while (hull.size() > lower && cross(hull.get(hull.size() - 2), hull.getLast(), point) <= 0) {
                hull.removeLast();
            }
            hull.add(point);
        }
        hull.removeLast();
        return new BeamRegion(hull);
    }

    record Obstruction(LaserQuerySpace space, BlockPos pos, BeamSweepSection volume, AABB box, UnaryOperator<Vec3> toBox, UnaryOperator<Vec3> toSpace, double distance) {}
}
