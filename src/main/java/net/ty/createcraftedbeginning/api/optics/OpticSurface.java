package net.ty.createcraftedbeginning.api.optics;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import javax.annotation.ParametersAreNonnullByDefault;

/**
 * A square optical aperture in block-local coordinates.
 *
 * @param center center measured from the block's lower corner, with each coordinate in [0, 1]
 * @param normal finite, nonzero surface normal, normalized during construction
 * @param tangent direction along one edge, projected onto the surface and then normalized; it must not be parallel to the normal
 * @param halfSize half the side length in blocks, in (0, 0.5]; for example, 0.375 gives a side length of 0.75 blocks
 */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record OpticSurface(Vec3 center, Vec3 normal, Vec3 tangent, double halfSize) {
    private static final double MIN_AXIS_LENGTH = 1.0E-9;

    public OpticSurface {
        if (!(center.x >= 0 && center.x <= 1 && center.y >= 0 && center.y <= 1 && center.z >= 0 && center.z <= 1 && halfSize > 0 && halfSize <= 0.5)) {
            throw new IllegalArgumentException("Expected a center inside the block and a half side length in (0, 0.5], got " + center + " and " + halfSize + '.');
        }

        normal = unit(normal);
        tangent = unit(tangent.subtract(normal.scale(tangent.dot(normal))));
    }

    public static OpticSurface centered(Direction facing, double halfSize) {
        Vec3 tangent = facing.getAxis().isVertical() ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        return new OpticSurface(new Vec3(0.5, 0.5, 0.5), Vec3.atLowerCornerOf(facing.getNormal()), tangent, halfSize);
    }

    private static Vec3 unit(Vec3 axis) {
        double length = axis.length();
        if (!Double.isFinite(length) || length <= MIN_AXIS_LENGTH) {
            throw new IllegalArgumentException("Expected finite, nonparallel surface axes, got " + axis + '.');
        }

        return axis.scale(1 / length);
    }
}
