package net.ty.createcraftedbeginning.content.airtights.airtightpipe;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent.Load;
import net.neoforged.neoforge.event.level.ChunkEvent.Unload;
import net.neoforged.neoforge.event.level.ChunkTicketLevelUpdatedEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent.Post;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.gas.network.segment.SegmentGasNetworkRuntime;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID)
public final class AirtightPipeEvents {
    private AirtightPipeEvents() {
    }

    @SubscribeEvent
    public static void onLevelLoad(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }

        SegmentGasNetworkRuntime.load(level);
    }

    @SubscribeEvent
    public static void onChunkLoad(Load event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }

        ChunkPos chunk = event.getChunk().getPos();
        AirtightPipeBoundaryShapes.enqueue(level, chunk);
        SegmentGasNetworkRuntime.chunkChanged(level, chunk.toLong());
    }

    @SubscribeEvent
    public static void onChunkUnload(Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }

        SegmentGasNetworkRuntime.chunkChanged(level, event.getChunk().getPos().toLong());
    }

    @SubscribeEvent
    public static void onChunkTicketLevelUpdated(ChunkTicketLevelUpdatedEvent event) {
        int accessible = ChunkLevel.byStatus(ChunkStatus.FULL);
        boolean wasAccessible = event.getOldTicketLevel() <= accessible;
        boolean isAccessible = event.getNewTicketLevel() <= accessible;
        if (wasAccessible == isAccessible) {
            return;
        }

        ServerLevel level = event.getLevel();
        long chunk = event.getChunkPos();
        if (isAccessible) {
            AirtightPipeBoundaryShapes.enqueue(level, new ChunkPos(chunk));
        }
        SegmentGasNetworkRuntime.chunkChanged(level, chunk);
    }

    @SubscribeEvent
    public static void onLevelTick(Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }

        AirtightPipeBoundaryShapes.refresh(level);
        SegmentGasNetworkRuntime.tick(level);
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }

        AirtightPipeBoundaryShapes.unload(level);
        SegmentGasNetworkRuntime.unload(level);
    }
}
