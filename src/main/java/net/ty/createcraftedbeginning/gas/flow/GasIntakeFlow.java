package net.ty.createcraftedbeginning.gas.flow;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import net.ty.createcraftedbeginning.platform.SubLevelBridge.CoordinateTransform;
import net.ty.createcraftedbeginning.platform.SubLevelBridge.EntityArea;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasIntakeFlow {
    private static final double REFERENCE_FLOW_GU_PER_TICK = 1000;
    private static final double MAX_ACCELERATION = 0.12;
    private static final double APPROACH_SPEED = 0.25;
    private static final double ARRIVAL_RESPONSE = 0.5;
    private static final double MOUTH_CLEARANCE = 0.03;
    private static final double RAY_EPSILON = 0.0001;

    private final GasFlowFrame frame;
    private final BlockPos sourcePos;
    private final Vec3 direction;
    private double amount;

    GasIntakeFlow(Level level, BlockPos pos, Direction direction) {
        frame = GasFlowFrame.capture(level, pos);
        sourcePos = pos.immutable();
        this.direction = Vec3.atLowerCornerOf(direction.getNormal());
    }

    void add(long amount) {
        this.amount += amount;
    }

    void collect(ServerLevel level, Map<Entity, GasFlowTarget> targets) {
        Vec3 sourceHalfSize = frame.halfSize();
        AABB localBounds = GasIntakeArea.bounds(sourceHalfSize, direction);
        Vec3 halfSize = new Vec3(localBounds.getXsize(), localBounds.getYsize(), localBounds.getZsize()).scale(0.5);
        Vec3 face = direction.multiply(sourceHalfSize);
        EntityArea area = SubLevelBridge.createEntityArea(level, frame, localBounds);
        Vec3 axis = frame.transformNormal(direction);
        Vec3 mouth = frame.transformPosition(face);
        Vec3 rayStart = mouth.add(axis.scale(RAY_EPSILON));
        double flowAmount = amount;
        double strength = MAX_ACCELERATION * flowAmount / (flowAmount + REFERENCE_FLOW_GU_PER_TICK);
        double axialSpan = 2 * halfSize.dot(direction.multiply(direction));

        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, frame.worldBounds(localBounds))) {
            if (!GasFlowTarget.canAffect(item) || item.isPassenger() || !area.intersects(item)) {
                continue;
            }

            CoordinateTransform transform = SubLevelBridge.createEntityTransform(item);
            AABB bounds = item.getBoundingBox();
            Vec3 center = transform.transformPosition(bounds.getCenter());
            Vec3 point = GasFlowGeometry.closestPoint(item, transform, mouth);
            double forwardDistance = center.subtract(mouth).dot(axis);
            if (forwardDistance < 0 || !GasFlowGeometry.canSee(level, item, sourcePos, rayStart, point)) {
                continue;
            }

            Vec3 localPoint = frame.inverseTransformPosition(point);
            Vec3 crossPoint = localPoint.subtract(direction.scale(localPoint.dot(direction)));
            double axial = localPoint.subtract(face).dot(direction) / axialSpan;
            double lateral = Math.max(Math.abs(crossPoint.x) / halfSize.x, Math.max(Math.abs(crossPoint.y) / halfSize.y, Math.abs(crossPoint.z) / halfSize.z));
            double attenuation = 1 - Mth.clamp(Math.max(axial, lateral), 0, 1);
            double radius = GasFlowGeometry.projectedRadius(bounds, transform, axis);
            Vec3 offset = mouth.add(axis.scale(radius + MOUTH_CLEARANCE)).subtract(center);
            double distance = offset.length();
            Vec3 desired = offset.scale(ARRIVAL_RESPONSE);
            if (distance * ARRIVAL_RESPONSE > APPROACH_SPEED) {
                desired = offset.scale(APPROACH_SPEED / distance);
            }

            double limit = strength * attenuation;
            if (limit <= 0) {
                continue;
            }

            targets.computeIfAbsent(item, ignored -> new GasFlowTarget()).addItemIntake(desired, limit);
        }
    }
}
