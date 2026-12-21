package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.LaserStream.Active;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class LaserConnection {
    private static final AtomicLong SESSIONS = new AtomicLong();
    private static final int POSE_CREDIT = 3;
    private static final int MAX_BATCH = 256;

    final Set<Long> watched = new HashSet<>();
    final Set<BlockPos> dirty = new HashSet<>();
    private final long session = SESSIONS.incrementAndGet();
    private final Map<BlockPos, Baseline> sent = new HashMap<>();
    private final LinkedHashMap<BlockPos, Pending> controls = new LinkedHashMap<>();
    private final LinkedHashMap<BlockPos, Pending> poses = new LinkedHashMap<>();
    private final Set<BlockPos> rebuild = new HashSet<>();
    private final Set<BlockPos> resume = new HashSet<>();
    private long issued;
    private long received;
    private long subscription;

    boolean observes(Set<Long> keys) {
        for (long key : keys) {
            if (watched.contains(key)) {
                return true;
            }
        }
        return false;
    }

    void received(LaserReceiptPacket receipt) {
        long sequence = receipt.sequence();
        if (receipt.session() != session || sequence <= received || sequence > issued) {
            return;
        }

        BlockPos missing = receipt.missing();
        if (missing == null) {
            received = sequence;
            return;
        }

        Baseline last = sent.get(missing);
        if (last != null && sequence <= last.sequence) {
            rebuild.add(missing);
            dirty.add(missing);
        }
    }

    void flush(ServerPlayer player, Map<BlockPos, Active> active) {
        List<LaserUpdatePacket> packets = drain(player.serverLevel().dimension().location(), active);
        if (packets.isEmpty()) {
            return;
        }

        PacketDistributor.sendToPlayer(player, packets.getFirst(), packets.subList(1, packets.size()).toArray(LaserUpdatePacket[]::new));
    }

    List<LaserUpdatePacket> drain(ResourceLocation dimension, Map<BlockPos, Active> active) {
        for (BlockPos pos : dirty) {
            update(pos, active.get(pos));
        }
        dirty.clear();
        if (controls.isEmpty() && poses.isEmpty()) {
            return List.of();
        }

        long outstanding = issued - received;
        if (outstanding > POSE_CREDIT || outstanding == POSE_CREDIT && controls.isEmpty()) {
            return List.of();
        }

        long sequence = ++issued;
        int count = Math.min(MAX_BATCH, controls.size() + (outstanding < POSE_CREDIT ? poses.size() : 0));
        List<LaserUpdatePacket> packets = new ArrayList<>(count);
        while (packets.size() < count) {
            boolean pose = controls.isEmpty();
            Entry<BlockPos, Pending> entry = pose ? poses.pollFirstEntry() : controls.pollFirstEntry();
            BlockPos pos = entry.getKey();
            Pending next = entry.getValue();
            Baseline old = sent.get(pos);
            boolean clear = next.frame.empty();
            boolean reset = rebuild.remove(pos);
            boolean full = clear || reset || old == null || old.view.instance != next.instance;
            LaserFrame before = full ? LaserFrame.EMPTY : old.view.frame;
            long base = full ? 0 : old.sequence;
            LaserPatch patch = clear ? null : LaserPatch.between(before, next.frame);
            packets.add(new LaserUpdatePacket(dimension, session, sequence, packets.size() + 1 == count, pos, base, next.instance, next.path, next.subscription, next.geometry, next.tint, next.brightness, pose && !full, patch));
            if (clear) {
                sent.remove(pos);
            }
            else {
                sent.put(pos, new Baseline(sequence, next));
            }
            if (resume.remove(pos)) {
                dirty.add(pos);
            }
        }
        return packets;
    }

    private void update(BlockPos pos, @Nullable Active active) {
        Baseline baseline = sent.get(pos);
        Pending previous = baseline == null ? null : baseline.view;
        LaserFrame visible = active == null ? LaserFrame.EMPTY : active.frame().restrict(watched);
        if (active == null || visible.empty()) {
            poses.remove(pos);
            resume.remove(pos);
            if (previous == null) {
                controls.remove(pos);
                return;
            }

            controls.put(pos, new Pending(LaserFrame.EMPTY, previous.instance, previous.path, ++subscription, previous.geometry, previous.tint, previous.brightness));
            return;
        }

        Pending waiting = controls.get(pos);
        if (waiting != null && (waiting.frame.empty() || waiting.instance == active.instance() && waiting.path == active.path() && waiting.tint == active.tint() && waiting.frame.columns().equals(visible.columns()))) {
            resume.add(pos);
            return;
        }

        boolean same = previous != null && previous.instance == active.instance() && previous.frame.columns().equals(visible.columns());
        long version = same ? previous.subscription : ++subscription;
        Pending next = new Pending(visible, active.instance(), active.path(), version, active.geometry(), active.tint(), active.brightness());
        if (same && !rebuild.contains(pos) && !controls.containsKey(pos)) {
            if (previous.frame.equals(visible) && previous.tint == next.tint && previous.path == next.path) {
                poses.remove(pos);
                return;
            }
            if (previous.path == next.path && previous.tint == next.tint) {
                poses.put(pos, next);
                return;
            }
        }

        poses.remove(pos);
        resume.remove(pos);
        controls.put(pos, next);
    }

    private record Baseline(long sequence, Pending view) {
    }

    private record Pending(LaserFrame frame, long instance, long path, long subscription, long geometry, long tint, short brightness) {
    }
}
