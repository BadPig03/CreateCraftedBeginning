package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile.Span;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class SquareBeamSweep {
    private static final double EPSILON = 1.0E-13;
    private static final Vec3 X = new Vec3(1, 0, 0);
    private static final Vec3 Y = new Vec3(0, 1, 0);
    private static final Vec3 Z = new Vec3(0, 0, 1);
    final Vec3 direction;
    final Vec3 extent;
    final Vec3 transverse;
    private final List<Projection> projections = new ArrayList<>(10);

    SquareBeamSweep(Vec3 heading, Vec3 transverse) {
        direction = unit(heading);
        Vec3 height = unit(direction.cross(unit(transverse)));
        Vec3 width = height.cross(direction);
        this.transverse = width;
        extent = new Vec3(Math.abs(width.x) + Math.abs(height.x), Math.abs(width.y) + Math.abs(height.y), Math.abs(width.z) + Math.abs(height.z)).scale(StraightLaserQuery.HALF_WIDTH);
        for (Vec3 axis : List.of(X, Y, Z)) {
            addProjection(axis, width, height);
            addProjection(axis.cross(width), width, height);
            addProjection(axis.cross(height), width, height);
        }
        addProjection(direction, width, height);
    }

    private static Vec3 unit(Vec3 vector) {
        double length = vector.length();
        if (!Double.isFinite(length) || length <= EPSILON) {
            throw new IllegalArgumentException("Beam direction and transverse orientation must define a finite, nondegenerate frame.");
        }

        return vector.scale(1 / length);
    }

    double lensPlane(Vec3 start, BlockPos lens, Axis axis) {
        double speed = direction.get(axis);
        if (Math.abs(speed) <= EPSILON) {
            return Double.POSITIVE_INFINITY;
        }

        double distance = (lens.get(axis) + 0.5 - start.get(axis)) / speed;
        if (distance <= 0 || !BlockPos.containing(start.add(direction.scale(distance))).equals(lens)) {
            return Double.POSITIVE_INFINITY;
        }

        return distance;
    }

    double firstContact(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, boolean forwardOnly) {
        double cx = (maxX + minX) * 0.5;
        double cy = (maxY + minY) * 0.5;
        double cz = (maxZ + minZ) * 0.5;
        double hx = (maxX - minX) * 0.5;
        double hy = (maxY - minY) * 0.5;
        double hz = (maxZ - minZ) * 0.5;
        double enter = Double.NEGATIVE_INFINITY;
        double leave = Double.POSITIVE_INFINITY;
        for (Projection projection : projections) {
            double offset = projection.projectCenter(cx, cy, cz);
            double radius = projection.boxRadius(hx, hy, hz) + projection.halfWidth();
            double speed = projection.speed();
            if (Math.abs(speed) <= EPSILON) {
                if (Math.abs(offset) >= radius - EPSILON) {
                    return Double.POSITIVE_INFINITY;
                }

                continue;
            }

            double a = (offset - radius) / speed;
            double b = (offset + radius) / speed;
            enter = Math.max(enter, Math.min(a, b));
            leave = Math.min(leave, Math.max(a, b));
            if (enter >= leave - EPSILON) {
                return Double.POSITIVE_INFINITY;
            }
        }
        if (leave < 0 || forwardOnly && leave == 0) {
            return Double.POSITIVE_INFINITY;
        }

        return Math.max(0, enter);
    }

    double firstContact(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, Span span, boolean forwardOnly) {
        double cx = (maxX + minX) * 0.5;
        double cy = (maxY + minY) * 0.5;
        double cz = (maxZ + minZ) * 0.5;
        double hx = (maxX - minX) * 0.5;
        double hy = (maxY - minY) * 0.5;
        double hz = (maxZ - minZ) * 0.5;
        double enter = span.from();
        double leave = span.to();
        double intercept = span.intercept();
        double slope = span.slope();
        for (Projection projection : projections) {
            double offset = projection.projectCenter(cx, cy, cz);
            double support = projection.halfWidth() / BeamWidthProfile.PIXEL;
            double radius = projection.boxRadius(hx, hy, hz) + intercept * support;
            double growth = slope * support;
            double speed = projection.speed();
            if (Math.abs(speed) <= EPSILON) {
                speed = 0;
            }

            double parallel = EPSILON * (Math.abs(speed) + Math.abs(growth));
            for (int sign = -1; sign <= 1; sign += 2) {
                double rate = growth + sign * speed;
                double gap = sign * offset - radius;
                if (Math.abs(rate) <= parallel) {
                    if (gap >= -EPSILON) {
                        return Double.POSITIVE_INFINITY;
                    }

                    continue;
                }

                if (rate > 0) {
                    enter = Math.max(enter, gap / rate);
                }
                else {
                    leave = Math.min(leave, gap / rate);
                }
            }
            if (enter >= leave - EPSILON) {
                return Double.POSITIVE_INFINITY;
            }
        }
        if (leave < 0 || forwardOnly && leave == 0) {
            return Double.POSITIVE_INFINITY;
        }

        return Math.max(0, enter);
    }

    private void addProjection(Vec3 axis, Vec3 width, Vec3 height) {
        double length = axis.length();
        if (length <= EPSILON) {
            return;
        }

        Vec3 normal = axis.scale(1 / length);
        double radius = StraightLaserQuery.HALF_WIDTH * (Math.abs(width.dot(normal)) + Math.abs(height.dot(normal)));
        projections.add(new Projection(normal, direction.dot(normal), radius));
    }

    private record Projection(Vec3 normal, double speed, double halfWidth) {
        private double projectCenter(double cx, double cy, double cz) {
            return normal.x * cx + normal.y * cy + normal.z * cz;
        }

        private double boxRadius(double hx, double hy, double hz) {
            return Math.abs(normal.x) * hx + Math.abs(normal.y) * hy + Math.abs(normal.z) * hz;
        }
    }
}
