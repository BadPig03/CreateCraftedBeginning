package net.ty.createcraftedbeginning.content.end.endwarpgate;

import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.SectionPos;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent.Post;
import net.ty.createcraftedbeginning.api.CCBAPI;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.IdentityHashMap;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID)
public final class GateTravel {
    private static final Map<Entity, Crossing> CROSSINGS = new IdentityHashMap<>();
    private static final Map<Entity, Gate> ARRIVALS = new IdentityHashMap<>();

    private GateTravel() {
    }

    public static void afterMove(Entity entity, MoverType type, Vec3 movement) {
        if (!(entity.level() instanceof ServerLevel level)) {
            return;
        }

        boolean walking = type == MoverType.PLAYER && entity instanceof ServerPlayer;
        double span = entity.getBbWidth() + 2 * Gate.HALF_THICKNESS;
        boolean fast = Math.abs(movement.x) >= span || Math.abs(movement.z) >= span;
        if (!fast && (!walking || CROSSINGS.isEmpty())) {
            return;
        }

        Crossing contact = CROSSINGS.get(entity);
        if (contact != null && (contact.playerMotion() != null || !contact.entry().equals(entity.position()))) {
            return;
        }

        Vec3 playerMotion = walking ? movement : null;
        if (fast && GateFrames.supported(level) && !(entity instanceof CarriageContraptionEntity) && !entity.isPassenger() && entity.canUsePortal(false)) {
            Crossing crossed = sweptCrossing(level, entity, movement, span * 0.5, playerMotion);
            if (crossed != null) {
                CROSSINGS.put(entity, crossed);
                return;
            }
        }

        if (!walking || contact == null) {
            return;
        }

        CROSSINGS.put(entity, new Crossing(contact.gate(), contact.entry(), movement));
    }

    static void touch(ServerLevel level, BlockPos pos, Entity entity) {
        if (entity.level() != level || entity instanceof CarriageContraptionEntity || entity.isPassenger() || !entity.canUsePortal(false) || CROSSINGS.containsKey(entity)) {
            return;
        }

        Gate gate = GateNetwork.active(level, pos);
        if (gate == null || !gate.contains(pos) || !overlaps(entity, gate)) {
            return;
        }

        if (gate.equals(ARRIVALS.get(entity)) || holdForCooldown(entity, gate)) {
            return;
        }

        CROSSINGS.put(entity, new Crossing(gate, entity.position(), null));
    }

    private static @Nullable Crossing sweptCrossing(ServerLevel level, Entity entity, Vec3 movement, double clearance, @Nullable Vec3 playerMotion) {
        GateStore store = GateStore.get(level);
        AABB bounds = entity.getBoundingBox();
        AABB path = bounds.expandTowards(-movement.x, -movement.y, -movement.z);
        int lastX = SectionPos.blockToSectionCoord(path.maxX);
        int lastZ = SectionPos.blockToSectionCoord(path.maxZ);
        double earliest = 1;
        Gate first = null;
        Vec3 end = entity.position();
        Vec3 start = end.subtract(movement);
        for (int x = SectionPos.blockToSectionCoord(path.minX); x <= lastX; x++) {
            for (int z = SectionPos.blockToSectionCoord(path.minZ); z <= lastZ; z++) {
                for (Gate gate : store.in(level, new ChunkPos(x, z))) {
                    if (store.partner(gate) == null || gate.equals(ARRIVALS.get(entity))) {
                        continue;
                    }

                    Axis normal = gate.along().getClockWise().getAxis();
                    double plane = gate.origin().get(normal) + 0.5;
                    double from = start.get(normal) - plane;
                    double to = end.get(normal) - plane;
                    if (from * to >= 0 || Math.abs(from) < clearance || Math.abs(to) < clearance) {
                        continue;
                    }

                    double time = from / (from - to);
                    if (time >= earliest || !overlaps(bounds.move(movement.scale(time - 1)), gate)) {
                        continue;
                    }

                    earliest = time;
                    first = gate;
                }
            }
        }

        if (first == null || holdForCooldown(entity, first)) {
            return null;
        }

        return new Crossing(first, start.lerp(end, earliest), playerMotion);
    }

    @SubscribeEvent
    private static void onTick(Post event) {
        if (!CROSSINGS.isEmpty()) {
            Map<Entity, Crossing> pending = new IdentityHashMap<>(CROSSINGS);
            CROSSINGS.clear();
            pending.forEach((entity, crossing) -> crossing.transfer(entity));
        }

        if (ARRIVALS.isEmpty()) {
            return;
        }

        ARRIVALS.entrySet().removeIf(entry -> !overlaps(entry.getKey(), entry.getValue()));
    }

    @SubscribeEvent
    private static void onStopped(ServerStoppedEvent event) {
        CROSSINGS.clear();
        ARRIVALS.clear();
    }

    private static boolean holdForCooldown(Entity entity, Gate gate) {
        if (!(entity instanceof ServerPlayer player) || !player.isOnPortalCooldown()) {
            return false;
        }

        ARRIVALS.put(player, gate);
        return true;
    }

    private static boolean overlaps(Entity entity, Gate gate) {
        return !entity.isRemoved() && entity.level().dimension() == gate.dimension() && overlaps(entity.getBoundingBox(), gate);
    }

    private static boolean overlaps(AABB bounds, Gate gate) {
        BlockPos origin = gate.origin();
        double x = origin.getX();
        double y = origin.getY();
        double z = origin.getZ();
        double halfThickness = Gate.HALF_THICKNESS;
        if (gate.axis() == Axis.X) {
            return bounds.intersects(x, y, z + 0.5 - halfThickness, x + gate.width(), y + gate.height(), z + 0.5 + halfThickness);
        }

        return bounds.intersects(x + 0.5 - halfThickness, y, z, x + 0.5 + halfThickness, y + gate.height(), z + gate.width());
    }

    private record Crossing(Gate gate, Vec3 entry, @Nullable Vec3 playerMotion) {
        private void transfer(Entity entity) {
            if (entity.isRemoved() || entity.isPassenger() || !entity.canUsePortal(false) || !(entity.level() instanceof ServerLevel level) || level.dimension() != gate.dimension()) {
                return;
            }

            if (holdForCooldown(entity, gate)) {
                return;
            }

            Gate destination = GateNetwork.partner(level, gate);
            if (destination == null) {
                return;
            }

            ServerLevel target = level.getServer().getLevel(destination.dimension());
            if (target == null || !level.getServer().isLevelEnabled(target) || !entity.canChangeDimensions(level, target)) {
                return;
            }

            if (entity.isVehicle()) {
                for (Entity passenger : entity.getIndirectPassengers()) {
                    if (!passenger.canUsePortal(true) || !passenger.canChangeDimensions(level, target)) {
                        return;
                    }
                }
            }

            if (!GateNetwork.validate(level, gate) || !GateNetwork.validate(target, destination)) {
                return;
            }

            Vec3 exit = gate.mapTo(destination, entry);
            Vec3 speed = gate.rotateTo(destination, playerMotion == null ? entity.getDeltaMovement() : playerMotion);
            float yaw = Mth.wrapDegrees(entity.getYRot() + gate.rotationTo(destination));
            entity.changeDimension(new DimensionTransition(target, exit, speed, yaw, entity.getXRot(), DimensionTransition.PLACE_PORTAL_TICKET.then(moved -> {
                ARRIVALS.put(moved, destination);
                if (!(moved instanceof ServerPlayer player) || moved != entity) {
                    return;
                }

                player.setDeltaMovement(speed);
                player.connection.send(new ClientboundSetEntityMotionPacket(player));
            })));
        }
    }
}
