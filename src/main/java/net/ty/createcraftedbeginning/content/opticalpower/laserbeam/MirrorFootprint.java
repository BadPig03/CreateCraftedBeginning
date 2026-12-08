package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile.Span;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class MirrorFootprint {
    private MirrorFootprint() {
    }

    static boolean fits(SquareBeamSweep frame, BeamWidthProfile profile, Vec3 origin, double plane, double halfSize, double centerDistance) {
        Vec3 u = frame.transverse;
        Vec3 ray = frame.direction;
        Vec3 v = ray.cross(u).normalize();
        double depthPerWidth = (Math.abs(u.z) + Math.abs(v.z)) / (2 * Math.abs(ray.z));
        double slope = profile.slope();
        double signedWidth = profile.signedWidthAt(centerDistance);
        double before = BeamWidthProfile.crossingReach(signedWidth, -slope, depthPerWidth);
        double after = BeamWidthProfile.crossingReach(signedWidth, slope, depthPerWidth);
        Vec3 contact = new Vec3(origin.x + ray.x * centerDistance, origin.y + ray.y * centerDistance, plane);
        double extent = halfSize * (Math.abs(ray.x) + Math.abs(ray.y));
        double offset = contact.x * ray.x + contact.y * ray.y;
        if (before > extent + offset || after > extent - offset) {
            return false;
        }

        double length = before + after;
        Vec3 start = contact.subtract(ray.scale(before));
        BeamWidthProfile crossing = new BeamWidthProfile(signedWidth - slope * before, slope);
        for (Span span : crossing.spans(length)) {
            double from = Math.max(0, span.from());
            double to = Math.min(length, span.to());
            Vec3[] near = corners(start.add(ray.scale(from)), u, v, crossing.widthAt(from));
            Vec3[] far = corners(start.add(ray.scale(to)), u, v, crossing.widthAt(to));
            for (int i = 0; i < near.length; i++) {
                int next = (i + 1) % near.length;
                Vec3 nearCorner = near[i];
                Vec3 farCorner = far[i];
                if (!edgeFits(nearCorner, near[next], plane, halfSize) || !edgeFits(farCorner, far[next], plane, halfSize) || !edgeFits(nearCorner, farCorner, plane, halfSize)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean edgeFits(Vec3 a, Vec3 b, double plane, double halfSize) {
        if (a.z < plane && b.z < plane || a.z > plane && b.z > plane) {
            return true;
        }

        if (a.z == b.z) {
            return Math.abs(a.x) <= halfSize && Math.abs(a.y) <= halfSize && Math.abs(b.x) <= halfSize && Math.abs(b.y) <= halfSize;
        }

        double t = (plane - a.z) / (b.z - a.z);
        return Math.abs(a.x + (b.x - a.x) * t) <= halfSize && Math.abs(a.y + (b.y - a.y) * t) <= halfSize;
    }

    private static Vec3[] corners(Vec3 center, Vec3 u, Vec3 v, double width) {
        double halfWidth = width / 2;
        Vec3 horizontal = u.scale(halfWidth);
        Vec3 left = center.subtract(horizontal);
        Vec3 right = center.add(horizontal);
        Vec3 height = v.scale(halfWidth);
        return new Vec3[]{left.subtract(height), right.subtract(height), right.add(height), left.add(height)};
    }
}
