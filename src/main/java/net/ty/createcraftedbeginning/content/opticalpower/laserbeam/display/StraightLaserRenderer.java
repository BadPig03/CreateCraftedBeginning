package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent.Unload;
import net.ty.createcraftedbeginning.api.CCBAPI;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.Map;

import static net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile.PIXELS_PER_BLOCK;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID, value = Dist.CLIENT)
final class StraightLaserRenderer {
    private static final Long2ObjectOpenHashMap<Map<BlockPos, BeamBrush>> COLUMNS = new Long2ObjectOpenHashMap<>();
    private static @Nullable ClientLevel world;

    private StraightLaserRenderer() {
    }

    static void receive(ClientLevel level, StraightLaserSpanPacket packet) {
        if (world != level) {
            COLUMNS.clear();
            world = level;
        }

        long column = packet.column();
        BlockPos source = packet.source();
        short endPixels = packet.end();
        if (endPixels == 0) {
            Map<BlockPos, BeamBrush> members = COLUMNS.get(column);
            if (members == null) {
                return;
            }

            members.remove(source);
            if (members.isEmpty()) {
                COLUMNS.remove(column);
            }
            return;
        }

        Direction facing = packet.facing();
        Vec3 face = Vec3.atCenterOf(source).relative(facing, 0.5);
        Vec3 across = facing.getAxis().isVertical() ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        double start = packet.start() / (double) PIXELS_PER_BLOCK;
        double end = endPixels / (double) PIXELS_PER_BLOCK;
        BeamBrush brush = BeamBrush.straight(face.relative(facing, start), face.relative(facing, end), across, start, packet.boundary());
        COLUMNS.computeIfAbsent(column, ignored -> new HashMap<>()).put(source, brush);
    }

    static void tint(ClientLevel level, BlockPos source, long column, short brightness) {
        if (level != world) {
            return;
        }

        Map<BlockPos, BeamBrush> members = COLUMNS.get(column);
        if (members == null) {
            return;
        }

        BeamBrush brush = members.get(source);
        if (brush == null) {
            return;
        }

        brush.brightness = brightness;
    }

    static void flow(long column, BeamFlow pass) {
        Map<BlockPos, BeamBrush> members = COLUMNS.get(column);
        if (members == null) {
            return;
        }

        members.forEach(pass::draw);
    }

    static void collect(ClientLevel level, BeamCoverage coverage) {
        if (level != world) {
            return;
        }

        for (Map<BlockPos, BeamBrush> members : COLUMNS.values()) {
            members.forEach(coverage::brush);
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
