package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile.Span;
import net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber.PhotothermalChamberPort;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record PortFootprint(double fraction, double area, double near, double far, List<Patch> patches) {
    private static final double FULL_FRACTION_THRESHOLD = 0.999999999999;

    public PortFootprint {
        patches = List.copyOf(patches);
    }

    public static @Nullable PortFootprint axial(BlockPos owner, PhotothermalChamberPort port, StraightLaserHit end, double width) {
        Axis normal = port.getDirection().getAxis();
        Vec3 local = end.center().subtract(Vec3.atLowerCornerOf(owner));
        AABB box = port.getReceivingShape().bounds();
        return clipAxial(box, normal, local, width, end.distance());
    }

    public static @Nullable PortFootprint axial(BlockPos owner, PhotothermalChamberPort port, StraightLaserHit end, BeamWidthProfile profile) {
        Direction side = port.getDirection();
        Axis normal = side.getAxis();
        Vec3 local = end.center().subtract(Vec3.atLowerCornerOf(owner));
        AABB box = port.getReceivingShape().bounds();
        int sign = side.getAxisDirection().getStep();
        double plane = sign < 0 ? box.min(normal) : box.max(normal);
        double distance = end.distance() + sign * (local.get(normal) - plane);
        return clipAxial(box, normal, local, profile.widthAt(distance), distance);
    }

    static @Nullable PortFootprint measure(BlockPos owner, PhotothermalChamberPort port, Direction side, Vec3 start, SquareBeamSweep frame, BeamWidthProfile profile, double range) {
        AABB opening = port.getReceivingShape().bounds();
        return measure(side, opening, port.frontCenter(BlockPos.ZERO).get(side.getAxis()), start.subtract(Vec3.atLowerCornerOf(owner)), frame, profile, range);
    }

    static @Nullable PortFootprint measure(Direction side, AABB box, double plane, Vec3 origin, SquareBeamSweep frame, BeamWidthProfile profile, double range) {
        Axis n = side.getAxis();
        Axis h = n == Axis.X ? Axis.Z : Axis.X;
        Axis v = n == Axis.Y ? Axis.Z : Axis.Y;
        int sign = side.getAxisDirection().getStep();
        double offset = plane - origin.get(n);
        double minH = box.min(h);
        double minV = box.min(v);
        Vec3 corner = Vec3.ZERO.with(n, plane).with(h, minH).with(v, minV).subtract(origin);
        Vec3 nextCorner = corner.add(Vec3.ZERO.with(h, box.max(h) - minH));
        Vec3 verticalEdge = Vec3.ZERO.with(v, box.max(v) - minV);
        List<Vec3> opening = List.of(corner, nextCorner, nextCorner.add(verticalEdge), corner.add(verticalEdge));
        Vec3 ray = frame.direction;
        double rayNormal = ray.get(n);
        double rayH = ray.get(h);
        double rayV = ray.get(v);
        double originH = origin.get(h);
        double originV = origin.get(v);
        Vec3 u = frame.transverse;
        Vec3 up = ray.cross(u).normalize();
        List<Vec3> transverseAxes = List.of(u, up);
        List<Patch> patches = new ArrayList<>();
        double fraction = 0;
        double area = 0;
        double near = Double.POSITIVE_INFINITY;
        double far = 0;
        for (Span span : profile.spans(range)) {
            double intercept = span.intercept();
            double slope = span.slope();
            double incidence = rayNormal * intercept + slope * offset;
            if (incidence * sign >= 0) {
                continue;
            }

            double spanStart = span.from();
            double from = Math.max(0, spanStart);
            double to = Math.min(range, span.to());
            if (from >= to || spanStart > 0 && rayH == 0 && rayV == 0 && ray.dot(corner) == from) {
                continue;
            }

            List<Vec3> patch = BeamPolygon.clip(opening, q -> ray.dot(q) - from);
            patch = BeamPolygon.clip(patch, q -> to - ray.dot(q));
            Vec3 halfSlope = ray.scale(slope / 2);
            double halfIntercept = intercept / 2;
            for (Vec3 axis : transverseAxes) {
                Vec3 left = halfSlope.add(axis);
                Vec3 right = halfSlope.subtract(axis);
                patch = BeamPolygon.clip(patch, q -> halfIntercept + left.dot(q));
                patch = BeamPolygon.clip(patch, q -> halfIntercept + right.dot(q));
            }
            if (patch.size() < 3) {
                continue;
            }

            Vec3 first = patch.getFirst();
            double firstH = first.get(h);
            double firstV = first.get(v);
            Vec3 a = patch.getLast();
            double w0 = profile.widthAt(ray.dot(first));
            double u0 = u.dot(first) / w0;
            double v0 = up.dot(first) / w0;
            double wa = profile.widthAt(ray.dot(a));
            double ua = u.dot(a) / wa - u0;
            double va = up.dot(a) / wa - v0;
            double solidArea = 0;
            double rayArea = 0;
            double low = Double.POSITIVE_INFINITY;
            double high = 0;
            for (Vec3 b : patch) {
                double t = ray.dot(b);
                double width = profile.widthAt(t);
                double ub = u.dot(b) / width - u0;
                double vb = up.dot(b) / width - v0;
                rayArea += ua * vb - va * ub;
                solidArea += (a.get(h) - firstH) * (b.get(v) - firstV) - (a.get(v) - firstV) * (b.get(h) - firstH);
                low = Math.min(low, t);
                high = Math.max(high, t);
                a = b;
                ua = ub;
                va = vb;
            }
            if (solidArea == 0 || rayArea == 0) {
                continue;
            }

            List<Vec3> face = patch.stream().map(q -> new Vec3(q.get(h) + originH, q.get(v) + originV, 0)).toList();
            Vec3 anchor = face.getFirst();
            double du = slope * rayH;
            double dv = slope * rayV;
            double weight = Math.abs(incidence);
            patches.add(new Patch(face, weight, w0 - du * anchor.x - dv * anchor.y, du, dv));
            area += Math.abs(solidArea) / 2;
            fraction += Math.abs(rayArea) / 2;
            near = Math.min(near, low);
            far = Math.max(far, high);
        }
        if (area == 0) {
            return null;
        }

        if (fraction >= FULL_FRACTION_THRESHOLD) {
            fraction = 1;
        }
        return new PortFootprint(fraction, area, near, far, patches);
    }

    private static @Nullable PortFootprint clipAxial(AABB box, Axis normal, Vec3 local, double width, double distance) {
        Axis horizontal = normal == Axis.X ? Axis.Z : Axis.X;
        Axis vertical = normal == Axis.Y ? Axis.Z : Axis.Y;
        double centerU = local.get(horizontal);
        double centerV = local.get(vertical);
        double halfWidth = width / 2;
        double left = Math.max(box.min(horizontal), centerU - halfWidth);
        double right = Math.min(box.max(horizontal), centerU + halfWidth);
        double bottom = Math.max(box.min(vertical), centerV - halfWidth);
        double top = Math.min(box.max(vertical), centerV + halfWidth);
        if (right <= left || top <= bottom) {
            return null;
        }

        double area = (right - left) * (top - bottom);
        boolean fullyInside = left == centerU - halfWidth && right == centerU + halfWidth && bottom == centerV - halfWidth && top == centerV + halfWidth;
        double fraction = fullyInside ? 1 : Math.min(1, area / (width * width));
        List<Vec3> polygon = List.of(new Vec3(left, bottom, 0), new Vec3(right, bottom, 0), new Vec3(right, top, 0), new Vec3(left, top, 0));
        return new PortFootprint(fraction, area, distance, distance, List.of(new Patch(polygon, width, width, 0, 0)));
    }

    public record Patch(List<Vec3> polygon, double weight, double baseWidth, double du, double dv) {
        public Patch {
            polygon = List.copyOf(polygon);
        }

        public double width(Vec3 point) {
            return baseWidth + du * point.x + dv * point.y;
        }
    }
}
