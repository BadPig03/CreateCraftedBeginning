package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.api.optics.AxialLens;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticStrike.Pass;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record LensStrike(double distance, boolean transmits, @Nullable BeamContact impact) {
    static @Nullable OpticStrike find(AxialLens lens, BlockPos pos, Vec3 start, TaperedBeamSweep sweep, boolean leaving, boolean interact, @Nullable Direction travel) {
        SquareBeamSweep frame = sweep.frame;
        Direction facing = lens.facing();
        Axis axis = facing.getAxis();
        Direction side = frame.direction.get(axis) * facing.getAxisDirection().getStep() < 0 ? facing.getOpposite() : facing;
        VoxelShape exitFrame = lens.halfFrame(side);
        if (leaving) {
            double depth = sweep.firstBlockContact(start, pos, exitFrame);
            return new OpticStrike(depth, null, null, sweep.surface(depth));
        }

        if (!interact || travel != null && (travel.getAxis() != axis || Vec3.atCenterOf(pos).subtract(start).with(axis, 0).lengthSqr() != 0)) {
            return null;
        }

        double plane = frame.lensPlane(start, pos, axis);
        if (!Double.isFinite(plane)) {
            return null;
        }

        BeamWidthProfile profile = sweep.profile;
        double signedWidth = profile.signedWidthAt(plane);
        double outgoingSlope = profile.slope() + lens.slopeChange(signedWidth);
        LensStrike strike = checkFrames(pos, axis, lens.halfFrame(side.getOpposite()), exitFrame, start, sweep, plane, signedWidth, outgoingSlope);
        if (!strike.transmits()) {
            return new OpticStrike(strike.distance(), null, null, strike.impact());
        }

        BeamWidthProfile outgoing = new BeamWidthProfile(signedWidth, outgoingSlope);
        return new OpticStrike(plane, null, new Pass(outgoing, exitFrame, Vec3.atLowerCornerOf(side.getNormal())), strike.impact());
    }

    private static LensStrike checkFrames(BlockPos pos, Axis axis, VoxelShape entryFrame, VoxelShape exitFrame, Vec3 start, TaperedBeamSweep sweep, double plane, double signedWidth, double outgoingSlope) {
        SquareBeamSweep frame = sweep.frame;
        Vec3 direction = frame.direction;
        double near = sweep.firstBlockContact(start, pos, entryFrame);
        if (direction.with(axis, 0).lengthSqr() == 0) {
            if (near <= plane) {
                return new LensStrike(near, false, sweep.surface(near));
            }

            return new LensStrike(plane, true, null);
        }

        BeamWidthProfile outgoing = new BeamWidthProfile(signedWidth - outgoingSlope * plane, outgoingSlope);
        TaperedBeamSweep exit = new TaperedBeamSweep(frame, outgoing, sweep.range);
        double far = exit.firstBlockContact(start, pos, exitFrame);
        if (Double.isFinite(near) && near <= far) {
            return new LensStrike(near, false, sweep.surface(near));
        }

        if (far <= plane) {
            return new LensStrike(far, false, exit.surface(far));
        }

        return new LensStrike(plane, true, null);
    }
}
