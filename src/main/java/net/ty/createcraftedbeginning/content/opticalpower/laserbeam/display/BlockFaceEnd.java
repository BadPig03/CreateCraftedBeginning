package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.api.optics.LaserOpticBlock.Framed;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamContact.Surface;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile.Span;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamBoundary.Plane;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record BlockFaceEnd(Plane face, Surface bounds, Vec3 bitangent) {
    private static final double TOLERANCE = 1.0E-8;

    static boolean ordinary(@Nullable BlockGetter level, StraightLaserHit hit) {
        if (level == null || hit.reason() != Stop.BLOCK) {
            return false;
        }

        BlockPos obstacle = hit.obstacle();
        if (obstacle == null || hit.impact() == null) {
            return false;
        }

        BlockState state = level.getBlockState(obstacle);
        return !state.isAir() && !(state.getBlock() instanceof Framed) && !state.is(CCBBlocks.PHOTOTHERMAL_CHAMBER_BLOCK.get()) && !state.is(CCBBlocks.AMETHYST_SOUND_SUPPRESSOR_BLOCK.get());
    }

    double fittedDepth(Vec3 start, Vec3 direction, Vec3 across, BeamWidthProfile profile, double first, double range) {
        Vec3 normal = face.normal();
        double incidence = -normal.dot(direction);
        if (incidence <= TOLERANCE) {
            return first;
        }

        double far = face.farDepth(start, direction, across, profile);
        if (far <= first || far > range + TOLERANCE) {
            return first;
        }

        Vec3 side = direction.cross(across).normalize();
        double center = face.inside(start) / incidence;
        double depthPerWidth = (Math.abs(normal.dot(across)) + Math.abs(normal.dot(side))) / (2 * incidence);
        double slope = profile.slope();
        double near = center - BeamWidthProfile.crossingReach(profile.signedWidth() + center * slope, -slope, depthPerWidth);
        if (Math.abs(near - first) > TOLERANCE) {
            return first;
        }

        if (!covers(start, direction, across, side, profile, first, far)) {
            return first;
        }

        return Math.min(range, far);
    }

    boolean covers(Vec3 start, Vec3 direction, Vec3 across, Vec3 side, BeamWidthProfile profile, double first, double far) {
        for (Span span : profile.spans(far)) {
            double nearDepth = Math.max(first, span.from());
            double farDepth = Math.min(far, span.to());
            if (nearDepth >= farDepth) {
                continue;
            }

            List<Vec3> nearRing = FoldedLaserColumn.ring(start.add(direction.scale(nearDepth)), across, side, profile.widthAt(nearDepth));
            List<Vec3> farRing = FoldedLaserColumn.ring(start.add(direction.scale(farDepth)), across, side, profile.widthAt(farDepth));
            for (int i = 0; i < 4; i++) {
                int next = (i + 1) % 4;
                Vec3 nearVertex = nearRing.get(i);
                Vec3 farVertex = farRing.get(i);
                if (!edgeFits(nearVertex, farVertex) || !edgeFits(nearVertex, nearRing.get(next)) || !edgeFits(farVertex, farRing.get(next))) {
                    return false;
                }
            }
        }
        return true;
    }

    boolean touches(Vec3 vertex) {
        return Math.abs(face.inside(vertex)) <= TOLERANCE && contains(vertex);
    }

    private boolean edgeFits(Vec3 a, Vec3 b) {
        double da = face.inside(a);
        double db = face.inside(b);
        return (Math.abs(da) > TOLERANCE || contains(a)) && (Math.abs(db) > TOLERANCE || contains(b)) && (da * db >= 0 || contains(a.lerp(b, da / (da - db))));
    }

    private boolean contains(Vec3 vertex) {
        Vec3 delta = vertex.subtract(face.point());
        double u = delta.dot(bounds.tangent());
        double v = delta.dot(bitangent);
        return u >= bounds.minU() - TOLERANCE && u <= bounds.maxU() + TOLERANCE && v >= bounds.minV() - TOLERANCE && v <= bounds.maxV() + TOLERANCE;
    }
}
