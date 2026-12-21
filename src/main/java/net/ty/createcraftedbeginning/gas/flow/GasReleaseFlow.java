package net.ty.createcraftedbeginning.gas.flow;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseArea;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseContext;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import net.ty.createcraftedbeginning.platform.SubLevelBridge.CoordinateTransform;
import net.ty.createcraftedbeginning.platform.SubLevelBridge.EntityArea;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasReleaseFlow {
    private static final double PRESSURE_STEPS = 3;
    private static final double REFERENCE_FLOW_GU_PER_TICK = 1000;
    private static final double REFERENCE_BURST_GU = 2000;
    private static final double BASE_ACCELERATION = 0.12;
    private static final double BASE_IMPULSE = 0.8;
    private static final double ITEM_AND_XP_PUSH_MULTIPLIER = 0.5;
    private static final double SNEAKING_PLAYER_PUSH_MULTIPLIER = 0.25;
    private static final double RAY_EPSILON = 0.0001;

    private final GasFlowFrame frame;
    private final BlockPos sourcePos;
    private final Vec3 direction;
    private final boolean continuous;
    private final Map<GasReleaseArea, Emission> emissions = new LinkedHashMap<>();
    private double amount;
    private GasReleaseArea largestArea = new GasReleaseArea(1);

    GasReleaseFlow(GasReleaseContext context, boolean continuous) {
        BlockPos pos = context.sourcePos();
        frame = GasFlowFrame.capture(context.level(), pos);
        sourcePos = pos.immutable();
        direction = context.direction().map(value -> Vec3.atLowerCornerOf(value.getNormal())).orElse(Vec3.ZERO);
        this.continuous = continuous;
    }

    void add(GasReleaseContext context) {
        double released = context.gasAmount();
        double pressureDeltaPa = context.pressureDeltaPa().orElse(0);
        double pressure = Mth.clamp(Math.log1p(pressureDeltaPa / GasPressure.REFERENCE_PRESSURE_PA) / Math.log(2) / PRESSURE_STEPS, 0, 1);
        amount += released;
        GasReleaseArea area = context.releaseArea();
        Emission emission = emissions.computeIfAbsent(area, ignored -> new Emission());
        emission.amount += released;
        emission.weightedPressure += released * pressure;

        if (area.sideLength() <= largestArea.sideLength()) {
            return;
        }

        largestArea = area;
    }

    void collect(ServerLevel level, double multiplier, Map<Entity, GasFlowTarget> targets) {
        boolean directional = direction.lengthSqr() > 0;
        Vec3 halfSize = frame.halfSize();
        Vec3 face = direction.multiply(halfSize);
        AABB localBounds = largestArea.bounds(Vec3.ZERO, halfSize, direction);
        AABB worldBounds = frame.worldBounds(localBounds);
        Vec3 origin = frame.center();
        Vec3 worldDirection = frame.transformNormal(direction);
        Vec3 mouth = frame.transformPosition(face);
        double referenceAmount = continuous ? REFERENCE_FLOW_GU_PER_TICK : REFERENCE_BURST_GU;
        double base = continuous ? BASE_ACCELERATION : BASE_IMPULSE;
        List<Contribution> contributions = new ArrayList<>(emissions.size());
        for (Entry<GasReleaseArea, Emission> entry : emissions.entrySet()) {
            GasReleaseArea area = entry.getKey();
            Emission emission = entry.getValue();
            double emissionAmount = emission.amount;
            double pressure = emission.weightedPressure / emissionAmount;
            double strength = base * emissionAmount / (amount + referenceAmount) * (0.5 + 0.5 * pressure) * multiplier;
            EntityArea targetsArea = SubLevelBridge.createEntityArea(frame, area.bounds(Vec3.ZERO, halfSize, direction));
            contributions.add(new Contribution(targetsArea, halfSize.scale(area.sideLength()), strength));
        }

        Vec3 directionalRayStart = mouth.add(worldDirection.scale(RAY_EPSILON));
        Vec3 directionSquared = direction.multiply(direction);
        Set<Entity> processed = new HashSet<>();
        for (Entity candidate : level.getEntitiesOfClass(Entity.class, worldBounds)) {
            Entity entity = candidate.getRootVehicle();
            if (!processed.add(entity) || !GasFlowTarget.canAffect(entity)) {
                continue;
            }

            CoordinateTransform transform = SubLevelBridge.createEntityTransform(entity);
            Vec3 point = GasFlowGeometry.closestPoint(entity, transform, directional ? mouth : origin);
            Vec3 offset = point.subtract(origin);
            Vec3 pushDirection = worldDirection;
            Vec3 rayStart = directionalRayStart;
            if (!directional) {
                double distance = offset.length();
                if (distance <= RAY_EPSILON) {
                    continue;
                }

                pushDirection = offset.scale(1 / distance);
                Vec3 localOffset = frame.inverseTransformNormal(offset);
                double exitScale = Math.max(Math.abs(localOffset.x) / halfSize.x, Math.max(Math.abs(localOffset.y) / halfSize.y, Math.abs(localOffset.z) / halfSize.z));
                rayStart = origin.add(offset.scale(1 / Math.max(1, exitScale))).add(pushDirection.scale(RAY_EPSILON));
            }

            if (!GasFlowGeometry.canSee(level, entity, sourcePos, rayStart, point)) {
                continue;
            }

            double entityMultiplier = 1;
            if (continuous && directional) {
                AABB bounds = entity.getBoundingBox();
                Vec3 center = transform.transformPosition(bounds.getCenter());
                double radius = GasFlowGeometry.projectedRadius(bounds, transform, worldDirection);
                double forwardDistance = center.subtract(mouth).dot(worldDirection);
                entityMultiplier *= Mth.clamp((forwardDistance + radius) / (2 * radius), 0, 1);
            }

            if (entity instanceof ItemEntity || entity instanceof ExperienceOrb) {
                entityMultiplier *= ITEM_AND_XP_PUSH_MULTIPLIER;
            }

            if (entity instanceof Player && entity.isShiftKeyDown()) {
                entityMultiplier *= SNEAKING_PLAYER_PUSH_MULTIPLIER;
            }

            Vec3 localPoint = frame.inverseTransformPosition(point);
            Vec3 crossPoint = localPoint.subtract(direction.scale(localPoint.dot(direction)));
            double alongAxis = directional ? localPoint.subtract(face).dot(direction) : 0;
            double strength = 0;
            for (Contribution contribution : contributions) {
                if (!contribution.area().intersects(entity)) {
                    continue;
                }

                Vec3 extent = contribution.halfSize();
                double distance = Math.max(Math.abs(localPoint.x) / extent.x, Math.max(Math.abs(localPoint.y) / extent.y, Math.abs(localPoint.z) / extent.z));
                if (directional) {
                    double axial = alongAxis / (2 * extent.dot(directionSquared));
                    double lateral = Math.max(Math.abs(crossPoint.x) / extent.x, Math.max(Math.abs(crossPoint.y) / extent.y, Math.abs(crossPoint.z) / extent.z));
                    distance = Math.max(axial, lateral);
                }

                strength += contribution.strength() * (1 - Mth.clamp(distance, 0, 1));
            }

            if (strength <= 0) {
                continue;
            }

            targets.computeIfAbsent(entity, ignored -> new GasFlowTarget()).add(pushDirection.scale(strength * entityMultiplier), continuous);
        }
    }

    private record Contribution(EntityArea area, Vec3 halfSize, double strength) {}

    private static final class Emission {
        private double amount;
        private double weightedPressure;
    }
}
