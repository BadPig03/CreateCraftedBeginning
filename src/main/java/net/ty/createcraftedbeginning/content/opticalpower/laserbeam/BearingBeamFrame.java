package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import com.simibubi.create.content.contraptions.Contraption;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.MountedPose.Basis;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.ShutterBeamClip.BoxEntry;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.ShutterBeamClip.Panel;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record BearingBeamFrame(Vec3 start, Vec3 direction, Vec3 transverse, double length, BeamWidthProfile profile, boolean direct) {
    static BearingBeamFrame axial(Vec3 face, Direction facing, double length) {
        Direction across = facing.getAxis().isVertical() ? Direction.EAST : Direction.UP;
        return new BearingBeamFrame(face, Vec3.atLowerCornerOf(facing.getNormal()), Vec3.atLowerCornerOf(across.getNormal()), length, BeamWidthProfile.ONE_PIXEL, true);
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

    double distance(Contraption contraption, Vec3 anchor, Axis axis, double angle) {
        return strike(contraption, MountedPose.axial(anchor, axis, angle), false, null).distance;
    }

    ShutterBeamClip strike(Contraption contraption, MountedPose pose, boolean reflect, @Nullable Panel departing) {
        Basis basis = pose.basis();
        SquareBeamSweep frame = new SquareBeamSweep(basis.local(direction), basis.local(transverse));
        ShutterBeamClip hit = ShutterBeamClip.rotatedDistance(contraption, pose.localPoint(start), frame, this, reflect, departing);
        if (hit.impact != null) {
            hit.impact = hit.impact.rotated(basis::world);
        }
        if (hit.panel != null) {
            Panel panel = hit.panel;
            hit.panel = new Panel(contraption, panel.pos(), basis.world(panel.normal()), panel.transmission());
        }
        return hit;
    }
}
