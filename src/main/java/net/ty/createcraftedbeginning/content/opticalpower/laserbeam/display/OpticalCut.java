package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticalSection;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticalSection.End;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticalSection.Patch;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamBoundary.Plane;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record OpticalCut(BeamWidthProfile profile, Vec3 normal, double sign, double physicalSlope, double near, double far) {
    private static final double DEPTH_TOLERANCE = 1.0E-10;

    static @Nullable OpticalCut of(OpticalSection section, Patch patch, int range) {
        End end = patch.end();
        if (end != End.BLOCK && end != End.PORT) {
            return null;
        }

        List<Vec3> vertices = patch.vertices();
        Vec3 first = vertices.getFirst();
        double firstDepth = first.z;
        double lastDepth = first.z;
        for (Vec3 vertex : vertices) {
            firstDepth = Math.min(firstDepth, vertex.z);
            lastDepth = Math.max(lastDepth, vertex.z);
        }
        if (firstDepth == lastDepth) {
            return null;
        }

        BeamWidthProfile profile = section.profile();
        Vec3 origin = local(profile, first);
        Vec3 previous = local(profile, vertices.get(1)).subtract(origin);
        Vec3 normal = Vec3.ZERO;
        for (int i = 2; i < vertices.size(); i++) {
            Vec3 edge = local(profile, vertices.get(i)).subtract(origin);
            normal = normal.add(previous.cross(edge));
            previous = edge;
        }
        if (normal.lengthSqr() == 0) {
            return null;
        }

        double sign = orientation(profile, patch);
        double near = 0;
        double far = range - section.travel();
        double slope = profile.slope();
        if (slope != 0) {
            double focus = -profile.signedWidth() / slope;
            if (sign * slope > 0) {
                near = Math.max(0, focus);
            }
            else {
                far = Math.min(far, focus);
            }
        }

        double spread = profile.widthAt(firstDepth) == profile.widthAt(lastDepth) ? 0 : sign * slope;
        return new OpticalCut(profile, normal, sign, spread, near, far);
    }

    static double orientation(BeamWidthProfile profile, Patch patch) {
        double slope = profile.slope();
        double largest = 0;
        double sign = Math.copySign(1, slope);
        for (Vec3 point : patch.vertices()) {
            double width = profile.visualWidthAt(point.z);
            if (width <= largest) {
                continue;
            }

            largest = width;
            sign = Math.copySign(1, profile.signedWidth() + slope * point.z);
        }
        return sign;
    }

    private static Vec3 local(BeamWidthProfile profile, Vec3 point) {
        double width = profile.widthAt(point.z);
        return new Vec3(point.x * width, point.y * width, point.z);
    }

    Plane plane(BeamSkin skin, Vec3 contact, Vec3 point) {
        Vec3 axis = skin.direction();
        Vec3 across = skin.across();
        Vec3 outward = axis.scale(normal.z).add(across.scale(sign * normal.x)).add(axis.cross(across).scale(sign * normal.y));
        double radial = point.x * normal.x + point.y * normal.y;
        double direction = Math.copySign(1, normal.z + physicalSlope * radial);
        return new Plane(contact, outward.scale(-direction / outward.length()));
    }

    boolean exceedsRange(List<Vec3> points, BeamShell layer, double limit) {
        if (far < limit) {
            return false;
        }

        double endWidth = layer.radius(2) * profile.visualWidthAt(far);
        double tolerance = DEPTH_TOLERANCE * normal.length();
        for (Vec3 point : points) {
            double radial = point.x * normal.x + point.y * normal.y;
            double direction = Math.copySign(1, normal.z + physicalSlope * radial);
            double offset = (endWidth - profile.widthAt(point.z)) * radial;
            double distance = offset + (far - point.z) * normal.z;
            if (direction * distance < -tolerance) {
                return true;
            }
        }
        return false;
    }

    Vec3 project(Vec3 point, BeamShell layer) {
        double width = profile.widthAt(point.z);
        double radial = point.x * normal.x + point.y * normal.y;
        double scale = layer.radius(2);
        double visible = scale * profile.visualWidthAt(point.z);
        double core = normal.z + physicalSlope * radial;
        double direction = Math.copySign(1, core);
        double incidence = normal.z + scale * sign * profile.slope() * radial;
        double offset = (visible - width) * radial;
        double depth = point.z;
        if (offset != 0 && core != 0 && Math.abs(offset) > DEPTH_TOLERANCE * direction * incidence) {
            double bound = direction * offset > 0 ? near : far;
            double available = Math.abs(bound - depth);
            depth = Math.abs(offset) >= available * direction * incidence ? bound : depth - offset / incidence;
            visible = scale * profile.visualWidthAt(depth);
        }

        double projected = sign * visible;
        return new Vec3(point.x * projected, point.y * projected, depth);
    }
}
