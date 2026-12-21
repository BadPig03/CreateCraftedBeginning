package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.ChunkEvent.Load;
import net.neoforged.neoforge.event.level.ChunkTicketLevelUpdatedEvent;
import net.neoforged.neoforge.event.level.ChunkWatchEvent.Sent;
import net.neoforged.neoforge.event.level.ChunkWatchEvent.UnWatch;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent.Unload;
import net.neoforged.neoforge.event.tick.LevelTickEvent.Post;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.ShutterMotion.Target;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Leg;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.LaserReceiptPacket;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.StraightLaserDisplay;
import net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber.PhotothermalInputs;
import net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber.PhotothermalInputs.Light;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID)
@Internal
public final class StraightLaserRuntime {
    private static final Map<ServerLevel, StraightLaserRuntime> LEVELS = new IdentityHashMap<>();

    private @Nullable ShutterMotion shutters;
    private @Nullable List<Target> publishingTargets;
    private final Set<LaserBeamTracker> supplied = new HashSet<>();
    final CageLaserInputs cages = new CageLaserInputs();
    final CrystalInputs crystals = new CrystalInputs();
    final PhotothermalInputs receivers = new PhotothermalInputs();
    final StraightLaserDisplay display = new StraightLaserDisplay();
    private final Long2ObjectOpenHashMap<Set<LaserBeamTracker>> byColumn = new Long2ObjectOpenHashMap<>();
    private final List<LaserBeamTracker> entitySamples = new ArrayList<>();
    private Set<LaserBeamTracker> pending = new HashSet<>();
    private Set<LaserBeamTracker> processing = new HashSet<>();

    private StraightLaserRuntime() {
    }

    public static void received(ServerPlayer player, LaserReceiptPacket receipt) {
        StraightLaserRuntime runtime = LEVELS.get(player.serverLevel());
        if (runtime != null) {
            runtime.display.received(player, receipt);
        }
    }

    public static void bodyBlockChanged(ServerLevel level, BlockPos pos) {
        StraightLaserRuntime runtime = LEVELS.get(level);
        if (runtime == null) {
            return;
        }

        ShutterMotion shutters = runtime.shutters;
        if (shutters == null) {
            return;
        }

        shutters.blockChanged(level, pos, runtime::shutterChanged);
    }

    public static Light lightAt(ServerLevel level, BlockPos pos) {
        StraightLaserRuntime runtime = LEVELS.get(level);
        if (runtime == null) {
            return Light.DARK;
        }

        return runtime.receivers.at(pos);
    }

    public static void emitterRemoved(ServerLevel level, BlockPos pos) {
        StraightLaserRuntime runtime = LEVELS.get(level);
        if (runtime == null) {
            return;
        }

        runtime.receivers.removeEmitter(pos);
        runtime.crystals.removeEmitter(pos);
    }

    public static CrystalLight crystalLightAt(ServerLevel level, BlockPos pos) {
        StraightLaserRuntime runtime = LEVELS.get(level);
        if (runtime == null) {
            return CrystalLight.DARK;
        }

        return runtime.crystals.at(pos);
    }

    public static List<StraightLaserBeam> hitting(ServerLevel level, BlockPos pos) {
        StraightLaserRuntime runtime = LEVELS.get(level);
        if (runtime == null) {
            return List.of();
        }

        List<StraightLaserBeam> beams = new ArrayList<>();
        Vec3 center = Vec3.atCenterOf(pos);
        for (LaserBeamTracker source : runtime.supplied) {
            StraightLaserBeam beam = source.current();
            if (beam == null) {
                continue;
            }

            StraightLaserHit hit = beam.hit();
            if (hit.receivers().stream().anyMatch(receiver -> receiver.reason() == Stop.BLOCK && pos.equals(receiver.obstacle()))) {
                beams.add(beam);
                continue;
            }

            if (beam.start().distanceToSqr(center) > Mth.square(beam.range() + 1)) {
                continue;
            }

            while (hit != null) {
                if (hit.reason() == Stop.BLOCK && pos.equals(hit.obstacle())) {
                    beams.add(beam);
                    break;
                }

                Leg leg = hit.outgoing();
                hit = leg == null ? null : leg.end();
            }
        }
        return beams;
    }

    static StraightLaserRuntime in(ServerLevel level) {
        return LEVELS.computeIfAbsent(level, ignored -> new StraightLaserRuntime());
    }

    static List<Target> mountedTargets(ServerLevel level) {
        StraightLaserRuntime runtime = LEVELS.get(level);
        if (runtime == null || runtime.publishingTargets == null) {
            return ShutterMotion.capture(level);
        }

        return runtime.publishingTargets;
    }

