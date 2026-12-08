package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.network.PacketDistributor;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.PortFace;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Reflection;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Transmission;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class StraightLaserDisplay {
    private static final double PORT_PARALLEL_EPSILON_SQUARED = 1.0E-12;

    private final Map<BlockPos, Short> brightnessBySource = new HashMap<>();
    private final Map<BlockPos, Short> retint = new HashMap<>();
    private final ImpactDisplay impacts = new ImpactDisplay();
    private final Map<BlockPos, @Nullable StraightLaserBeam> pending = new HashMap<>();
    private final Map<BlockPos, Map<Long, ? extends LaserColumnSpan>> bySource = new HashMap<>();
    private final Long2ObjectOpenHashMap<Map<BlockPos, LaserColumnSpan>> byColumn = new Long2ObjectOpenHashMap<>();

    private static void broadcast(ServerLevel level, long column, BlockPos source, LaserColumnSpan span, boolean remove) {
        PacketDistributor.sendToPlayersTrackingChunk(level, new ChunkPos(column), span.packet(level, column, source, remove));
    }

    private static void sendBrightness(ServerLevel level, long column, BlockPos source, short brightness) {
        PacketDistributor.sendToPlayersTrackingChunk(level, new ChunkPos(column), new BeamBrightnessPacket(level.dimension().location(), source, column, brightness));
    }

    private static boolean folded(ServerLevel level, StraightLaserHit hit) {
        for (Reflection reflection = hit.reflection(); reflection != null; reflection = hit.reflection()) {
            if (hit.reason() == Stop.BLOCK || reflection.fold() != null) {
                return true;
            }

            hit = reflection.end();
        }
        return hit.port() != null && (hit.reason() == Stop.BLOCK || hit.mountedPort() != null) || BlockFaceEnd.ordinary(level, hit);
    }

    public void change(@Nullable StraightLaserBeam previous, @Nullable StraightLaserBeam next) {
        BlockPos previousSource = previous == null ? null : previous.emitter();
        if (next == null) {
            if (previousSource != null) {
                queueRemoval(previousSource);
            }
            return;
        }

        BlockPos source = next.emitter();
        boolean sameSource = source.equals(previousSource);
        if (previousSource != null && !sameSource) {
            queueRemoval(previousSource);
        }

        double flux = next.fluxLm();
        if (previous == null || !sameSource || previous.fluxLm() != flux) {
            queueBrightness(source, BeamBrightnessPacket.of(flux));
        }
        if (previous != null && sameSource && previous.facing() == next.facing() && previous.range() == next.range() && Objects.equals(previous.mounted(), next.mounted()) && previous.hit().equals(next.hit())) {
            return;
        }

        pending.put(source, next);
    }

    public void flush(ServerLevel level) {
        if (pending.isEmpty() && retint.isEmpty()) {
            return;
        }

        for (Entry<BlockPos, @Nullable StraightLaserBeam> change : pending.entrySet()) {
            BlockPos source = change.getKey();
            StraightLaserBeam beam = change.getValue();
            impacts.change(level, source, beam == null ? null : ImpactSite.of(beam), brightnessBySource.getOrDefault(source, BeamBrightnessPacket.FULL));
            Map<Long, ? extends LaserColumnSpan> old = bySource.getOrDefault(source, Map.of());
            Map<Long, ? extends LaserColumnSpan> next = Map.of();
            if (beam != null) {
                StraightLaserHit hit = beam.hit();
                Transmission lens = hit.transmission();
                PortFace port = hit.terminal().mountedPort();
                boolean obliquePort = port != null && port.normal().cross(beam.direction()).lengthSqr() > PORT_PARALLEL_EPSILON_SQUARED;
                boolean mounted = beam.mounted() != null;
                boolean reflected = hit.reflection() != null;
                if (!obliquePort && !mounted && lens != null && LensLaserColumn.supports(lens)) {
                    next = LensLaserColumn.split(beam, lens);
                }
                else if (obliquePort || lens != null || (reflected || mounted) && folded(level, hit)) {
                    next = FoldedLaserColumn.split(beam, ShipBeamBasis.of(level, beam), level);
                }
                else {
                    double pixels = hit.distance() * 16;
                    next = !mounted && !reflected && hit.port() == null && pixels == Math.rint(pixels) ? StraightLaserSpan.split(beam) : MirrorLaserColumn.split(beam);
                }
            }
            for (Entry<Long, ? extends LaserColumnSpan> entry : old.entrySet()) {
                long column = entry.getKey();
                LaserColumnSpan replacement = next.get(column);
                LaserColumnSpan previousSpan = entry.getValue();
                if (replacement != null && previousSpan.getClass() == replacement.getClass()) {
                    continue;
                }

                Map<BlockPos, LaserColumnSpan> members = byColumn.get(column);
                members.remove(source);
                if (members.isEmpty()) {
                    byColumn.remove(column);
                }
                broadcast(level, column, source, previousSpan, true);
            }
            if (next.isEmpty()) {
                bySource.remove(source);
                continue;
            }

            bySource.put(source, next);
            for (Entry<Long, ? extends LaserColumnSpan> entry : next.entrySet()) {
                long column = entry.getKey();
                LaserColumnSpan span = entry.getValue();
                if (span.equals(old.get(column))) {
                    continue;
                }

                byColumn.computeIfAbsent(column, ignored -> new HashMap<>()).put(source, span);
                broadcast(level, column, source, span, false);
                Short brightness = brightnessBySource.get(source);
                if (brightness == null || retint.containsKey(source)) {
                    continue;
                }

                sendBrightness(level, column, source, brightness);
            }
        }
        pending.clear();
        for (Entry<BlockPos, Short> entry : retint.entrySet()) {
            BlockPos source = entry.getKey();
            short brightness = entry.getValue();
            if (brightness == BeamBrightnessPacket.FULL) {
                brightnessBySource.remove(source);
            }
            else {
                brightnessBySource.put(source, brightness);
            }
            Map<Long, ? extends LaserColumnSpan> spans = bySource.getOrDefault(source, Map.of());
            ImpactSite site = impacts.site(source);
            if (site != null) {
                long column = site.column();
                if (!spans.containsKey(column)) {
                    PacketDistributor.sendToPlayersTrackingChunk(level, new ChunkPos(column), new ImpactPacket(level.dimension().location(), source, column, null, brightness));
                }
            }
            for (long column : spans.keySet()) {
                sendBrightness(level, column, source, brightness);
            }
        }
        retint.clear();
    }

    public void tracking(ServerPlayer player, ServerLevel level, long column, boolean leaving) {
        impacts.tracking(player, level, column, leaving, brightnessBySource);
        Map<BlockPos, LaserColumnSpan> members = byColumn.get(column);
        if (members == null) {
            return;
        }

        for (Entry<BlockPos, LaserColumnSpan> member : members.entrySet()) {
            BlockPos source = member.getKey();
            PacketDistributor.sendToPlayer(player, member.getValue().packet(level, column, source, leaving));
            Short brightness = brightnessBySource.get(source);
            if (leaving || brightness == null) {
                continue;
            }

            PacketDistributor.sendToPlayer(player, new BeamBrightnessPacket(level.dimension().location(), source, column, brightness));
        }
    }

    private void queueBrightness(BlockPos source, short brightness) {
        if (brightness == brightnessBySource.getOrDefault(source, BeamBrightnessPacket.FULL)) {
            retint.remove(source);
            return;
        }

        retint.put(source, brightness);
    }

    private void queueRemoval(BlockPos source) {
        pending.put(source, null);
        queueBrightness(source, BeamBrightnessPacket.FULL);
    }
}
