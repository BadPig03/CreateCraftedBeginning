package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber.PhotothermalChamberPort;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record PortFootprint(double fraction, double area, double near, double far, List<Patch> patches) {
    public PortFootprint {
        patches = List.copyOf(patches);
    }

    public static @Nullable PortFootprint axial(BlockPos owner, PhotothermalChamberPort port, StraightLaserHit end, BeamWidthProfile profile) {
        Direction side = port.getDirection();
        Axis normal = side.getAxis();
        Vec3 local = end.center().subtract(Vec3.atLowerCornerOf(owner));
        AABB box = port.getReceivingShape().bounds();
        double distance = axialDistance(side, box, local, end.distance());
        return clipAxial(box, normal, local, profile.widthAt(distance), distance);
    }

    static double axialDistance(Direction side, AABB opening, Vec3 local, double first) {
        Axis normal = side.getAxis();
        int sign = side.getAxisDirection().getStep();
        double plane = sign < 0 ? opening.min(normal) : opening.max(normal);
        return first + sign * (local.get(normal) - plane);
    }

    private static @Nullable PortFootprint clipAxial(AABB box, Axis normal, Vec3 local, double width, double distance) {
        Axis horizontal = normal == Axis.X ? Axis.Z : Axis.X;
        Axis vertical = normal == Axis.Y ? Axis.Z : Axis.Y;
        double centerU = local.get(horizontal);
        double centerV = local.get(vertical);
        double halfWidth = width / 2;
        double left = Math.max(box.min(horizontal), centerU - halfWidth);
        double right = Math.min(box.max(horizontal), centerU + halfWidth);
        double bottom = Math.max(box.min(vertical), centerV - halfWidth);
        double top = Math.min(box.max(vertical), centerV + halfWidth);
        if (right <= left || top <= bottom) {
            return null;
        }

        double area = (right - left) * (top - bottom);
        boolean fullyInside = left == centerU - halfWidth && right == centerU + halfWidth && bottom == centerV - halfWidth && top == centerV + halfWidth;
        double fraction = fullyInside ? 1 : Math.min(1, area / (width * width));
        return new PortFootprint(fraction, area, distance, distance, List.of(Patch.rectangle(left, bottom, right, top, width)));
    }

    public record Patch(List<Vec3> polygon, double weight, double baseWidth, double du, double dv) {
        public Patch {
            polygon = List.copyOf(polygon);
        }

        static Patch rectangle(double left, double bottom, double right, double top, double width) {
            List<Vec3> polygon = List.of(new Vec3(left, bottom, 0), new Vec3(right, bottom, 0), new Vec3(right, top, 0), new Vec3(left, top, 0));
            return new Patch(polygon, width, width, 0, 0);
        }

        public double width(Vec3 point) {
            return baseWidth + du * point.x + dv * point.y;
        }
    }
}