    @SubscribeEvent
    private static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level) {
            in(level);
        }
    }

    @SubscribeEvent
    private static void onChunkLoad(Load event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }

        columnChanged(level, event.getChunk().getPos().toLong());
    }

    @SubscribeEvent
    private static void onChunkUnload(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }

        columnChanged(level, event.getChunk().getPos().toLong());
    }

    @SubscribeEvent
    private static void onTicketChange(ChunkTicketLevelUpdatedEvent event) {
        int full = ChunkLevel.byStatus(ChunkStatus.FULL);
        boolean wasFull = event.getOldTicketLevel() <= full;
        boolean isFull = event.getNewTicketLevel() <= full;
        if (wasFull == isFull) {
            return;
        }

        columnChanged(event.getLevel(), event.getChunkPos());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    private static void onTick(Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }

        StraightLaserRuntime runtime = LEVELS.get(level);
        if (runtime == null) {
            return;
        }

        try {
            runtime.flush(level);
        }
        finally {
            runtime.publishingTargets = null;
        }
        runtime.cages.settle(level);
        runtime.receivers.publish();
        runtime.crystals.publish();
        runtime.display.flush(level);
    }

    @SubscribeEvent
    private static void onChunkSent(Sent event) {
        StraightLaserRuntime runtime = LEVELS.get(event.getLevel());
        if (runtime == null) {
            return;
        }

        runtime.display.tracking(event.getPlayer(), event.getPos().toLong(), false);
    }

    @SubscribeEvent
    private static void onChunkForgotten(UnWatch event) {
        StraightLaserRuntime runtime = LEVELS.get(event.getLevel());
        if (runtime == null) {
            return;
        }

        runtime.display.tracking(event.getPlayer(), event.getPos().toLong(), true);
    }

    @SubscribeEvent
    private static void onUnload(Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }

        StraightLaserRuntime runtime = LEVELS.remove(level);
        if (runtime == null) {
            return;
        }

        for (LaserBeamTracker beam : List.copyOf(runtime.supplied)) {
            beam.detach();
        }
    }

    private static void columnChanged(ServerLevel level, long key) {
        StraightLaserRuntime runtime = LEVELS.get(level);
        if (runtime == null) {
            return;
        }

        Set<LaserBeamTracker> affected = runtime.byColumn.get(key);
        if (affected == null) {
            return;
        }

        runtime.pending.addAll(affected);
    }

    void add(LaserBeamTracker beam) {
        supplied.add(beam);
        pending.add(beam);
    }

    void remove(LaserBeamTracker beam) {
        supplied.remove(beam);
        pending.remove(beam);
    }

    void enqueue(LaserBeamTracker beam) {
        pending.add(beam);
    }

    void watch(long key, LaserBeamTracker beam) {
        byColumn.computeIfAbsent(key, ignored -> new HashSet<>()).add(beam);
    }

    void unwatch(long key, LaserBeamTracker beam) {
        Set<LaserBeamTracker> watching = byColumn.get(key);
        watching.remove(beam);
        if (!watching.isEmpty()) {
            return;
        }

        byColumn.remove(key);
    }

    private void shutterChanged(AABB bounds, @Nullable ShipShutter ship) {
        AABB reach = bounds.inflate(StraightLaserQuery.OWNER_PADDING);
        int maxX = SectionPos.blockToSectionCoord(Mth.floor(reach.maxX));
        int minZ = SectionPos.blockToSectionCoord(Mth.floor(reach.minZ));
        int maxZ = SectionPos.blockToSectionCoord(Mth.floor(reach.maxZ));
        for (int x = SectionPos.blockToSectionCoord(Mth.floor(reach.minX)); x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                Set<LaserBeamTracker> watching = byColumn.get(ChunkPos.asLong(x, z));
                if (watching == null) {
                    continue;
                }

                for (LaserBeamTracker beam : watching) {
                    if (!beam.crosses(reach, ship)) {
                        continue;
                    }

                    beam.motionChanged();
                    pending.add(beam);
                }
            }
        }
    }

    private void flush(ServerLevel level) {
        long time = level.getGameTime();
        ShutterMotion active = null;
        for (LaserBeamTracker beam : supplied) {
            double flux = beam.fluxLm();
            if (active == null && flux > 0) {
                active = shutters == null ? new ShutterMotion() : shutters;
                publishingTargets = active.update(level, this::shutterChanged);
            }
            if (beam.needsRefresh(flux)) {
                pending.add(beam);
                continue;
            }

            if (flux <= 0 || !beam.samplesAt(time) || pending.contains(beam)) {
                continue;
            }

            entitySamples.add(beam);
        }
        shutters = active;
        if (active == null && pending.isEmpty()) {
            return;
        }

        Set<LaserBeamTracker> batch = pending;
        pending = processing;
        processing = batch;
        for (LaserBeamTracker beam : batch) {
            if (!supplied.contains(beam)) {
                continue;
            }

            beam.refresh(level);
        }
        batch.clear();
        for (LaserBeamTracker beam : entitySamples) {
            if (!supplied.contains(beam)) {
                continue;
            }

            beam.sampleEntities(level, true);
        }
        entitySamples.clear();
    }
}
