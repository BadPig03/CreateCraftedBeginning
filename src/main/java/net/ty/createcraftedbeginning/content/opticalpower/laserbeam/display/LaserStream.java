package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticalSection;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticalSection.End;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticalSection.Patch;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Leg;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.MountedPath;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Reception;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class LaserStream {
    private final Map<BlockPos, @Nullable StraightLaserBeam> changes = new HashMap<>();
    private final Set<BlockPos> replaced = new HashSet<>();
    private final Map<BlockPos, Active> active = new HashMap<>();
    private final Map<Long, Set<BlockPos>> byColumn = new HashMap<>();
    private final Map<ServerPlayer, LaserConnection> viewers = new IdentityHashMap<>();
    private long revision;

    static boolean rotation(StraightLaserBeam before, StraightLaserBeam after) {
        if (before.facing() != after.facing() || before.range() != after.range() || !Objects.equals(before.mounted(), after.mounted())) {
            return false;
        }

        StraightLaserHit a = before.hit();
        StraightLaserHit b = after.hit();
        List<OpticalSection> left = a.opticalSections();
        List<OpticalSection> right = b.opticalSections();
        MountedPath path = a.mountedPath();
        if (!Objects.equals(path, b.mountedPath()) || !a.axialCuts().equals(b.axialCuts()) || left.size() != right.size()) {
            return false;
        }

        List<Reception> oldContacts = a.receptions();
        List<Reception> newContacts = b.receptions();
        if (oldContacts.size() != newContacts.size()) {
            return false;
        }

        for (int i = 0; i < oldContacts.size(); i++) {
            Reception first = oldContacts.get(i);
            Reception second = newContacts.get(i);
            if (first.section() != second.section() || !sameTarget(first.hit(), second.hit())) {
                return false;
            }
        }

        for (int i = 0; i < left.size(); i++) {
            OpticalSection first = left.get(i);
            OpticalSection second = right.get(i);
            if (first.profile().slope() != second.profile().slope() || i == 0 && first.profile().signedWidth() != second.profile().signedWidth()) {
                return false;
            }

            List<AABB> oldBoxes = first.blockers();
            List<AABB> newBoxes = second.blockers();
            if (oldBoxes.size() != newBoxes.size()) {
                return false;
            }

            Vec3 oldStart = first.start();
            Vec3 newStart = second.start();
            boolean shifted = !oldBoxes.isEmpty() && !oldStart.equals(newStart);
            for (int j = 0; j < oldBoxes.size(); j++) {
                AABB oldBox = oldBoxes.get(j);
                AABB newBox = newBoxes.get(j);
                if (shifted) {
                    oldBox = oldBox.move(oldStart);
                    newBox = newBox.move(newStart);
                }
                if (!oldBox.equals(newBox)) {
                    return false;
                }
            }
            if (path != null && !path.mirrors().isEmpty() && i > path.mirrors().getFirst().section()) {
                continue;
            }
            if (first.patches().size() != second.patches().size()) {
                return false;
            }

            for (int j = 0; j < first.patches().size(); j++) {
                Patch p = first.patches().get(j);
                Patch q = second.patches().get(j);
                if (p.end() != q.end() || p.end() == End.BLOCK && !p.equals(q)) {
                    return false;
                }
            }
        }
        boolean rotated = false;
        int section = 0;
        int mirror = 0;
        while (true) {
            if (a.reason() == Stop.ENTITY || !sameTarget(a, b)) {
                return false;
            }

            if (path != null && a.reason() == Stop.UNLOADED) {
                return false;
            }

            Leg l = a.outgoing();
            Leg r = b.outgoing();
            if (l == null || r == null) {
                return rotated && l == r && (path == null || a.reason() != Stop.MOVING_BLOCK && mirror == path.mirrors().size());
            }
            if (l.getClass() != r.getClass()) {
                return false;
            }
            if (a.obstacle() == null) {
                if (a.reason() != Stop.MOVING_BLOCK || a.reflection() == null || path == null || mirror >= path.mirrors().size() || path.mirrors().get(mirror).section() != section) {
                    return false;
                }
                mirror++;
            }
            else if (path != null && a.reason() == Stop.MOVING_BLOCK) {
                return false;
            }
            if (a.transmission() != null) {
                assert b.transmission() != null;
                if (!a.transmission().profile().equals(b.transmission().profile())) {
                    return false;
                }
            }
            if (a.reflection() != null && !l.end().center().subtract(a.center()).normalize().equals(r.end().center().subtract(b.center()).normalize())) {
                rotated = true;
            }
            section++;
            a = l.end();
            b = r.end();
        }
    }

    private static boolean sameTarget(StraightLaserHit first, StraightLaserHit second) {
        return first.reason() == second.reason() && Objects.equals(first.obstacle(), second.obstacle()) && first.port() == second.port() && first.crystal().isEmpty() == second.crystal().isEmpty() && first.cageFraction() > 0 == second.cageFraction() > 0;
    }

    void change(@Nullable StraightLaserBeam previous, @Nullable StraightLaserBeam next) {
        if (previous != null && (next == null || !previous.emitter().equals(next.emitter()))) {
            changes.put(previous.emitter(), null);
            replaced.add(previous.emitter());
        }
        if (next != null && !next.equals(previous)) {
            changes.put(next.emitter(), next);
        }
    }

    void tracking(ServerPlayer player, long key, boolean leaving) {
        LaserConnection viewer = viewers.get(player);
        if (viewer == null) {
            if (leaving) {
                return;
            }

            viewer = new LaserConnection();
            viewers.put(player, viewer);
        }

        boolean changed = leaving ? viewer.watched.remove(key) : viewer.watched.add(key);
        if (changed) {
            viewer.dirty.addAll(byColumn.getOrDefault(key, Set.of()));
        }
    }

    void received(ServerPlayer player, LaserReceiptPacket receipt) {
        LaserConnection viewer = viewers.get(player);
        if (viewer != null) {
            viewer.received(receipt);
        }
    }

    void flush(ServerLevel level) {
        viewers.keySet().removeIf(player -> player.isRemoved() || player.serverLevel() != level || player.hasDisconnected());
        for (Entry<BlockPos, @Nullable StraightLaserBeam> entry : changes.entrySet()) {
            BlockPos source = entry.getKey();
            Active old = active.get(source);
            StraightLaserBeam beam = entry.getValue();
            Active next = null;
            if (beam != null) {
                next = Active.update(level, replaced.contains(source) ? null : old, beam, ++revision);
                active.put(source, next);
            }
            else {
                active.remove(source);
            }

            Set<Long> previous = old == null ? Set.of() : old.frame.columns();
            Set<Long> current = next == null ? Set.of() : next.frame.columns();
            for (long key : previous) {
                if (current.contains(key)) {
                    continue;
                }

                Set<BlockPos> owners = byColumn.get(key);
                owners.remove(source);
                if (owners.isEmpty()) {
                    byColumn.remove(key);
                }
            }
            for (long key : current) {
                if (!previous.contains(key)) {
                    byColumn.computeIfAbsent(key, ignored -> new HashSet<>()).add(source);
                }
            }
            for (LaserConnection viewer : viewers.values()) {
                if (viewer.observes(previous) || viewer.observes(current)) {
                    viewer.dirty.add(source);
                }
            }
        }
        changes.clear();
        replaced.clear();
        viewers.forEach((player, viewer) -> viewer.flush(player, active));
    }

    record Active(StraightLaserBeam beam, LaserFrame frame, long instance, long path, long geometry, long tint, short brightness) {
        static Active update(ServerLevel level, @Nullable Active previous, StraightLaserBeam beam, long revision) {
            short brightness = BeamBrightness.of(beam.fluxLm());
            if (previous == null) {
                return new Active(beam, LaserFrame.of(level, beam), revision, revision, revision, revision, brightness);
            }

            StraightLaserBeam old = previous.beam;
            long tint = brightness == previous.brightness ? previous.tint : revision;
            if (old.facing() == beam.facing() && old.range() == beam.range() && Objects.equals(old.mounted(), beam.mounted()) && old.hit().equals(beam.hit())) {
                return new Active(beam, previous.frame, previous.instance, previous.path, previous.geometry, tint, brightness);
            }

            LaserFrame frame = LaserFrame.of(level, beam);
            long path = rotation(old, beam) ? previous.path : revision;
            return new Active(beam, frame, previous.instance, path, revision, tint, brightness);
        }
    }
}
