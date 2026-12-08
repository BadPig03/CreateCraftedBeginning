package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
enum BeamShell {
    OUTER(3),
    MIDDLE(1.8),
    INNER(1),
    GOLD(0.4),
    CORE(0);

    static final List<BeamShell> LAYERS = List.of(values());
    private static final double EPSILON = 1.0E-5;
    private static final double MIN_NORMAL_LENGTH_SQUARED = 1.0E-20;
    private static final double MIN_CUT_WIDTH = 1.0E-12;
    private final double extraRadius;

    BeamShell(double extraRadius) {
        this.extraRadius = extraRadius;
    }

    static List<Cut> cuts(BeamSkin skin, List<List<Vec3>> faces) {
        Vec3 start = skin.start();
        Vec3 direction = skin.direction();
        Vec3 across = skin.across();
        Vec3 side = direction.cross(across);
        BeamWidthProfile profile = skin.profile();
        List<Cut> cuts = new ArrayList<>();
        for (List<Vec3> face : faces) {
            int commonSides = 15;
            Vec3 first = face.getFirst();
            Vec3 normal = Vec3.ZERO;
            Vec3 previousEdge = Vec3.ZERO;
            for (Vec3 vertex : face) {
                Vec3 delta = vertex.subtract(start);
                double radius = profile.visualWidthAt(delta.dot(direction)) / 2;
                double u = delta.dot(across);
                double v = delta.dot(side);
                int sides = (Math.abs(u - radius) < EPSILON ? 1 : 0) | (Math.abs(u + radius) < EPSILON ? 2 : 0) | (Math.abs(v - radius) < EPSILON ? 4 : 0) | (Math.abs(v + radius) < EPSILON ? 8 : 0);
                commonSides &= sides;
                Vec3 edge = vertex.subtract(first);
                normal = normal.add(previousEdge.cross(edge));
                previousEdge = edge;
            }
            if (commonSides != 0 || normal.lengthSqr() < MIN_NORMAL_LENGTH_SQUARED) {
                continue;
            }

            normal = normal.scale(1 / normal.length());
            cuts.add(new Cut(first, normal));
        }
        return cuts;
    }

    double radius(double width) {
        return width * (1 + extraRadius) / 2;
    }

    Vec3 offset(BeamSkin skin, Vec3 point, List<Cut> cuts) {
        if (this == CORE) {
            return point;
        }

        Vec3 delta = point.subtract(skin.start());
        Vec3 direction = skin.direction();
        double along = delta.dot(direction);
        Vec3 cross = delta.subtract(direction.scale(along));
        Vec3 radial = cross.scale(extraRadius);
        if (cuts.isEmpty()) {
            return point.add(radial);
        }

        BeamWidthProfile profile = skin.profile();
        double profileSlope = profile.slope();
        double signedWidth = profile.signedWidth() + along * profileSlope;
        double width = profile.visualWidthAt(along);
        if (width < MIN_CUT_WIDTH) {
            return point;
        }

        double slope = Math.signum(signedWidth) * profileSlope;
        Vec3 tangent = direction.add(cross.scale((1 + extraRadius) * slope / width));
        for (Cut cut : cuts) {
            Vec3 normal = cut.normal();
            if (Math.abs(cut.point().subtract(point).dot(normal)) > EPSILON) {
                continue;
            }

            double step = radial.dot(normal);
            double incidence = tangent.dot(normal);
            double absIncidence = Math.abs(incidence);
            if (absIncidence > EPSILON && Math.abs(step) <= 4 * radial.length() * absIncidence) {
                radial = radial.subtract(tangent.scale(step / incidence));
                continue;
            }

            radial = radial.subtract(normal.scale(step));
        }
        double scale = 1;
        for (Cut cut : cuts) {
            Vec3 normal = cut.normal();
            double step = radial.dot(normal);
            double margin = cut.point().subtract(point).dot(normal);
            if (!(margin > EPSILON && step > margin)) {
                continue;
            }

            scale = Math.min(scale, margin / step);
        }
        return point.add(radial.scale(scale));
    }

    record Face(List<Vec3> vertices, boolean cap, boolean internal) {
        Face(List<Vec3> vertices, boolean cap) {
            this(vertices, cap, false);
        }
    }

    record Cut(Vec3 point, Vec3 normal) {
        private static final double PARALLEL_CUT_DOT_THRESHOLD = 0.999999999;

        boolean clipsSide(Vec3 direction) {
            return Math.abs(normal.dot(direction)) < PARALLEL_CUT_DOT_THRESHOLD;
        }
    }
}
