package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record BearingBeamFrame(Vec3 start, Vec3 direction, Vec3 transverse, double length, BeamWidthProfile profile, boolean direct) {
    static BearingBeamFrame axial(Vec3 face, Direction facing, double length) {
        Direction across = facing.getAxis().isVertical() ? Direction.EAST : Direction.UP;
        return new BearingBeamFrame(face, Vec3.atLowerCornerOf(facing.getNormal()), Vec3.atLowerCornerOf(across.getNormal()), length, BeamWidthProfile.ONE_PIXEL, true);
    }

    static AABB axialBounds(BlockPos source, Direction facing, Vec3 end) {
        Vec3 start = Vec3.atCenterOf(source).relative(facing, 0.5);
        double half = StraightLaserQuery.HALF_WIDTH;
        return new AABB(start, end).inflate(half * (1 - Math.abs(facing.getStepX())), half * (1 - Math.abs(facing.getStepY())), half * (1 - Math.abs(facing.getStepZ())));
    }

    AABB bounds(Vec3 from, Vec3 to, SquareBeamSweep frame) {
        double width = Math.max(profile.widthAt(0), profile.widthAt(length));
        Vec3 extent = frame.extent.scale(width / BeamWidthProfile.PIXEL);
        return new AABB(from, to).inflate(extent.x, extent.y, extent.z);
    }

    BoxEntry contact(SquareBeamSweep frame) {
        if (profile.slope() == 0 && profile.widthAt(0) == BeamWidthProfile.PIXEL) {
            return (x0, y0, z0, x1, y1, z1) -> frame.firstContact(x0, y0, z0, x1, y1, z1, direct);
        }

        TaperedBeamSweep sweep = new TaperedBeamSweep(frame, profile, length);
        return (x0, y0, z0, x1, y1, z1) -> sweep.firstContact(x0, y0, z0, x1, y1, z1, direct);
    }

    @FunctionalInterface
    interface BoxEntry {
        double first(double x0, double y0, double z0, double x1, double y1, double z1);
    }
}
