package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.api.optics.MirrorPlate;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record MirrorStrike(double distance, @Nullable Vec3 normal, @Nullable BeamContact impact) {
    private static final double PARALLEL_TOLERANCE = 1.0E-6;

    static MirrorStrike find(MirrorPlate geometry, BlockPos owner, Vec3 start, Vec3 heading, Vec3 transverse, double limit) {
        return find(geometry, owner, start, heading, transverse, BeamWidthProfile.ONE_PIXEL, limit, true, false);
    }

    static MirrorStrike find(MirrorPlate geometry, BlockPos owner, Vec3 start, Vec3 heading, Vec3 transverse, BeamWidthProfile profile, double limit, boolean reflect, boolean departing) {
        return find(geometry, start.subtract(Vec3.atCenterOf(owner)), heading, transverse, profile, limit, reflect, departing, 1);
    }

    static MirrorStrike find(MirrorPlate geometry, Vec3 fromCenter, Vec3 heading, Vec3 transverse, BeamWidthProfile profile, double limit, boolean reflect, boolean departing, double size) {
        Vec3 origin = geometry.toLocal(fromCenter);
        Vec3 direction = geometry.toLocal(heading);
        Vec3 localTransverse = geometry.toLocal(transverse);
        SquareBeamSweep local;
        TaperedBeamSweep tapered = null;
        if (profile == BeamWidthProfile.ONE_PIXEL || profile.slope() == 0 && profile.widthAt(0) == BeamWidthProfile.PIXEL) {
            local = new SquareBeamSweep(direction, localTransverse);
        }
        else {
            tapered = new TaperedBeamSweep(direction, localTransverse, profile, limit);
            local = tapered.frame;
        }

        List<AABB> boxes = geometry.plateBoxes();
        AABB pane = boxes.getLast();
        Vec3 ray = local.direction;
        double plane = Math.copySign(pane.maxZ, departing ? ray.z : -ray.z);
        double frame = Double.POSITIVE_INFINITY;
        double facingFrame = Double.POSITIVE_INFINITY;
        AABB firstBox = boxes.getFirst();
        AABB facingBox = firstBox;
        for (int i = 0; i < boxes.size() - 1; i++) {
            AABB box = boxes.get(i);
            double depth = entry(local, tapered, origin, box, box.minZ, box.maxZ, size);
            if (depth < frame) {
                frame = depth;
                firstBox = box;
            }
            if (!reflect && !departing) {
                continue;
            }

            double low = plane > 0 ? plane : box.minZ;
            double high = plane > 0 ? box.maxZ : plane;
            double clipped = entry(local, tapered, origin, box, low, high, size);
            if (!(clipped < facingFrame)) {
                continue;
            }

            facingFrame = clipped;
            facingBox = new AABB(box.minX, box.minY, low, box.maxX, box.maxY, high);
        }
        if (departing) {
            return hard(facingFrame, facingBox, size, geometry, origin, local, profile);
        }

        double glass = entry(local, tapered, origin, pane, pane.minZ, pane.maxZ, size);
        double first = Math.min(glass, frame);
        if (glass < frame) {
            firstBox = pane;
        }

        if (!reflect || glass > limit || frame <= glass || Math.abs(ray.z) < PARALLEL_TOLERANCE) {
            return hard(first, firstBox, size, geometry, origin, local, profile);
        }

        plane *= size;
        double center = (plane - origin.z) / ray.z;
        if (center < 0 || center > limit) {
            return hard(first, firstBox, size, geometry, origin, local, profile);
        }

        if (facingFrame <= limit) {
            return hard(first, firstBox, size, geometry, origin, local, profile);
        }

        if (tapered != null) {
            if (!MirrorFootprint.fits(local, profile, origin, plane, pane.maxX * size, center)) {
                return hard(first, firstBox, size, geometry, origin, local, profile);
            }

            return new MirrorStrike(center, geometry.normal(), null);
        }

        Vec3 u = localTransverse.normalize().scale(StraightLaserQuery.HALF_WIDTH);
        Vec3 v = ray.cross(u).normalize().scale(StraightLaserQuery.HALF_WIDTH);
        Vec3 onPlane = origin.add(ray.scale(center));
        double xmax = Math.abs(onPlane.x) + Math.abs(u.x - u.z * ray.x / ray.z) + Math.abs(v.x - v.z * ray.x / ray.z);
        double ymax = Math.abs(onPlane.y) + Math.abs(u.y - u.z * ray.y / ray.z) + Math.abs(v.y - v.z * ray.y / ray.z);
        if (Math.max(xmax, ymax) > pane.maxX * size) {
            return hard(first, firstBox, size, geometry, origin, local, profile);
        }

        return new MirrorStrike(center, geometry.normal(), null);
    }

    static Vec3 reflected(Vec3 vector, Vec3 normal) {
        return vector.subtract(normal.scale(2 * vector.dot(normal))).normalize();
    }

    private static MirrorStrike hard(double depth, AABB box, double size, MirrorPlate geometry, Vec3 start, SquareBeamSweep frame, BeamWidthProfile profile) {
        if (!Double.isFinite(depth)) {
            return new MirrorStrike(depth, null, null);
        }

        AABB scaled = new AABB(box.minX * size, box.minY * size, box.minZ * size, box.maxX * size, box.maxY * size, box.maxZ * size);
        Vec3 direction = frame.direction;
        BeamContact contact = BeamContact.onBox(scaled, start.add(direction.scale(depth)), direction, frame.transverse, profile.widthAt(depth));
        if (contact == null) {
            return new MirrorStrike(depth, null, null);
        }

        return new MirrorStrike(depth, null, contact.rotated(geometry::toWorld));
    }

    private static double entry(SquareBeamSweep local, @Nullable TaperedBeamSweep tapered, Vec3 origin, AABB box, double low, double high, double size) {
        double minX = box.minX * size - origin.x;
        double minY = box.minY * size - origin.y;
        double minZ = low * size - origin.z;
        double maxX = box.maxX * size - origin.x;
        double maxY = box.maxY * size - origin.y;
        double maxZ = high * size - origin.z;
        if (tapered != null) {
            return tapered.firstContact(minX, minY, minZ, maxX, maxY, maxZ);
        }

        return local.firstContact(minX, minY, minZ, maxX, maxY, maxZ, false);
    }
}
