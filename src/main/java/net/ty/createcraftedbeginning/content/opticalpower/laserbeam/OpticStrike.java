package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import com.simibubi.create.content.contraptions.Contraption;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.api.optics.AxialLens;
import net.ty.createcraftedbeginning.api.optics.LaserOptic;
import net.ty.createcraftedbeginning.api.optics.LaserOptic.Lens;
import net.ty.createcraftedbeginning.api.optics.MirrorPlate;
import net.ty.createcraftedbeginning.api.optics.OpticSurface;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamContact.Surface;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile.Span;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.ShutterBeamClip.Panel;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record OpticStrike(double distance, @Nullable Vec3 mirrorNormal, @Nullable Pass pass, @Nullable BeamContact impact) {
    private static final double PARALLEL_TOLERANCE = 1.0E-9;

    static @Nullable OpticStrike resolve(LaserOptic optic, BlockPos owner, Vec3 start, TaperedBeamSweep sweep, boolean leaving, boolean interact, @Nullable Direction travel, double plateLimit, double size) {
        if (optic instanceof AxialLens lens) {
            return LensStrike.find(lens, owner, start, sweep, leaving, interact, travel);
        }
        if (!(optic instanceof MirrorPlate plate)) {
            return find(optic, owner, start, sweep, leaving, interact, size);
        }

        SquareBeamSweep axes = sweep.frame;
        return plate(plate, owner, start, axes.direction, axes.transverse, sweep, leaving, interact, plateLimit, size);
    }

    static OpticStrike find(LaserOptic optic, BlockPos owner, Vec3 start, TaperedBeamSweep sweep, boolean departing, boolean interact) {
        return find(optic, owner, start, sweep, departing, interact, 1);
    }

    static OpticStrike plate(MirrorPlate plate, BlockPos owner, Vec3 start, Vec3 direction, Vec3 across, TaperedBeamSweep sweep, boolean leaving, boolean interact, double plateLimit, double size) {
        double halfSize = 0.5 * size;
        Vec3 center = Vec3.atLowerCornerOf(owner).add(halfSize, halfSize, halfSize);
        MirrorStrike strike = MirrorStrike.find(plate, start.subtract(center), direction, across, sweep.profile, plateLimit, interact, leaving, size);
        double distance = strike.distance();
        VoxelShape housing = plate.frame();
        if (!housing.isEmpty()) {
            double depth = sweep.firstBlockContact(start, owner, housing, size);
            if (depth <= distance) {
                return new OpticStrike(depth, null, null, sweep.surface(depth));
            }
        }

        return new OpticStrike(distance, strike.normal(), null, strike.impact());
    }

    private static OpticStrike find(LaserOptic optic, BlockPos owner, Vec3 start, TaperedBeamSweep sweep, boolean departing, boolean interact, double size) {
        VoxelShape frame = optic.frame();
        double solid = sweep.firstBlockContact(start, owner, frame, size);
        OpticStrike rim = new OpticStrike(solid, null, null, sweep.surface(solid));
        if (departing) {
            return rim;
        }

        double range = sweep.range;
        BeamWidthProfile profile = sweep.profile;
        OpticSurface surface = optic.surface();
        Vec3 center = Vec3.atLowerCornerOf(owner).subtract(start).add(surface.center().scale(size));
        Vec3 normal = surface.normal();
        SquareBeamSweep axes = sweep.frame;
        Vec3 direction = axes.direction;
        Vec3 across = axes.transverse;
        double incidence = direction.dot(normal);
        Vec3 tangent = surface.tangent();
        Vec3 side = normal.cross(tangent);
        double half = surface.halfSize() * size;
        if (interact && Math.abs(incidence) > PARALLEL_TOLERANCE) {
            double plane = center.dot(normal) / incidence;
            if (plane >= 0 && plane <= range) {
                SquareBeamSweep local = new SquareBeamSweep(local(direction, tangent, side, normal), local(across, tangent, side, normal));
                if (MirrorFootprint.fits(local, profile, local(center.scale(-1), tangent, side, normal), 0, half, plane)) {
                    if (solid <= plane) {
                        return rim;
                    }

                    if (optic instanceof Lens lens) {
                        double width = profile.signedWidthAt(plane);
                        BeamWidthProfile outgoing = new BeamWidthProfile(width, profile.slope() + lens.slopeChange(width));
                        Vec3 forward = incidence > 0 ? normal : normal.scale(-1);
                        return new OpticStrike(plane, null, new Pass(outgoing, frame, forward), null);
                    }

                    return new OpticStrike(plane, normal, null, null);
                }
            }
        }

        Vec3 u = tangent.scale(half);
        Vec3 v = side.scale(half);
        Vec3 left = center.subtract(u);
        Vec3 right = center.add(u);
        List<Vec3> corners = List.of(left.subtract(v), right.subtract(v), right.add(v), left.add(v));
        Vec3 height = direction.cross(across);
        double clipLimit = Math.min(range, solid);
        for (Span span : profile.spans(range)) {
            double from = Math.max(0, span.from());
            double to = Math.min(clipLimit, span.to());
            if (from > to) {
                continue;
            }

            List<Vec3> patch = BeamPolygon.clip(corners, p -> p.dot(direction) - from);
            patch = BeamPolygon.clip(patch, p -> to - p.dot(direction));
            patch = clipWidth(patch, direction, across, span);
            patch = clipWidth(patch, direction, height, span);
            Vec3 first = null;
            double depth = solid;
            for (Vec3 point : patch) {
                double entry = Math.max(0, point.dot(direction));
                if (entry >= depth) {
                    continue;
                }

                first = point;
                depth = entry;
            }
            if (first == null) {
                continue;
            }

            Vec3 front = incidence > 0 ? normal.scale(-1) : normal;
            Vec3 delta = center.subtract(first);
            double offsetU = delta.dot(tangent);
            double offsetV = delta.dot(front.cross(tangent));
            Surface bounds = new Surface(tangent, profile.widthAt(depth), offsetU - half, offsetU + half, offsetV - half, offsetV + half);
            return new OpticStrike(depth, null, null, new BeamContact(first.subtract(direction.scale(depth)), front, bounds));
        }
        return rim;
    }

    private static Vec3 local(Vec3 vector, Vec3 tangent, Vec3 side, Vec3 normal) {
        return new Vec3(vector.dot(tangent), vector.dot(side), vector.dot(normal));
    }

    private static List<Vec3> clipWidth(List<Vec3> polygon, Vec3 direction, Vec3 axis, Span span) {
        double intercept = span.intercept();
        double slope = span.slope();
        List<Vec3> low = BeamPolygon.clip(polygon, p -> (intercept + slope * p.dot(direction)) / 2 + p.dot(axis));
        return BeamPolygon.clip(low, p -> (intercept + slope * p.dot(direction)) / 2 - p.dot(axis));
    }

    @Nullable Panel panel(@Nullable Contraption carrier, BlockPos owner) {
        if (pass != null) {
            return new Panel(carrier, owner.immutable(), pass.normal(), pass.profile());
        }
        if (mirrorNormal == null) {
            return null;
        }

        return new Panel(carrier, owner.immutable(), mirrorNormal, null);
    }

    record Pass(BeamWidthProfile profile, VoxelShape frame, Vec3 normal) {
    }
}
