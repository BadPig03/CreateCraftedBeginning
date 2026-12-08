package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamBoundary.Plane;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamShell.Cut;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.FlowTrack.Sink;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record FlowRail(BeamSkin skin, Vec3 origin, List<Cut> cuts, int lane, double first, double end, double[] stations, double[] offsets, double[] radii) {
    private static final double EPSILON = 1.0E-5;

    static void cut(List<FlowRail> rails, List<Vec3> face, BeamSkin skin, Vec3 origin, List<Cut> cuts) {
        Vec3 start = skin.start();
        Vec3 direction = skin.direction();
        Vec3 across = skin.across();
        Vec3 side = direction.cross(across);
        BeamWidthProfile profile = skin.profile();
        int size = face.size();
        int faceMask = 15;
        double low = Double.POSITIVE_INFINITY;
        double high = Double.NEGATIVE_INFINITY;
        for (Vec3 vertex : face) {
            Vec3 delta = vertex.subtract(start);
            double along = delta.dot(direction);
            double radius = profile.visualWidthAt(along) / 2;
            double u = delta.dot(across);
            double v = delta.dot(side);
            faceMask &= (Math.abs(u - radius) < EPSILON ? 1 : 0) | (Math.abs(u + radius) < EPSILON ? 2 : 0) | (Math.abs(v - radius) < EPSILON ? 4 : 0) | (Math.abs(v + radius) < EPSILON ? 8 : 0);
            low = Math.min(low, along);
            high = Math.max(high, along);
        }
        if (Integer.bitCount(faceMask) != 1 || high - low < EPSILON) {
            return;
        }

        Vec3 tangent = faceMask < 4 ? side : across;
        double[] stations = new double[size];
        double[] offsets = new double[size];
        double[] radii = new double[size];
        for (int i = 0; i < size; i++) {
            Vec3 delta = face.get(i).subtract(start);
            double along = delta.dot(direction);
            stations[i] = along;
            offsets[i] = delta.dot(tangent);
            radii[i] = profile.visualWidthAt(along) / 2;
        }
        double travel = skin.travel();
        rails.add(new FlowRail(skin, origin, cuts, faceMask, low + travel, high + travel, stations, offsets, radii));
    }

    @Nullable Path path(double u, double v, double nominal, double depth) {
        double max = Math.max(Math.abs(u), Math.abs(v));
        double tangentRatio = (lane < 4 ? v : u) / max;
        double low = Double.POSITIVE_INFINITY;
        double high = Double.NEGATIVE_INFINITY;
        for (int i = 0, prev = stations.length - 1; i < stations.length; prev = i, i++) {
            double previousDistance = offsets[prev] - tangentRatio * radii[prev];
            double currentDistance = offsets[i] - tangentRatio * radii[i];
            boolean crossesPath = previousDistance > 0 != currentDistance > 0;
            if (!crossesPath) {
                continue;
            }

            double previousStation = stations[prev];
            double intersection = previousStation + (stations[i] - previousStation) * previousDistance / (previousDistance - currentDistance);
            low = Math.min(low, intersection);
            high = Math.max(high, intersection);
        }
        if (high - low < EPSILON) {
            return null;
        }

        Vec3 across = skin.across();
        Vec3 direction = skin.direction();
        Vec3 radial = across.scale(u).add(direction.cross(across).scale(v));
        double length = Math.hypot(u, v);
        Vec3 offset = radial.scale(0.5 / max + depth / length);
        BeamWidthProfile profile = skin.profile();
        double width = profile.visualWidthAt(low);
        double slope = (profile.visualWidthAt(high) - width) / (high - low);
        Vec3 start = skin.start().add(direction.scale(low)).add(offset.scale(width));
        Vec3 step = direction.add(offset.scale(slope));
        double travel = skin.travel();
        double first = Math.rint((low + travel) * 65536) / 65536;
        double end = Math.rint((high + travel) * 65536) / 65536;
        double clearance = Double.POSITIVE_INFINITY;
        double approach = 0;
        Plane obstacle = skin.boundary().plane();
        if (obstacle != null) {
            Vec3 normal = obstacle.normal();
            clearance = start.subtract(obstacle.point()).dot(normal);
            approach = step.dot(normal);
        }
        return new Path(start.add(origin), step, first, end, width, slope, nominal, depth * max / length, clearance, approach, cuts, origin, skin.tip());
    }

    record Path(Vec3 start, Vec3 step, double first, double end, double width, double slope, double nominal, double coreClearance, double clearance, double approach, List<Cut> cuts, Vec3 origin, byte tip) {
        void draw(Sink sink, double station, double opacity) {
            double along = station - first;
            if (along < 0 || station >= end) {
                return;
            }

            double x = start.x + along * step.x;
            double y = start.y + along * step.y;
            double z = start.z + along * step.z;
            double margin = clearance + approach * along;
            for (Cut cut : cuts) {
                Vec3 point = cut.point();
                Vec3 normal = cut.normal();
                margin = Math.min(margin, (point.x - (x - origin.x)) * normal.x + (point.y - (y - origin.y)) * normal.y + (point.z - (z - origin.z)) * normal.z);
            }
            if (margin <= 0) {
                return;
            }

            double localWidth = width + slope * along;
            if (localWidth <= 0) {
                return;
            }

            double halfSize = Math.min(nominal, 0.4 * Math.min(coreClearance * localWidth, margin));
            double fade = Math.min(1, margin / 0.25);
            double range = tip > 0 ? Math.clamp(tip - station, 0, 1) : 1;
            int alpha = (int) Math.round(180 * opacity * fade * fade * (3 - 2 * fade) * range * halfSize / nominal * Math.min(1, 0.0625 / localWidth));
            if (alpha <= 0) {
                return;
            }

            sink.point(x, y, z, halfSize, alpha);
        }
    }
}
