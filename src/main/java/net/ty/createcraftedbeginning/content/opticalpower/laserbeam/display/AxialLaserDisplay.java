package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent.Unload;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticalSection;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.FoldedLaserBatch.Packed;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.FoldedLaserBatch.UploadBuffers;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID, value = Dist.CLIENT)
final class AxialLaserDisplay {
    private static final ThreadPoolExecutor WORKER = meshWorkers();
    private static final Map<BlockPos, Source> SOURCES = new HashMap<>();
    private static @Nullable ClientLevel world;

    private AxialLaserDisplay() {
    }

    private static ThreadPoolExecutor meshWorkers() {
        int count = Runtime.getRuntime().availableProcessors() >= 4 ? 2 : 1;
        ThreadPoolExecutor workers = new ThreadPoolExecutor(count, count, 30, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), Thread.ofPlatform().daemon().name("CCB axial laser mesh ", 1).factory());
        workers.allowCoreThreadTimeOut(true);
        return workers;
    }

    static void replace(ClientLevel level, BlockPos pos, LaserFrame frame, short brightness, boolean pose) {
        if (world != level) {
            clear();
            world = level;
        }

        Source source = SOURCES.computeIfAbsent(pos, ignored -> new Source());
        source.wanted.clear();
        if (frame.optical() != null) {
            Target target = new Target(frame.optical(), brightness);
            for (long key : frame.windows()) {
                source.wanted.put(key, target);
            }
        }
        else {
            frame.pieces().forEach((key, piece) -> {
                AxialLaserPacket packet = (AxialLaserPacket) piece;
                source.wanted.put(key, new Target(packet.span(), brightness));
            });
        }
        source.schedule(pos, pose);
    }

    static void remove(ClientLevel level, BlockPos pos) {
        if (level != world) {
            return;
        }

        Source source = SOURCES.remove(pos);
        if (source != null) {
            source.release(pos);
        }
    }

    static void collect(ClientLevel level, BeamCoverage coverage) {
        if (level != world) {
            return;
        }

        try (UploadBuffers buffers = new UploadBuffers()) {
            for (Entry<BlockPos, Source> entry : SOURCES.entrySet()) {
                Source source = entry.getValue();
                source.commit(level, entry.getKey(), buffers);
                for (Visible visible : source.live.values()) {
                    visible.batch.collect(coverage);
                }
            }
        }
    }

    static void flow(BeamFlow pass) {
        for (Entry<BlockPos, Source> entry : SOURCES.entrySet()) {
            for (Visible visible : entry.getValue().live.values()) {
                if (visible.mesh != null) {
                    pass.draw(entry.getKey(), visible.mesh);
                }
            }
        }
    }

    static void reload() {
        LaserPlayback.reload();
        SOURCES.forEach((pos, source) -> {
            source.release(pos);
            source.schedule(pos, false);
        });
    }

    @SubscribeEvent
    private static void onUnload(Unload event) {
        if (event.getLevel() == world) {
            clear();
        }
    }

    private static void clear() {
        SOURCES.forEach((pos, source) -> source.release(pos));
        SOURCES.clear();
        world = null;
    }

    private static final class Source {
        private final Map<Long, Target> wanted = new HashMap<>();
        private final Map<Long, Visible> live = new HashMap<>();
        private final ArrayDeque<Build> queue = new ArrayDeque<>();

        private void schedule(BlockPos pos, boolean pose) {
            if (!pose) {
                cancel();
            }
            if (wanted.isEmpty()) {
                release(pos);
                return;
            }

            Map<Long, Target> pending = new HashMap<>(wanted);
            Set<Long> retained = new HashSet<>();
            if (queue.isEmpty()) {
                for (Entry<Long, Visible> entry : live.entrySet()) {
                    long key = entry.getKey();
                    Target target = wanted.get(key);
                    Visible visible = entry.getValue();
                    if (target != null && visible.brightness == target.brightness && visible.span.equals(target.span)) {
                        retained.add(key);
                        pending.remove(key);
                    }
                }
                if (pending.isEmpty()) {
                    retain(pos, retained, null);
                    return;
                }
            }

            Build build = new Build(pos, Map.copyOf(pending), Map.copyOf(live), Set.copyOf(retained), pose);
            Build last = queue.peekLast();
            if (last != null && last.pose) {
                last.superseded = true;
            }
            queue.addLast(build);
            WORKER.execute(build);
        }

        private void commit(ClientLevel level, BlockPos pos, UploadBuffers buffers) {
            while (!queue.isEmpty()) {
                Build first = queue.getFirst();
                if (first.skipped) {
                    queue.removeFirst().close();
                    continue;
                }
                if (first.ready == null) {
                    return;
                }

                queue.removeFirst();
                while (!queue.isEmpty() && queue.getFirst().skipped) {
                    queue.removeFirst().close();
                }
                if (first.expired() && !queue.isEmpty() && queue.getFirst().ready != null) {
                    first.close();
                    continue;
                }

                publish(level, pos, first, buffers);
                return;
            }
        }

        private void publish(ClientLevel level, BlockPos pos, Build current, UploadBuffers buffers) {
            List<Prepared> ready = Objects.requireNonNull(current.ready);
            if (ready.isEmpty()) {
                current.close();
                LaserPlayback.retireFast(level, pos);
                release(pos);
                return;
            }

            try (current) {
                for (Prepared patch : ready) {
                    if (patch.packed != null) {
                        buffers.upload(patch.visible.batch, patch.packed);
                    }
                }
            }
            catch (RuntimeException | Error failure) {
                ready.forEach(patch -> patch.visible.batch.close());
                throw failure;
            }

            LaserPlayback.retireFast(level, pos);
            retain(pos, current.retained, buffers);
            for (Prepared patch : ready) {
                Visible visible = patch.visible;
                if (visible.mesh != null) {
                    visible.mesh.brightness = visible.brightness;
                }
                live.put(patch.column, visible);
                if (visible.impact != null) {
                    ImpactSparks.axial(level, pos, visible.impact, BeamBrightness.standard(visible.brightness));
                }
            }
        }

        private void retain(BlockPos pos, Set<Long> retained, @Nullable UploadBuffers buffers) {
            live.entrySet().removeIf(entry -> {
                if (retained.contains(entry.getKey())) {
                    return false;
                }

                if (buffers != null) {
                    buffers.retire(entry.getValue().batch);
                }
                entry.getValue().release(pos);
                return true;
            });
        }

        private void cancel() {
            queue.forEach(Build::close);
            queue.clear();
        }

        private void release(BlockPos pos) {
            cancel();
            live.values().forEach(visible -> visible.release(pos));
            live.clear();
        }
    }

    private static final class Build implements Runnable, AutoCloseable {
        private static final long EXPIRY = TimeUnit.MILLISECONDS.toNanos(50);

        private final BlockPos pos;
        private final Map<Long, Target> pending;
        private final Map<Long, Visible> previous;
        private final Set<Long> retained;
        private final boolean pose;
        private final long received = System.nanoTime();
        private volatile boolean superseded;
        private volatile boolean skipped;
        private volatile boolean retired;
        private volatile @Nullable List<Prepared> ready;

        private Build(BlockPos pos, Map<Long, Target> pending, Map<Long, Visible> previous, Set<Long> retained, boolean pose) {
            this.retained = retained;
            this.previous = previous;
            this.pos = pos;
            this.pending = pending;
            this.pose = pose;
        }

        @Override
        public void run() {
            if (retired || expired()) {
                skipped = true;
                return;
            }

            List<Prepared> results = new ArrayList<>(pending.size());
            try {
                AxialLaserColumn span = pending.values().iterator().next().span;
                List<OpticalSection> sections = span.sections();
                BlockPos anchor = pos;
                Map<Long, FoldedLaserMesh> meshes = Map.of();
                ImpactSite spot = null;
                if (!sections.isEmpty()) {
                    if (sections.getFirst().start().distanceToSqr(Vec3.atCenterOf(pos)) > 1) {
                        anchor = BlockPos.containing(sections.getFirst().start());
                    }
                    Map<Long, AxialLaserColumn> changed = new HashMap<>();
                    for (Entry<Long, Target> entry : pending.entrySet()) {
                        Visible current = previous.get(entry.getKey());
                        if (current == null || !current.span.equals(entry.getValue().span)) {
                            changed.put(entry.getKey(), entry.getValue().span);
                        }
                    }
                    if (!changed.isEmpty()) {
                        meshes = OpticalLaserMesh.buildVisible(anchor, span.range(), changed);
                        spot = OpticalLaserMesh.impact(anchor, sections);
                    }
                }
                for (Entry<Long, Target> entry : pending.entrySet()) {
                    if (retired) {
                        break;
                    }

                    long column = entry.getKey();
                    Target target = entry.getValue();
                    FoldedLaserMesh mesh;
                    ImpactSite impact;
                    Visible current = previous.get(column);
                    if (current != null && current.span.equals(target.span)) {
                        mesh = current.mesh;
                        impact = current.impact;
                    }
                    else if (sections.isEmpty()) {
                        mesh = AxialLaserMesh.build(pos, target.span);
                        impact = AxialLaserMesh.impact(pos, target.span);
                    }
                    else {
                        mesh = meshes.get(column);
                        impact = spot != null && spot.column() == column ? spot : null;
                    }
                    FoldedLaserBatch batch = new FoldedLaserBatch(anchor);
                    Packed packed = null;
                    if (mesh != null) {
                        packed = batch.pack(new BlockPos[]{pos}, new FoldedLaserMesh[]{mesh}, target.brightness);
                    }
                    results.add(new Prepared(entry.getKey(), new Visible(target.span, target.brightness, batch, mesh, impact), packed));
                }
            }
            catch (RuntimeException failure) {
                results.forEach(Prepared::close);
                CCBAPI.LOGGER.error("Withdrawing failed axial laser geometry at {} until its next snapshot.", pos, failure);
                ready = List.of();
                return;
            }
            catch (Error failure) {
                results.forEach(Prepared::close);
                throw failure;
            }

            synchronized (this) {
                if (retired) {
                    results.forEach(Prepared::close);
                    return;
                }

                ready = results;
            }
        }

        @Override
        public synchronized void close() {
            retired = true;
            List<Prepared> completed = ready;
            if (completed != null) {
                completed.forEach(Prepared::close);
                ready = null;
            }
            else if (!skipped) {
                WORKER.remove(this);
            }
        }

        private boolean expired() {
            return pose && superseded && System.nanoTime() - received >= EXPIRY;
        }
    }

    private record Target(AxialLaserColumn span, short brightness) {
    }

    private record Visible(AxialLaserColumn span, short brightness, FoldedLaserBatch batch, @Nullable FoldedLaserMesh mesh, @Nullable ImpactSite impact) {
        private void release(BlockPos pos) {
            batch.close();
            if (impact != null) {
                ImpactSparks.removeAxial(pos, impact);
            }
        }
    }

    private record Prepared(long column, Visible visible, @Nullable Packed packed) implements AutoCloseable {
        @Override
        public void close() {
            if (packed != null) {
                packed.close();
            }
        }
    }
}
