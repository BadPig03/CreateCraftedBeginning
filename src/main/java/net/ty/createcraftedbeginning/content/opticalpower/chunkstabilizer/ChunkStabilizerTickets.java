package net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer;

import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.common.world.chunk.TicketHelper;
import net.neoforged.neoforge.common.world.chunk.TicketSet;
import net.neoforged.neoforge.event.level.LevelEvent.Unload;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork.LoadingNetworkMoving;
import net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork.LoadingNetworkSavedData;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import org.jetbrains.annotations.ApiStatus.Internal;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map.Entry;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID)
@Internal
public final class ChunkStabilizerTickets {
    private static final TicketController CONTROLLER = new TicketController(CCBAPI.asResource("chunk_stabilizer"), ChunkStabilizerTickets::validateTickets);
    private static final Map<ServerLevel, Set<BlockPos>> FIXED = new HashMap<>();
    private static final Map<ServerLevel, Map<UUID, Long>> PHYSICAL = new HashMap<>();

    private ChunkStabilizerTickets() {
    }

    public static boolean holdsFixed(ServerLevel level, BlockPos owner) {
        return FIXED.getOrDefault(level, Set.of()).contains(owner);
    }

    public static void recordPhysical(ServerLevel level, Map<UUID, Long> chunks) {
        PHYSICAL.put(level, Map.copyOf(chunks));
    }

    public static void collectPhysical(ServerLevel level, UUID member, LongSet chunks) {
        Long chunk = PHYSICAL.getOrDefault(level, Map.of()).get(member);
        if (chunk == null) {
            return;
        }

        chunks.add(chunk.longValue());
    }

    static void setForced(ServerLevel level, BlockPos owner, boolean forced) {
        ChunkPos chunk = new ChunkPos(owner);
        CONTROLLER.forceChunk(level, owner, chunk.x, chunk.z, forced, true);
        Set<BlockPos> owners = FIXED.computeIfAbsent(level, ignored -> new HashSet<>());
        if (!forced) {
            owners.remove(owner);
            return;
        }

        owners.add(owner.immutable());
    }

    static void setForced(ServerLevel level, UUID owner, long chunk, boolean forced) {
        CONTROLLER.forceChunk(level, owner, ChunkPos.getX(chunk), ChunkPos.getZ(chunk), forced, true);
    }

    @SubscribeEvent
    private static void onUnload(Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }

        FIXED.remove(level);
        PHYSICAL.remove(level);
    }

    @SubscribeEvent
    private static void register(RegisterTicketControllersEvent event) {
        event.register(CONTROLLER);
    }

    private static void validateTickets(ServerLevel level, TicketHelper helper) {
        boolean enabled = CCBConfig.server().opticalPower.chunkStabilizer.enableChunkLoading.get();
        for (Entry<BlockPos, TicketSet> entry : helper.getBlockTickets().entrySet()) {
            BlockPos owner = entry.getKey();
            if (!enabled || SubLevelBridge.resolve(level, owner).inSubLevel() || !(level.getBlockEntity(owner) instanceof ChunkStabilizerBlockEntity loader) || !loader.reconcileFixedLoading()) {
                helper.removeAllTickets(owner);
                continue;
            }

            TicketSet tickets = entry.getValue();
            long currentChunk = new ChunkPos(owner).toLong();
            for (long chunk : tickets.ticking()) {
                if (chunk == currentChunk) {
                    FIXED.computeIfAbsent(level, ignored -> new HashSet<>()).add(owner.immutable());
                    continue;
                }

                helper.removeTicket(owner, chunk, true);
            }
            for (long chunk : tickets.nonTicking()) {
                helper.removeTicket(owner, chunk, false);
            }
        }
        for (Entry<UUID, TicketSet> entry : helper.getEntityTickets().entrySet()) {
            UUID owner = entry.getKey();
            LoadingNetworkMoving moving = LoadingNetworkSavedData.get(level).moving();
            if (!enabled || moving.hasHost(owner) && !moving.demanded(owner)) {
                helper.removeAllTickets(owner);
                continue;
            }

            TicketSet tickets = entry.getValue();
            for (long chunk : tickets.nonTicking()) {
                helper.removeTicket(owner, chunk, false);
            }
            ChunkStabilizerMovingTickets.restore(level, owner, tickets.ticking());
        }
    }
}
