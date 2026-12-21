package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile.Span;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticalSection.End;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticalSection.Patch;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class OpticalProjection {
    private static final double EDGE_ERROR = 64 * Math.ulp(0.5);

    private final double closedEnd;
    private final Vec3 ray;
    private final Vec3 u;
    private final Vec3 v;
    private final List<Interval> spans = new ArrayList<>();

    OpticalProjection(SquareBeamSweep frame, BeamWidthProfile profile, double limit) {
        this(frame, profile, limit, false);
    }

    OpticalProjection(SquareBeamSweep frame, BeamWidthProfile profile, double limit, boolean includeEnd) {
        closedEnd = includeEnd ? limit : Double.POSITIVE_INFINITY;
        ray = frame.direction;
        u = frame.transverse;
        v = ray.cross(u);
        double slope = profile.slope();
        double focus = slope == 0 ? Double.POSITIVE_INFINITY : -profile.signedWidth() / slope;
        for (Span span : profile.spans(limit)) {
            double from = Math.max(0, span.from());
            double to = Math.min(limit, span.to());
            if (from < focus && focus < to) {
                add(profile, span, from, focus);
                from = focus;
            }
            if (from >= to && (closedEnd != 0 || !spans.isEmpty())) {
                continue;
            }

            add(profile, span, from, to);
        }
    }

    static boolean visible(List<Vec3> polygon) {
        double area = VisibleBeamFaces.signedArea(polygon);
        if (area <= 0) {
            return false;
        }

        if (area > EDGE_ERROR) {
            return true;
        }

        Vec3 first = polygon.getFirst();
        Vec3 previous = polygon.getLast();
        boolean aligned = true;
        double span = 0;
        for (Vec3 p : polygon) {
            span = Math.max(span, Math.max(Math.abs(p.x - first.x), Math.abs(p.y - first.y)));
            aligned &= p.x == previous.x || p.y == previous.y;
            previous = p;
        }
        return aligned || area > EDGE_ERROR * span;
    }

    void box(BlockPos owner, AABB box, List<Face> faces) {
        for (Interval span : spans) {
            inside(owner, box, span, faces);
            for (Direction side : Iterate.directions) {
                project(owner, box, side, span, faces);
            }
        }
    }

    void opening(BlockPos owner, AABB box, Direction side, List<Face> faces) {
        for (Interval span : spans) {
            project(owner, box, side, span, faces);
        }
    }

    private void add(BeamWidthProfile profile, Span span, double from, double to) {
        double sign = Math.copySign(1, profile.signedWidthAt((from + to) / 2));
        spans.add(new Interval(from, to, sign * span.intercept(), sign * span.slope(), sign * profile.widthAt(from), sign * profile.widthAt(to)));
    }

    private void inside(BlockPos owner, AABB box, Interval span, List<Face> faces) {
        double t = span.from();
        double width = span.entryWidth();
        double half = Math.abs(width) / 2;
        Window region = new Window();
        for (Axis axis : Axis.values()) {
            double speed = ray.get(axis);
            double near = Math.fma(speed, t, -box.min(axis));
            double far = Math.fma(-speed, t, box.max(axis));
            double extent = half * (Math.abs(u.get(axis)) + Math.abs(v.get(axis)));
            if (near <= -extent || far <= -extent) {
                return;
            }

            if (near < extent) {
                clipAt(region, axis, near, width);
            }
            if (far < extent) {
                clipAt(region, axis, far, -width);
            }
            if (region.polygon.isEmpty()) {
                return;
            }
        }
        if (!visible(region.polygon)) {
            return;
        }

        faces.add(new Face(owner, region, span, null, t, 0));
    }

    private void project(BlockPos owner, AABB box, Direction side, Interval span, List<Face> faces) {
        Axis axis = side.getAxis();
        int sign = side.getAxisDirection().getStep();
        double plane = sign < 0 ? box.min(axis) : box.max(axis);
        double speed = ray.get(axis);
        double incidence = span.intercept() * speed + span.slope() * plane;
        double entryWidth = span.entryWidth();
        if (sign * incidence * entryWidth >= 0) {
            return;
        }

        double end = span.to();
        Window region = new Window();
        clipAt(region, axis, sign * Math.fma(speed, span.from(), -plane), sign * entryWidth);
        clipAt(region, axis, sign * Math.fma(-speed, end, plane), -sign * span.exitWidth());
        if (region.polygon.isEmpty()) {
            return;
        }

        for (Axis other : Axis.values()) {
            if (axis == other) {
                continue;
            }

            clipEdge(region, span, axis, plane, other, box.min(other), sign);
            clipEdge(region, span, axis, plane, other, box.max(other), -sign);
        }
        if (!visible(region.polygon)) {
            return;
        }

        Face face = new Face(owner, region, span, side, plane, -sign * incidence);
        if (end != closedEnd && region.polygon.stream().noneMatch(p -> face.depth(p) < end)) {
            return;
        }

        faces.add(face);
    }

    private void clipAt(Window region, Axis axis, double offset, double width) {
        region.clip(new Cut(width * u.get(axis), width * v.get(axis), offset));
    }

    private void clipEdge(Window region, Interval span, Axis axis, double plane, Axis other, double edge, int sign) {
        double speed = ray.get(axis);
        double lateral = ray.get(other);
        double first = speed * edge;
        double second = lateral * plane;
        double error = Math.fma(speed, edge, -first) - Math.fma(lateral, plane, -second);
        double offset = first - second + error;
        double intercept = span.intercept();
        double slope = span.slope();
        double primary = intercept * speed + slope * plane;
        double secondary = intercept * lateral + slope * edge;
        double dx = secondary * u.get(axis) - primary * u.get(other);
        double dy = secondary * v.get(axis) - primary * v.get(other);
        region.clip(new Cut(sign * dx, sign * dy, sign * offset));
    }

    private record Interval(double from, double to, double intercept, double slope, double entryWidth, double exitWidth) {
    }

    private record Cut(double dx, double dy, double offset) {
        private List<Vec3> clip(List<Vec3> polygon, int sign) {
            if (dx == 0 && dy != 0) {
                double y = -offset / dy;
                return BeamPolygon.clip(polygon, q -> sign * dy * (q.y - y), Axis.Y, y);
            }

            if (dy == 0 && dx != 0) {
                double x = -offset / dx;
                return BeamPolygon.clip(polygon, q -> sign * dx * (q.x - x), Axis.X, x);
            }

            return BeamPolygon.clip(polygon, q -> sign * (offset + (dx * q.x + dy * q.y)));
        }
    }

    private static final class Window {
        private List<Vec3> polygon = VisibleBeamFaces.APERTURE;
        private final List<Cut> cuts = new ArrayList<>(4);

        private void clip(Cut cut) {
            double extent = (Math.abs(cut.dx) + Math.abs(cut.dy)) / 2;
            if (cut.offset >= extent || polygon.isEmpty()) {
                return;
            }

            if (cut.offset <= -extent) {
                polygon = List.of();
                return;
            }

            List<Vec3> clipped = cut.clip(polygon, 1);
            if (clipped == polygon) {
                return;
            }

            polygon = clipped;
            cuts.add(cut);
        }
    }

    final class Face {
        final BlockPos owner;
        final List<Vec3> polygon;
        private final Interval span;
        final @Nullable Direction side;
        private final double plane;
        private final double weight;
        private final List<Cut> cuts;

        private Face(BlockPos owner, Window region, Interval span, @Nullable Direction side, double plane, double weight) {
            this.owner = owner;
            polygon = region.polygon;
            cuts = region.cuts;
            this.span = span;
            this.side = side;
            this.plane = plane;
            this.weight = weight;
        }

        boolean in(OpticalProjection projection) {
            return OpticalProjection.this == projection;
        }

        double depth(Vec3 q) {
            return Math.clamp(numerator(q) / denominator(q), span.from(), span.to());
        }

        // Both depths use the same affine width. The quadratic terms cancel before clipping.
        List<Vec3> partition(List<Vec3> region, @Nullable Face other, List<List<Vec3>> rest) {
            if (other != null && span.from() > other.span.from()) {
                return List.of();
            }

            for (Cut cut : cuts) {
                List<Vec3> outside = cut.clip(region, -1);
                if (visible(outside)) {
                    rest.add(outside);
                }
                region = cut.clip(region, 1);
                if (VisibleBeamFaces.signedArea(region) <= 0) {
                    return List.of();
                }
            }
            if (other != null && span.from() == other.span.from()) {
                List<Vec3> behind = BeamPolygon.clip(region, q -> numerator(q) * other.denominator(q) - other.numerator(q) * denominator(q));
                if (visible(behind)) {
                    rest.add(behind);
                }
                region = BeamPolygon.clip(region, q -> other.numerator(q) * denominator(q) - numerator(q) * other.denominator(q));
                if (region.stream().noneMatch(q -> depth(q) < other.depth(q))) {
                    return List.of();
                }
            }
            return region;
        }

        Patch patch(List<Vec3> region, End end) {
            return new Patch(region.stream().map(q -> new Vec3(q.x, q.y, depth(q))).toList(), end);
        }

        double projectedArea(List<Vec3> region) {
            Vec3 a = region.getFirst();
            Vec3 b = region.get(1);
            double previous = denominator(b);
            double sum = 0;
            for (int i = 2; i < region.size(); i++) {
                Vec3 c = region.get(i);
                double current = denominator(c);
                double cross = (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x);
                sum += cross / (previous * current);
                previous = current;
                b = c;
            }
            return sum * weight * weight / (2 * denominator(a));
        }

        PortFootprint.Patch footprint(List<Vec3> region, Vec3 local, Direction side) {
            Axis normal = side.getAxis();
            Axis h = normal == Axis.X ? Axis.Z : Axis.X;
            Axis vert = normal == Axis.Y ? Axis.Z : Axis.Y;
            List<Vec3> points = new ArrayList<>(region.size());
            for (Vec3 q : region) {
                double n = numerator(q);
                double d = denominator(q);
                double x = (ray.get(h) * n + weight * spread(q, h)) / d;
                double y = (ray.get(vert) * n + weight * spread(q, vert)) / d;
                points.add(new Vec3(local.get(h) + x, local.get(vert) + y, 0));
            }
            if (VisibleBeamFaces.signedArea(points) < 0) {
                points = points.reversed();
            }
            double sign = Math.copySign(1, weight);
            double du = sign * span.slope() * ray.get(h);
            double dv = sign * span.slope() * ray.get(vert);
            Vec3 anchor = points.getFirst();
            double base = Math.abs(span.intercept() + span.slope() * depth(region.getFirst())) - du * anchor.x - dv * anchor.y;
            return new PortFootprint.Patch(points, Math.abs(weight), base, du, dv);
        }

        private double spread(Vec3 q, Axis axis) {
            return u.get(axis) * q.x + v.get(axis) * q.y;
        }

        private double numerator(Vec3 q) {
            if (side == null) {
                return plane;
            }

            return -side.getAxisDirection().getStep() * (plane - span.intercept() * spread(q, side.getAxis()));
        }

        private double denominator(Vec3 q) {
            if (side == null) {
                return 1;
            }

            Axis n = side.getAxis();
            return -side.getAxisDirection().getStep() * (ray.get(n) + span.slope() * spread(q, n));
        }
    }
}
