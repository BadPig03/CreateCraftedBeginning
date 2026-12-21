package net.ty.createcraftedbeginning.content.end.endwarpgate;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.Predicate;
import java.util.stream.Stream;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record Gate(ResourceKey<Level> dimension, BlockPos origin, Axis axis, int width, int height) {
    static final int MIN_SIZE = 3;
    static final int MAX_SIZE = 21;
    static final double HALF_THICKNESS = 0.125;

    Gate {
        origin = origin.immutable();
        if (!axis.isHorizontal() || width < MIN_SIZE || width > MAX_SIZE || height < MIN_SIZE || height > MAX_SIZE) {
            throw new IllegalArgumentException("Invalid warp gate dimensions: " + axis + ' ' + width + 'x' + height);
        }
    }

    Direction along() {
        if (axis == Axis.X) {
            return Direction.EAST;
        }

        return Direction.SOUTH;
    }

    Stream<ChunkPos> chunks() {
        return ChunkPos.rangeClosed(new ChunkPos(at(-1, -1)), new ChunkPos(at(width, -1)));
    }

    boolean overlaps(Gate other) {
        BoundingBox opening = BoundingBox.fromCorners(origin, at(width - 1, height - 1));
        return opening.intersects(BoundingBox.fromCorners(other.origin, other.at(other.width - 1, other.height - 1)));
    }

    BlockPos at(int u, int v) {
        return origin.relative(along(), u).above(v);
    }

    BlockPos anchor() {
        return at((width - 1) / 2, 0);
    }

    int column(BlockPos pos) {
        return pos.get(axis) - origin.get(axis);
    }

    boolean contains(BlockPos pos) {
        int u = column(pos);
        int v = pos.getY() - origin.getY();
        return u >= 0 && u < width && v >= 0 && v < height && coplanar(pos);
    }

    boolean isFrame(BlockPos pos) {
        int u = column(pos);
        int v = pos.getY() - origin.getY();
        return u >= -1 && u <= width && v >= -1 && v <= height && (u == -1 || u == width || v == -1 || v == height) && coplanar(pos);
    }

    boolean checkRim(Predicate<BlockPos> check) {
        for (int u = -1; u <= width; u++) {
            if (!check.test(at(u, -1)) || !check.test(at(u, height))) {
                return false;
            }
        }

        for (int v = 0; v < height; v++) {
            if (!check.test(at(-1, v)) || !check.test(at(width, v))) {
                return false;
            }
        }

        return true;
    }

    boolean checkOpening(Predicate<BlockPos> check) {
        for (int u = 0; u < width; u++) {
            for (int v = 0; v < height; v++) {
                if (!check.test(at(u, v))) {
                    return false;
                }
            }
        }

        return true;
    }

    int rotationTo(Gate target) {
        if (axis == target.axis) {
            return 0;
        }

        if (axis == Axis.X) {
            return 90;
        }

        return -90;
    }

    Direction rotateTo(Gate target, Direction direction) {
        return switch (rotationTo(target)) {
            case 90 -> direction.getClockWise();
            case -90 -> direction.getCounterClockWise();
            default -> direction;
        };
    }

    Vec3 rotateTo(Gate target, Vec3 delta) {
        return switch (rotationTo(target)) {
            case 90 -> new Vec3(-delta.z, delta.y, delta.x);
            case -90 -> new Vec3(delta.z, delta.y, -delta.x);
            default -> delta;
        };
    }

    Vec3 mapTo(Gate target, Vec3 position) {
        return target.origin.getCenter().add(rotateTo(target, position.subtract(origin.getCenter())));
    }

    private boolean coplanar(BlockPos pos) {
        if (axis == Axis.X) {
            return pos.getZ() == origin.getZ();
        }

        return pos.getX() == origin.getX();
    }
}
