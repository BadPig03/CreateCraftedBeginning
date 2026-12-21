package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap.Entry;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent.Unload;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamSkin.Run;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.ShipBeamDisplay.Patch;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.ShipBeamDisplay.Source;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID, value = Dist.CLIENT)
final class LensAndFoldedBeamDisplay {
    private static final Long2ObjectOpenHashMap<Map<BlockPos, List<DrawUnit>>> COLUMNS = new Long2ObjectOpenHashMap<>();
    private static final Long2ObjectOpenHashMap<FoldedLaserBatch> BATCHES = new Long2ObjectOpenHashMap<>();
    private static final ShipBeamDisplay SHIPS = new ShipBeamDisplay();
    private static @Nullable ClientLevel world;

    private LensAndFoldedBeamDisplay() {
    }

    static void receive(ClientLevel level, LensLaserPacket packet) {
        BlockPos source = packet.source();
        Direction facing = packet.facing();
        long column = packet.column();
        Vec3 face = Vec3.atCenterOf(source).relative(facing, 0.5);
        List<DrawUnit> path = packet.spans().stream().<DrawUnit>map(span -> BeamBrush.lens(span, face, facing, column)).toList();
        replace(level, source, column, source, path);
    }

    static void receive(ClientLevel level, FoldedLaserPacket packet) {
        BlockPos source = packet.source();
        long column = packet.column();
        BlockPos anchor = packet.anchor();
        List<List<Vec3>> faces = packet.faces();
        List<Run> runs = packet.runs();
        List<DrawUnit> path = faces.isEmpty() ? List.of() : List.of(FoldedLaserMesh.of(anchor, faces, runs));
        replace(level, source, column, anchor, path);
        ShipBeamBasis basis = packet.basis();
        Patch local = null;
        if (basis != null) {
            Vec3 origin = basis.localVector(basis.start()).scale(-1);
            List<Run> localRuns = runs.stream().map(run -> new Run(run.count(), run.skin().transform(origin, basis::localVector), run.capIndex(), run.material())).toList();
            local = new Patch(basis.localFaces(faces), localRuns);
        }
        SHIPS.track(source, column, !path.isEmpty() && !anchor.equals(source), local);
    }

    static void trackDirect(ClientLevel level, MirrorLaserPacket packet) {
        boolean active = packet.mountedDirect() && !packet.spans().isEmpty();
        if (level != world && !active) {
            return;
        }

        useLevel(level);
        SHIPS.track(packet.source(), packet.column(), active, null);
    }

    static void tint(ClientLevel level, BlockPos source, long column, short brightness) {
        if (level != world) {
            return;
        }

        Source ship = SHIPS.sources.get(source);
        if (ship != null) {
            ship.tint(brightness);
        }
        Map<BlockPos, List<DrawUnit>> members = COLUMNS.get(column);
        List<DrawUnit> path = members == null ? null : members.get(source);
        if (path == null || path.getFirst().brightness == brightness) {
            return;
        }

        path.forEach(unit -> unit.brightness = brightness);
        if (!isFolded(path) || SHIPS.projected(column, source)) {
            return;
        }

        BATCHES.get(column).invalidate();
    }

    static boolean projected(long column, BlockPos source) {
        return SHIPS.projected(column, source);
    }

    static void projectedFlow(BeamFlow pass) {
        SHIPS.sources.forEach((owner, source) -> {
            FoldedLaserMesh mesh = source.mesh;
            if (mesh == null) {
                return;
            }

            pass.draw(owner, mesh);
        });
    }

    static void flow(long column, BeamFlow pass) {
        Map<BlockPos, List<DrawUnit>> members = COLUMNS.get(column);
        if (members == null) {
            return;
        }

        for (Map.Entry<BlockPos, List<DrawUnit>> entry : members.entrySet()) {
            BlockPos source = entry.getKey();
            if (SHIPS.projected(column, source)) {
                continue;
            }

            for (DrawUnit unit : entry.getValue()) {
                pass.draw(source, unit);
            }
        }
    }

