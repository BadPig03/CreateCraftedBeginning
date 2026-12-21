package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.ContraptionHandler;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class ShutterMotion {
    private final Map<AbstractContraptionEntity, Mounted> mountedByEntity = new IdentityHashMap<>();
    private final List<Target> ordered = new ArrayList<>();

    private Map<UUID, ShipShutter> ships = new HashMap<>();
    private Map<UUID, ShipShutter> nextShips = new HashMap<>();

    static List<Target> capture(ServerLevel level) {
        Map<Integer, WeakReference<AbstractContraptionEntity>> loaded = ContraptionHandler.loadedContraptions.get(level);
        List<Target> targets = new ArrayList<>(loaded.size());
        for (WeakReference<AbstractContraptionEntity> reference : loaded.values()) {
            AbstractContraptionEntity entity = reference.get();
            if (entity == null || !entity.isAlive()) {
                continue;
            }

            Contraption contraption = entity.getContraption();
            if (contraption == null || contraption.bounds == null) {
                continue;
            }

            MountedPose pose = MountedPose.of(entity);
            targets.add(Mounted.of(contraption, pose, contraption.bounds));
        }
        SubLevelBridge.visitBodies(level, body -> targets.add(new ShipShutter(level, body)));
        return targets;
    }

    List<Target> update(ServerLevel level, Change changed) {
        Map<Integer, WeakReference<AbstractContraptionEntity>> loaded = ContraptionHandler.loadedContraptions.get(level);
        ordered.clear();
        SubLevelBridge.visitBodies(level, body -> {
            UUID id = body.id();
            ShipShutter old = ships.remove(id);
            ShipShutter ship = old;
            if (old == null || !old.matches(body)) {
                ship = new ShipShutter(level, body);
                if (old != null) {
                    changed.accept(old.bounds(), old);
                }
                changed.accept(ship.bounds(), ship);
            }
            nextShips.put(id, ship);
            ordered.add(ship);
        });
        for (ShipShutter removed : ships.values()) {
            changed.accept(removed.bounds(), removed);
        }
        ships.clear();
        Map<UUID, ShipShutter> empty = ships;
        ships = nextShips;
        nextShips = empty;
        if (mountedByEntity.isEmpty() && loaded.isEmpty()) {
            return ordered;
        }

        mountedByEntity.entrySet().removeIf(entry -> {
            AbstractContraptionEntity entity = entry.getKey();
            if (entity.isAlive() && loaded.containsKey(entity.getId())) {
                return false;
            }

            Mounted old = entry.getValue();
            changed.accept(old.bounds(), null);
            return true;
        });
        for (WeakReference<AbstractContraptionEntity> reference : loaded.values()) {
            AbstractContraptionEntity entity = reference.get();
            if (entity == null || !entity.isAlive()) {
                continue;
            }

            Contraption contraption = entity.getContraption();
            if (contraption == null || contraption.bounds == null) {
                Mounted removed = mountedByEntity.remove(entity);
                if (removed != null) {
                    changed.accept(removed.bounds(), null);
                }
                continue;
            }

            MountedPose pose = MountedPose.of(entity);
            AABB localBounds = contraption.bounds;
            Mounted old = mountedByEntity.get(entity);
            if (old != null && old.carrier() == contraption && old.localBounds().equals(localBounds) && old.pose().equals(pose)) {
                ordered.add(old);
                continue;
            }

            Mounted target = Mounted.of(contraption, pose, localBounds);
            AABB current = target.bounds();
            AABB oldBounds = old == null ? null : old.bounds();
            mountedByEntity.put(entity, target);
            ordered.add(target);
            if (oldBounds != null && !current.equals(oldBounds)) {
                changed.accept(oldBounds, null);
            }
            changed.accept(current, null);
        }
        return ordered;
    }

    void blockChanged(ServerLevel level, BlockPos pos, Change changed) {
        if (ships.isEmpty()) {
            return;
        }

        ShipShutter ship = ships.get(SubLevelBridge.subLevelId(level, pos));
        if (ship == null) {
            return;
        }

        changed.accept(ship.blockBounds(pos), ship);
    }

    @FunctionalInterface
    interface Change {
        void accept(AABB bounds, @Nullable ShipShutter ship);
    }

    sealed interface Target permits Mounted, ShipShutter {}

    record Mounted(Contraption carrier, AABB localBounds, MountedPose pose, AABB bounds, AABB reach) implements Target {
        private static Mounted of(Contraption carrier, MountedPose pose, AABB localBounds) {
            AABB bounds = pose.worldBounds(localBounds);
            return new Mounted(carrier, localBounds, pose, bounds, bounds.inflate(StraightLaserQuery.OWNER_PADDING));
        }
    }
}
