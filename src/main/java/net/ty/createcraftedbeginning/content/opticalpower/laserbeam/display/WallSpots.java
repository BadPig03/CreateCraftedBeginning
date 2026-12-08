package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent.Unload;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.LensAndFoldedBeamDisplay.DrawUnit;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID, value = Dist.CLIENT)
final class WallSpots {
    private static final Long2ObjectOpenHashMap<Column> COLUMNS = new Long2ObjectOpenHashMap<>();
    private static @Nullable ClientLevel world;

    private WallSpots() {
    }

    static void receive(ClientLevel level, ImpactPacket packet) {
        if (world != level) {
            clear();
            world = level;
        }

        long columnKey = packet.column();
        ImpactSite site = packet.site();
        if (site != null) {
            Column column = COLUMNS.computeIfAbsent(columnKey, ignored -> new Column(BlockPos.containing(site.point())));
            FoldedLaserMesh mesh = FoldedLaserMesh.wall(site);
            mesh.brightness = packet.brightness();
            column.members.put(packet.source(), List.of(mesh));
            column.batch.invalidate();
            return;
        }

        Column column = COLUMNS.get(columnKey);
        if (column == null || column.members.remove(packet.source()) == null) {
            return;
        }

        if (column.members.isEmpty()) {
            COLUMNS.remove(columnKey);
            column.batch.close();
            return;
        }

        column.batch.invalidate();
    }

    static void tint(ClientLevel level, BlockPos source, long columnKey, short brightness) {
        if (level != world) {
            return;
        }

        Column column = COLUMNS.get(columnKey);
        if (column == null) {
            return;
        }

        List<DrawUnit> spots = column.members.get(source);
        if (spots == null) {
            return;
        }

        DrawUnit spot = spots.getFirst();
        if (spot.brightness == brightness) {
            return;
        }

        spot.brightness = brightness;
        column.batch.invalidate();
    }

    static void collect(ClientLevel level, BeamCoverage coverage) {
        if (level != world) {
            return;
        }

        for (Column column : COLUMNS.values()) {
            FoldedLaserBatch batch = column.batch;
            batch.prepare(column.members);
            batch.collectWalls(coverage);
        }
    }

    private static void clear() {
        COLUMNS.values().forEach(column -> column.batch.close());
        COLUMNS.clear();
    }

    @SubscribeEvent
    private static void unload(Unload event) {
        if (event.getLevel() != world) {
            return;
        }

        clear();
        world = null;
    }

    private static final class Column {
        private final Map<BlockPos, List<DrawUnit>> members = new HashMap<>();
        private final FoldedLaserBatch batch;

        private Column(BlockPos anchor) {
            batch = new FoldedLaserBatch(anchor, BeamInk.WALL.format());
        }
    }
}
