package net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.foundation.block.CCBShapes;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public enum PhotothermalChamberPort {
    NORTH(Direction.NORTH, 6, 6, -0.5, 10, 10, 0.5),
    SOUTH(Direction.SOUTH, 6, 6, 15.5, 10, 10, 16.5),
    WEST(Direction.WEST, -0.5, 6, 6, 0.5, 10, 10),
    EAST(Direction.EAST, 15.5, 6, 6, 16.5, 10, 10),
    DOWN(Direction.DOWN, 6, 0, 6, 10, 1, 10);

    private static final List<PhotothermalChamberPort> PORTS = List.of(values());
    private static final VoxelShape LASER_SHAPE = createLaserShape();

    private final Direction direction;
    private final VoxelShape shape;
    private final AABB opening;
    private final Axis horizontal;
    private final Axis vertical;
    private final double receivingPlane;
    private final double axialFront;

    PhotothermalChamberPort(Direction direction, double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        this.direction = direction;
        shape = Block.box(minX, minY, minZ, maxX, maxY, maxZ);
        opening = shape.bounds();
        Axis axis = direction.getAxis();
        horizontal = axis == Axis.X ? Axis.Z : Axis.X;
        vertical = axis == Axis.Y ? Axis.Z : Axis.Y;
        boolean negative = direction.getAxisDirection() == AxisDirection.NEGATIVE;
        receivingPlane = negative ? opening.min(axis) : opening.max(axis);
        axialFront = (negative ? Math.floor(receivingPlane * 16) : Math.ceil(receivingPlane * 16)) / 16;
    }

    public static @Nullable PhotothermalChamberPort facing(Direction direction) {
        return switch (direction) {
            case NORTH -> NORTH;
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            case EAST -> EAST;
            case DOWN -> DOWN;
            case UP -> null;
        };
    }

    public static VoxelShape getLaserShape() {
        return LASER_SHAPE;
    }

    static List<PhotothermalChamberPort> getPorts() {
        return PORTS;
    }

    private static VoxelShape createLaserShape() {
        VoxelShape shape = CCBShapes.PHOTOTHERMAL_CHAMBER;
        for (PhotothermalChamberPort port : PORTS) {
            shape = Shapes.or(shape, port.shape);
        }
        return shape;
    }

    private static double overlap(double center, double width, double min, double max) {
        double half = width / 2;
        return Math.max(0, Math.min(Math.min(width, max - min), Math.min(center - min + half, max - center + half)));
    }

    public double illuminatedArea(BlockPos owner, Vec3 center, double width) {
        Axis axis = direction.getAxis();
        if (center.get(axis) - owner.get(axis) != receivingPlane) {
            return 0;
        }

        double u = center.get(horizontal) - owner.get(horizontal);
        double v = center.get(vertical) - owner.get(vertical);
        return overlap(u, width, opening.min(horizontal), opening.max(horizontal)) * overlap(v, width, opening.min(vertical), opening.max(vertical));
    }

    public VoxelShape getReceivingShape() {
        return shape;
    }

    public Vec3 frontCenter(BlockPos owner) {
        return opening.getCenter().with(direction.getAxis(), axialFront).add(Vec3.atLowerCornerOf(owner));
    }

    public Direction getDirection() {
        return direction;
    }

    int getMask() {
        return 1 << ordinal();
    }
}
