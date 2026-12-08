package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.PortFootprint;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.PortFace;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamBoundary.Plane;
import net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber.PhotothermalChamberPort;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record PortBeamEnd(Plane face, double distance) {
    static @Nullable PortBeamEnd of(StraightLaserHit hit, @Nullable PortFootprint incoming, Vec3 start, Vec3 direction, Vec3 across, BeamWidthProfile profile, double range) {
        PhotothermalChamberPort port = hit.port();
        BlockPos obstacle = hit.obstacle();
        if (port == null || obstacle == null) {
            return null;
        }

        PortFace mounted = hit.mountedPort();
        Stop reason = hit.reason();
        if (reason != Stop.BLOCK && (reason != Stop.MOVING_BLOCK || mounted == null)) {
            return null;
        }

        PortFootprint light = hit.portLight();
        if (light == null) {
            light = incoming;
        }
        if (light != null && light.area() == 0) {
            return null;
        }

        Direction side = port.getDirection();
        Vec3 normal;
        Vec3 point;
        if (mounted == null) {
            normal = Vec3.atLowerCornerOf(side.getNormal());
            point = Vec3.atCenterOf(obstacle).add(normal.scale(0.5));
        }
        else {
            normal = mounted.normal();
            point = mounted.center();
        }
        if (normal.dot(direction) >= 0) {
            return null;
        }

        boolean oblique = direction.cross(normal).lengthSqr() > 0;
        if (light == null && oblique) {
            return null;
        }

        Plane face = new Plane(point, normal);
        double far = side == Direction.DOWN && light != null && oblique ? light.far() : face.farDepth(start, direction, across, profile);
        Axis axis = side.getAxis();
        if (axis != Axis.Y) {
            double halfExtent;
            if (mounted == null) {
                double horizontal = axis == Axis.X ? direction.z : direction.x;
                halfExtent = (Math.abs(direction.y) + Math.abs(horizontal)) / 2;
            }
            else {
                halfExtent = mounted.projectedHalfExtent();
            }
            far = Math.min(far, point.subtract(start).dot(direction) + halfExtent);
        }

        return new PortBeamEnd(face, Math.max(0, Math.min(far, range)));
    }
}
