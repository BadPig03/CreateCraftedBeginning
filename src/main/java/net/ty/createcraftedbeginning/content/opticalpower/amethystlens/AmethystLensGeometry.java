package net.ty.createcraftedbeginning.content.opticalpower.amethystlens;

import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.api.optics.OpticSurface;
import org.jetbrains.annotations.Unmodifiable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.EnumMap;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AmethystLensGeometry {
    private static final double LENS_HALF_THICKNESS = 0.03125;
    private static final double APERTURE_HALF_SIZE = 0.375;
    private static final double FRAME_HALF_SIZE = 0.5;
    private static final double FRAME_HALF_THICKNESS = 0.125;
    private static final Map<Direction, AmethystLensGeometry> GEOMETRIES = createGeometries();

    private final OpticSurface surface;
    private final Vec3 normal;
    private final Vec3 horizontal;
    private final Vec3 vertical;
    private final VoxelShape frame;
    private final VoxelShape forwardFrame;
    private final VoxelShape backwardFrame;
    private final VoxelShape physicalShape;

    private AmethystLensGeometry(Direction facing) {
        normal = Vec3.atLowerCornerOf(facing.getNormal());
        Vec3 axis = new Vec3(1, 0, 0);
        if (facing.getAxis() == Axis.X) {
            axis = new Vec3(0, 0, 1);
        }
        horizontal = axis;
        vertical = normal.cross(horizontal);
        surface = new OpticSurface(new Vec3(0.5, 0.5, 0.5), normal, horizontal, APERTURE_HALF_SIZE);
        double aperture = APERTURE_HALF_SIZE;
        double outer = FRAME_HALF_SIZE;
        double thickness = FRAME_HALF_THICKNESS;
        frame = Shapes.or(box(-outer, -outer, -thickness, -aperture, outer, thickness), box(aperture, -outer, -thickness, outer, outer, thickness), box(-aperture, -outer, -thickness, aperture, -aperture, thickness), box(-aperture, aperture, -thickness, aperture, outer, thickness));
        forwardFrame = Shapes.join(frame, box(-outer, -outer, 0, outer, outer, thickness), BooleanOp.AND);
        backwardFrame = Shapes.join(frame, box(-outer, -outer, -thickness, outer, outer, 0), BooleanOp.AND);
        physicalShape = Shapes.or(frame, box(-aperture, -aperture, -LENS_HALF_THICKNESS, aperture, aperture, LENS_HALF_THICKNESS));
    }

    static AmethystLensGeometry forFacing(Direction facing) {
        return GEOMETRIES.get(facing);
    }

    private static @Unmodifiable Map<Direction, AmethystLensGeometry> createGeometries() {
        Map<Direction, AmethystLensGeometry> geometries = new EnumMap<>(Direction.class);
        for (Direction facing : Iterate.directions) {
            geometries.put(facing, new AmethystLensGeometry(facing));
        }
        return Map.copyOf(geometries);
    }

    OpticSurface surface() {
        return surface;
    }

    VoxelShape frame() {
        return frame;
    }

    VoxelShape halfFrame(boolean forward) {
        if (forward) {
            return forwardFrame;
        }

        return backwardFrame;
    }

    VoxelShape physicalShape() {
        return physicalShape;
    }

    private VoxelShape box(double x1, double y1, double z1, double x2, double y2, double z2) {
        Vec3 first = horizontal.scale(x1).add(vertical.scale(y1)).add(normal.scale(z1)).add(0.5, 0.5, 0.5);
        Vec3 second = horizontal.scale(x2).add(vertical.scale(y2)).add(normal.scale(z2)).add(0.5, 0.5, 0.5);
        return Shapes.create(new AABB(first, second));
    }
}
