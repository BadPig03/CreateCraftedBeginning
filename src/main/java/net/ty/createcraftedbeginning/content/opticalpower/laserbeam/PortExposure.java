package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.PortFootprint.Patch;
import net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber.PhotothermalChamberPort;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PortExposure {
    private static final Vec3 UNIT_SCALE = new Vec3(1, 1, 1);

    private PortExposure() {
    }

    static @Nullable PortFootprint measure(BlockGetter blocks, BlockPos owner, PhotothermalChamberPort port, Vec3 start, SquareBeamSweep frame, BeamWidthProfile profile, double range, double first) {
        Vec3 origin = start.subtract(Vec3.atLowerCornerOf(owner));
        PortFootprint light = measure(blocks, owner, port, origin, frame, profile, range, first, UNIT_SCALE, null);
        if (light == null) {
            return new PortFootprint(0, 0, first, first, List.of());
        }

        return light;
    }

    static @Nullable PortFootprint measure(BlockGetter blocks, BlockPos owner, PhotothermalChamberPort port, Vec3 origin, SquareBeamSweep frame, BeamWidthProfile profile, double range, double first, Vec3 scale, @Nullable AABB plot) {
        Direction side = port.getDirection();
        Axis axis = side.getAxis();
        Axis horizontal = axis == Axis.X ? Axis.Z : Axis.X;
        Axis vertical = axis == Axis.Y ? Axis.Z : Axis.Y;
        AABB opening = scaled(port.getReceivingShape().bounds(), scale);
        int sign = side.getAxisDirection().getStep();
        double plane = sign < 0 ? opening.min(axis) : opening.max(axis);
        PortFootprint clear = PortFootprint.measure(side, opening, plane, origin, frame, profile, range);
        Vec3 direction = frame.direction;
        if (clear == null || direction.get(horizontal) == 0 && direction.get(vertical) == 0) {
            return clear;
        }

        double farDepth = clear.far();
        Vec3 near = origin.add(direction.scale(first));
        Vec3 far = origin.add(direction.scale(farDepth));
        double width = Math.max(profile.widthAt(first), profile.widthAt(farDepth));
        Vec3 extent = frame.extent.scale(width / BeamWidthProfile.PIXEL);
        AABB window = new AABB(near, far).inflate(extent.x, extent.y, extent.z);
        int pad = StraightLaserQuery.OWNER_PADDING;
        BlockPos lo = BlockPos.containing(window.minX / scale.x, window.minY / scale.y, window.minZ / scale.z).offset(owner).offset(-pad, -pad, -pad);
        BlockPos hi = BlockPos.containing(window.maxX / scale.x, window.maxY / scale.y, window.maxZ / scale.z).offset(owner).offset(pad, pad, pad);
        if (plot != null) {
            lo = BlockPos.max(lo, BlockPos.containing(plot.minX, plot.minY, plot.minZ));
            hi = BlockPos.min(hi, BlockPos.containing(Math.nextDown(plot.maxX), Math.nextDown(plot.maxY), Math.nextDown(plot.maxZ)));
        }
        int ownerX = owner.getX();
        int ownerY = owner.getY();
        int ownerZ = owner.getZ();
        List<AABB> solids = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(lo, hi)) {
            if (pos.equals(owner) || blocks instanceof Level level && !level.isLoaded(pos)) {
                continue;
            }

            BlockState state = blocks.getBlockState(pos);
            if (LaserTransparency.passes(state)) {
                continue;
            }

            int dx = pos.getX() - ownerX;
            int dy = pos.getY() - ownerY;
            int dz = pos.getZ() - ownerZ;
            for (AABB box : state.getCollisionShape(blocks, pos).toAabbs()) {
                AABB local = scaled(box.move(dx, dy, dz), scale);
                double outer = sign < 0 ? local.min(axis) : local.max(axis);
                if ((outer - plane) * sign <= 0 || !local.intersects(window)) {
                    continue;
                }

                solids.add(local);
            }
        }
        if (solids.isEmpty()) {
            return clear;
        }

        int receiver = solids.size();
        solids.add(opening);
        List<Piece> visible = VisibleBeamFaces.measure(origin, frame, profile, range, solids, receiver, side, (surface, patch, fraction) -> new Piece(patch, fraction));
        if (visible.isEmpty()) {
            return new PortFootprint(0, 0, clear.near(), farDepth, List.of());
        }

        double area = 0;
        double fraction = 0;
        double low = Double.POSITIVE_INFINITY;
        double high = Double.NEGATIVE_INFINITY;
        List<Patch> patches = new ArrayList<>(visible.size());
        Vec3 planeOrigin = Vec3.ZERO.with(axis, plane);
        for (Piece piece : visible) {
            Patch patch = piece.patch();
            List<Vec3> polygon = patch.polygon();
            patches.add(patch);
            area += VisibleBeamFaces.signedArea(polygon);
            fraction += piece.fraction();
            for (Vec3 vertex : polygon) {
                Vec3 point = planeOrigin.with(horizontal, vertex.x).with(vertical, vertex.y);
                double depth = direction.dot(point.subtract(origin));
                low = Math.min(low, depth);
                high = Math.max(high, depth);
            }
        }
        return new PortFootprint(Math.min(1, fraction), area, low, high, patches);
    }

    private static AABB scaled(AABB box, Vec3 scale) {
        if (scale.x == 1 && scale.y == 1 && scale.z == 1) {
            return box;
        }

        return new AABB(box.minX * scale.x, box.minY * scale.y, box.minZ * scale.z, box.maxX * scale.x, box.maxY * scale.y, box.maxZ * scale.z);
    }

    private record Piece(Patch patch, double fraction) {
    }
}
