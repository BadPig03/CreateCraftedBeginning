package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile.Span;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class TaperedBeamSweep {
    final SquareBeamSweep frame;
    private final List<Span> spans;
    final double range;
    final BeamWidthProfile profile;
    private @Nullable AABB hitBox;
    private @Nullable TaperedBeamSweep outer;

    TaperedBeamSweep(Vec3 heading, Vec3 transverse, BeamWidthProfile profile, double range) {
        this(new SquareBeamSweep(heading, transverse), profile, range);
    }

    TaperedBeamSweep(SquareBeamSweep frame, BeamWidthProfile profile, double range) {
        if (!(range >= 0 && range <= StraightLaserBeam.MAX_RANGE)) {
            throw new IllegalArgumentException("Beam range must be in [0, " + StraightLaserBeam.MAX_RANGE + "] blocks; got " + range + '.');
        }

        double endWidth = profile.widthAt(range);
        if (!Double.isFinite(endWidth)) {
            throw new IllegalArgumentException("Beam width at " + range + " blocks must be finite; got " + endWidth + " for " + profile + '.');
        }

        this.frame = frame;
        this.profile = profile;
        spans = profile.spans(range);
        this.range = range;
    }

    double firstContact(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        return firstContact(minX, minY, minZ, maxX, maxY, maxZ, false);
    }

    double firstContact(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, boolean forwardOnly) {
        if (minX >= maxX || minY >= maxY || minZ >= maxZ) {
            return Double.POSITIVE_INFINITY;
        }

        for (Span span : spans) {
            double hit = frame.firstContact(minX, minY, minZ, maxX, maxY, maxZ, span, forwardOnly);
            if (hit > range) {
                continue;
            }

            return hit;
        }
        return Double.POSITIVE_INFINITY;
    }

    boolean touchesOuter(AABB box) {
        if (!profile.expandsFromStart()) {
            return false;
        }

        if (outer == null) {
            outer = new TaperedBeamSweep(frame, profile.scaled(BeamWidthProfile.OUTER_SCALE), range);
        }

        return Double.isFinite(outer.firstContact(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ));
    }

    double firstBlockContact(Vec3 origin, BlockPos owner, VoxelShape shape) {
        return firstBlockContact(origin, owner, shape, 1);
    }

    double firstBlockContact(Vec3 origin, BlockPos owner, VoxelShape shape, double size) {
        double dx = owner.getX() - origin.x;
        double dy = owner.getY() - origin.y;
        double dz = owner.getZ() - origin.z;
        int pixels = StraightLaserQuery.PIXELS_PER_BLOCK;
        double nearest = Double.POSITIVE_INFINITY;
        hitBox = null;
        for (AABB box : shape.toAabbs()) {
            double minX = dx + Math.floor(box.minX * pixels) / pixels * size;
            double minY = dy + Math.floor(box.minY * pixels) / pixels * size;
            double minZ = dz + Math.floor(box.minZ * pixels) / pixels * size;
            double maxX = dx + Math.ceil(box.maxX * pixels) / pixels * size;
            double maxY = dy + Math.ceil(box.maxY * pixels) / pixels * size;
            double maxZ = dz + Math.ceil(box.maxZ * pixels) / pixels * size;
            double hit = firstContact(minX, minY, minZ, maxX, maxY, maxZ);
            if (!(hit < nearest)) {
                continue;
            }

            nearest = hit;
            hitBox = new AABB(minX, minY, minZ, maxX, maxY, maxZ);
        }
        return nearest;
    }

    @Nullable BeamContact surface(double distance) {
        if (hitBox == null) {
            return null;
        }

        Vec3 direction = frame.direction;
        return BeamContact.onBox(hitBox, direction.scale(distance), direction, frame.transverse, profile.widthAt(distance));
    }
}
