package net.ty.createcraftedbeginning.content.opticalpower.amethystmirror;

import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AmethystMirrorTargeting {
    static final int TARGET_RANGE = 32;
    private static final double TARGET_TOLERANCE = 0.02;
    private static final double HIT_POSITION_TOLERANCE_SQUARED = 1.0E-10;
    private static final double LOADED_BOUNDARY_BACKOFF = 1.0E-5;

    private AmethystMirrorTargeting() {
    }

    static boolean isWithinAimRange(Player player, BlockPos mirror) {
        return player.getEyePosition().distanceToSqr(Vec3.atCenterOf(mirror)) <= TARGET_RANGE * TARGET_RANGE;
    }

    static AmethystMirrorAimStatus getStatus(Level level, BlockPos mirror, @Nullable BlockHitResult hit) {
        if (hit == null || hit.getType() != Type.BLOCK) {
            return AmethystMirrorAimStatus.NO_TARGET;
        }

        if (mirror.equals(hit.getBlockPos())) {
            return AmethystMirrorAimStatus.SELF;
        }

        if (Vec3.atCenterOf(mirror).distanceToSqr(worldPoint(level, hit.getBlockPos(), hit.getLocation())) > TARGET_RANGE * TARGET_RANGE) {
            return AmethystMirrorAimStatus.TOO_FAR;
        }

        return AmethystMirrorAimStatus.READY;
    }

    static Vec3 worldPoint(Level level, BlockPos owner, Vec3 point) {
        return SubLevelBridge.createLogicalTransform(level, Vec3.atCenterOf(owner)).transformPosition(point);
    }

    static @Nullable BlockHitResult findTarget(Level level, Player player, BlockPos mirror) {
        Vec3 start = player.getEyePosition();
        double reach = TARGET_RANGE + start.distanceTo(Vec3.atCenterOf(mirror)) + 1;
        Vec3 end = start.add(player.getViewVector(1).scale(reach));
        return clipLoaded(level, player, start, end);
    }

    @SuppressWarnings("ConstantValue")
    static @Nullable BlockHitResult clipLoaded(Level level, Player player, Vec3 start, Vec3 end) {
        if (!level.isLoaded(BlockPos.containing(start))) {
            return null;
        }

        BlockPos unloaded = BlockGetter.traverseBlocks(start, end, level, (world, pos) -> {
            if (world.isLoaded(pos)) {
                return null;
            }

            return pos.immutable();
        }, world -> null);
        Vec3 clipEnd = end;
        if (unloaded != null) {
            Vec3 boundaryEnd = end.add(end.subtract(start).scale(LOADED_BOUNDARY_BACKOFF));
            Vec3 boundary = new AABB(unloaded).clip(start, boundaryEnd).orElse(start);
            clipEnd = boundary.lerp(start, LOADED_BOUNDARY_BACKOFF);
            if (clipEnd.equals(start)) {
                return null;
            }
        }
        BlockHitResult hit = level.clip(new ClipContext(start, clipEnd, Block.OUTLINE, Fluid.NONE, new AmethystMirrorAimRay(player)));
        if (unloaded != null && hit.getType() != Type.BLOCK) {
            return null;
        }

        return hit;
    }

    static @Nullable BlockHitResult snap(Level level, Player player, @Nullable BlockHitResult hit) {
        if (hit == null || hit.getType() != Type.BLOCK || hit.isInside()) {
            return null;
        }

        BlockPos pos = hit.getBlockPos();
        Vec3 point = hit.getLocation();
        Vec3 origin = Vec3.atLowerCornerOf(pos);
        Vec3 local = point.subtract(origin);
        Direction face = hit.getDirection();
        AmethystMirrorGeometry geometry = null;
        List<AABB> boxes;
        if (level.getBlockEntity(pos) instanceof AmethystMirrorBlockEntity mirror) {
            geometry = mirror.opticalGeometry();
            origin = Vec3.atCenterOf(pos);
            local = geometry.toLocal(point.subtract(origin));
            boxes = AmethystMirrorShape.localBoxes();
        }
        else {
            AmethystMirrorAimRay ray = new AmethystMirrorAimRay(player);
            boxes = ray.getBlockShape(level.getBlockState(pos), level, pos).toAabbs();
        }

        Vec3 best = null;
        double nearest = Double.POSITIVE_INFINITY;
        for (AABB box : boxes) {
            if (!box.inflate(AmethystMirrorGeometry.HIT_TOLERANCE).contains(local)) {
                continue;
            }

            for (Direction side : Iterate.directions) {
                Vec3 normal = Vec3.atLowerCornerOf(side.getNormal());
                if (geometry != null) {
                    normal = geometry.toWorld(normal);
                }
                if (Direction.getNearest(normal.x, normal.y, normal.z) != face) {
                    continue;
                }

                Axis axis = side.getAxis();
                double plane = side.getAxisDirection() == AxisDirection.POSITIVE ? box.max(axis) : box.min(axis);
                if (Math.abs(local.get(axis) - plane) > AmethystMirrorGeometry.HIT_TOLERANCE) {
                    continue;
                }

                Vec3 vertex = local.with(axis, plane);
                for (Axis tangent : Axis.values()) {
                    if (tangent == axis) {
                        continue;
                    }

                    double min = Math.ceil(box.min(tangent) * 16);
                    double max = Math.floor(box.max(tangent) * 16);
                    if (min > max) {
                        vertex = null;
                        break;
                    }

                    vertex = vertex.with(tangent, Math.clamp(Math.round(local.get(tangent) * 16), min, max) / 16);
                }
                if (vertex != null && vertex.distanceToSqr(local) < nearest) {
                    nearest = vertex.distanceToSqr(local);
                    best = vertex;
                }
            }
        }
        if (best == null) {
            return null;
        }

        if (geometry != null) {
            best = geometry.toWorld(best);
        }
        return new BlockHitResult(origin.add(best), face, pos, false);
    }

    static @Nullable BlockHitResult validate(Level level, Player player, BlockPos mirror, BlockPos targetPos, Vec3 raw) {
        if (!Double.isFinite(raw.x) || !Double.isFinite(raw.y) || !Double.isFinite(raw.z) || mirror.equals(targetPos) || !level.isLoaded(targetPos)) {
            return null;
        }

        Vec3 start = player.getEyePosition();
        Vec3 world = worldPoint(level, targetPos, raw);
        int validationRange = TARGET_RANGE + 1;
        if (!(world.distanceToSqr(Vec3.atCenterOf(mirror)) <= validationRange * validationRange)) {
            return null;
        }

        Vec3 end = world.add(world.subtract(start).normalize().scale(TARGET_TOLERANCE));
        BlockHitResult hit = clipLoaded(level, player, start, end);
        if (hit == null || hit.getType() != Type.BLOCK || !hit.getBlockPos().equals(targetPos) || hit.getLocation().distanceToSqr(raw) > HIT_POSITION_TOLERANCE_SQUARED) {
            return null;
        }

        BlockHitResult vertex = snap(level, player, hit);
        if (getStatus(level, mirror, vertex) != AmethystMirrorAimStatus.READY) {
            return null;
        }

        return vertex;
    }
}
