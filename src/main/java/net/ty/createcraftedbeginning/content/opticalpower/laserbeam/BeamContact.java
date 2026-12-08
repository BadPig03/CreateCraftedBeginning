package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.function.UnaryOperator;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record BeamContact(Vec3 offset, Vec3 normal, Surface surface) {
    private static final double EPSILON = 1.0E-9;

    static @Nullable BeamContact onBox(AABB box, Vec3 center, Vec3 direction, Vec3 across, double width) {
        double halfWidth = width / 2;
        Vec3 u = across.scale(halfWidth);
        Vec3 v = direction.cross(across).scale(halfWidth);
        Vec3 corner = u.add(v);
        List<Vec3> patch = List.of(corner, v.subtract(u), corner.scale(-1), u.subtract(v));
        AABB local = box.move(center.scale(-1));
        for (Direction side : Iterate.directions) {
            Axis axis = side.getAxis();
            int sign = side.getAxisDirection().getStep();
            double wall = sign > 0 ? local.max(axis) : local.min(axis);
            patch = BeamPolygon.clip(patch, p -> EPSILON + sign * (wall - p.get(axis)));
            if (patch.isEmpty()) {
                return null;
            }
        }

        Vec3 offset = Vec3.ZERO;
        for (Vec3 vertex : patch) {
            offset = offset.add(vertex);
        }
        offset = offset.scale(1.0 / patch.size());
        Direction face = null;
        double bestIncidence = Double.POSITIVE_INFINITY;
        for (Direction side : Iterate.directions) {
            Axis axis = side.getAxis();
            int sign = side.getAxisDirection().getStep();
            double wall = sign > 0 ? local.max(axis) : local.min(axis);
            double incidence = sign * direction.get(axis);
            if (!(Math.abs(offset.get(axis) - wall) <= 4 * EPSILON) || !(incidence < bestIncidence)) {
                continue;
            }

            bestIncidence = incidence;
            face = side;
        }
        if (face == null) {
            return null;
        }

        Vec3 normal = Vec3.atLowerCornerOf(face.getNormal());
        return new BeamContact(offset, normal, Surface.of(local, offset, face.getAxis(), normal, width));
    }

    BeamContact rotated(UnaryOperator<Vec3> rotation) {
        return new BeamContact(rotation.apply(offset), rotation.apply(normal).normalize(), surface.rotated(rotation));
    }

    public record Surface(Vec3 tangent, double width, double minU, double maxU, double minV, double maxV) {
        private static Surface of(AABB box, Vec3 point, Axis faceAxis, Vec3 normal, double width) {
            Axis u = switch (faceAxis) {
                case X -> Axis.Y;
                case Y -> Axis.Z;
                case Z -> Axis.X;
            };
            Vec3 tangent = Vec3.atLowerCornerOf(Direction.fromAxisAndDirection(u, AxisDirection.POSITIVE).getNormal());
            Vec3 bitangent = normal.cross(tangent);
            Vec3 low = box.getMinPosition().subtract(point);
            Vec3 high = box.getMaxPosition().subtract(point);
            double v0 = low.dot(bitangent);
            double v1 = high.dot(bitangent);
            return new Surface(tangent, width, low.get(u), high.get(u), Math.min(v0, v1), Math.max(v0, v1));
        }

        private Surface rotated(UnaryOperator<Vec3> rotation) {
            return new Surface(rotation.apply(tangent).normalize(), width, minU, maxU, minV, maxV);
        }
    }
}
