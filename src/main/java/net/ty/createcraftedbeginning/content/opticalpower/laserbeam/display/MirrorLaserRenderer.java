package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap.Entry;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent.Unload;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.MirrorLaserColumn.Span;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID, value = Dist.CLIENT)
final class MirrorLaserRenderer {
    private static final Long2ObjectOpenHashMap<Map<BlockPos, List<BeamBrush>>> COLUMNS = new Long2ObjectOpenHashMap<>();
    private static @Nullable ClientLevel world;

    private MirrorLaserRenderer() {
    }

    static void receive(ClientLevel level, MirrorLaserPacket packet) {
        if (level != world) {
            COLUMNS.clear();
            world = level;
        }

        LensAndFoldedBeamDisplay.trackDirect(level, packet);
        long column = packet.column();
        BlockPos source = packet.source();
        List<Span> spans = packet.spans();
        if (!spans.isEmpty()) {
            Map<BlockPos, List<BeamBrush>> members = COLUMNS.computeIfAbsent(column, ignored -> new HashMap<>());
            List<BeamBrush> brushes = spans.stream().map(span -> BeamBrush.straight(span.start(), span.end(), span.transverse(), span.travel(), span.boundary(), span.reflected())).toList();
            members.put(source, brushes);
            return;
        }

        Map<BlockPos, List<BeamBrush>> members = COLUMNS.get(column);
        if (members == null) {
            return;
        }

        members.remove(source);
        if (!members.isEmpty()) {
            return;
        }

        COLUMNS.remove(column);
    }

    static void tint(ClientLevel level, BlockPos source, long column, short brightness) {
        if (level != world) {
            return;
        }

        Map<BlockPos, List<BeamBrush>> members = COLUMNS.get(column);
        if (members == null) {
            return;
        }

        List<BeamBrush> path = members.get(source);
        if (path == null) {
            return;
        }

        path.forEach(brush -> brush.brightness = brightness);
    }

    static void flow(long column, BeamFlow pass) {
        Map<BlockPos, List<BeamBrush>> members = COLUMNS.get(column);
        if (members == null) {
            return;
        }

        for (Map.Entry<BlockPos, List<BeamBrush>> entry : members.entrySet()) {
            BlockPos source = entry.getKey();
            if (LensAndFoldedBeamDisplay.projected(column, source)) {
                continue;
            }

            for (BeamBrush brush : entry.getValue()) {
                pass.draw(source, brush);
            }
        }
    }

    static void collect(ClientLevel level, BeamCoverage coverage) {
        if (level != world) {
            return;
        }

        for (Entry<Map<BlockPos, List<BeamBrush>>> columnEntry : COLUMNS.long2ObjectEntrySet()) {
            long column = columnEntry.getLongKey();
            for (Map.Entry<BlockPos, List<BeamBrush>> entry : columnEntry.getValue().entrySet()) {
                BlockPos source = entry.getKey();
                if (LensAndFoldedBeamDisplay.projected(column, source)) {
                    continue;
                }

                for (BeamBrush brush : entry.getValue()) {
                    coverage.brush(source, brush);
                }
            }
        }
    }

    @SubscribeEvent
    private static void onUnload(Unload event) {
        if (event.getLevel() != world) {
            return;
        }

        COLUMNS.clear();
        world = null;
    }
}