    static void collect(ClientLevel level, float partialTick, BeamCoverage coverage) {
        AxialLaserDisplay.collect(level, coverage);
        if (level != world) {
            return;
        }

        SHIPS.update(level, partialTick, BATCHES);
        for (Source source : SHIPS.sources.values()) {
            FoldedLaserBatch batch = source.batch;
            if (batch == null) {
                continue;
            }

            batch.collect(coverage);
        }
        Iterator<Entry<FoldedLaserBatch>> iterator = BATCHES.long2ObjectEntrySet().fastIterator();
        while (iterator.hasNext()) {
            Entry<FoldedLaserBatch> entry = iterator.next();
            long column = entry.getLongKey();
            Map<BlockPos, List<DrawUnit>> members = COLUMNS.get(column);
            Map<BlockPos, List<DrawUnit>> visible = SHIPS.members(column, members);
            if (visible.isEmpty()) {
                continue;
            }

            FoldedLaserBatch batch = entry.getValue();
            batch.prepare(visible);
            if (batch.groups() == 0 && visible.size() == members.size()) {
                batch.close();
                iterator.remove();
                continue;
            }

            batch.collect(coverage);
        }
        for (Entry<Map<BlockPos, List<DrawUnit>>> entry : COLUMNS.long2ObjectEntrySet()) {
            long column = entry.getLongKey();
            FoldedLaserBatch batch = BATCHES.get(column);
            Map<BlockPos, List<DrawUnit>> members = entry.getValue();
            if (batch != null && batch.groups() == members.size()) {
                continue;
            }

            for (Map.Entry<BlockPos, List<DrawUnit>> path : SHIPS.members(column, members).entrySet()) {
                BlockPos source = path.getKey();
                for (DrawUnit unit : path.getValue()) {
                    if (!(unit instanceof BeamBrush brush)) {
                        continue;
                    }

                    coverage.brush(source, brush);
                }
            }
        }
    }

    private static void useLevel(ClientLevel level) {
        if (level == world) {
            return;
        }

        clear();
        world = level;
    }

    private static void replace(ClientLevel level, BlockPos source, long column, BlockPos anchor, List<DrawUnit> path) {
        useLevel(level);

        boolean projected = SHIPS.projected(column, source);
        if (!projected) {
            SHIPS.invalidate(column);
        }
        Map<BlockPos, List<DrawUnit>> members = COLUMNS.get(column);
        List<DrawUnit> previous;
        if (path.isEmpty()) {
            if (members == null) {
                return;
            }

            previous = members.remove(source);
            if (members.isEmpty()) {
                COLUMNS.remove(column);
                FoldedLaserBatch batch = BATCHES.remove(column);
                if (batch != null) {
                    batch.close();
                }
                return;
            }
        }
        else {
            if (members == null) {
                members = new HashMap<>();
                COLUMNS.put(column, members);
            }
            previous = members.put(source, path);
        }

        if (projected) {
            return;
        }

        if (isFolded(path)) {
            BATCHES.computeIfAbsent(column, ignored -> new FoldedLaserBatch(anchor)).invalidate();
            return;
        }

        if (!isFolded(previous)) {
            return;
        }

        BATCHES.get(column).invalidate();
    }

    private static boolean isFolded(@Nullable List<DrawUnit> path) {
        return path != null && !path.isEmpty() && path.getFirst() instanceof FoldedLaserMesh;
    }

    private static void clear() {
        SHIPS.clear();
        BATCHES.values().forEach(FoldedLaserBatch::close);
        BATCHES.clear();
        COLUMNS.clear();
    }

    @SubscribeEvent
    private static void onUnload(Unload event) {
        if (event.getLevel() != world) {
            return;
        }

        clear();
        world = null;
    }

    abstract static class DrawUnit {
        short brightness = BeamBrightness.FULL;

        abstract AABB bounds();

        abstract FlowTrack flow();
    }
}
