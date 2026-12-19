package net.ty.createcraftedbeginning.compat.sable;

import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.ticket.SubLevelTicketInfo;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.common.world.chunk.TicketHelper;
import net.neoforged.neoforge.event.level.LevelEvent.Unload;
import net.neoforged.neoforge.event.tick.LevelTickEvent.Post;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer.ChunkStabilizerBlockEntity;
import net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer.ChunkStabilizerTickets;
import net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork.LoadingNetworkSavedData;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.UUID;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID)
final class SableChunkStabilizerTickets {
    private static final TicketController CONTROLLER = new TicketController(CCBAPI.asResource("chunk_stabilizer_sable"), SableChunkStabilizerTickets::validateTickets);
    private static final Map<ServerLevel, Map<UUID, LongSet>> OWNERS = new HashMap<>();

    private SableChunkStabilizerTickets() {
    }

    @SuppressWarnings("UnstableApiUsage")
    static void refresh(ServerLevel level) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return;
        }

        boolean enabled = CCBConfig.server().opticalPower.chunkStabilizer.enableChunkLoading.get();
        LoadingNetworkSavedData data = LoadingNetworkSavedData.get(level);
        Map<UUID, LongSet> targets = new HashMap<>();
        Map<UUID, Long> contributions = new HashMap<>();
        for (Entry<UUID, SubLevelTicketInfo> entry : new ArrayList<>(container.getAllTickets().entrySet())) {
            UUID owner = entry.getKey();
            ServerSubLevel subLevel = SableChunkStabilizerAccess.subLevel(container, owner);
            if (subLevel == null) {
                continue;
            }

            for (BlockPos pos : SableChunkStabilizerAccess.loaders(entry.getValue())) {
                if (!enabled || SableCompanion.INSTANCE.getContaining(level, pos) != subLevel || !(level.getBlockEntity(pos) instanceof ChunkStabilizerBlockEntity loader)) {
                    SableChunkStabilizerAccess.setForced(container, subLevel, pos, false);
                    continue;
                }

                UUID networkNodeId = loader.networkNodeId();
                if (networkNodeId == null || !data.allowsPhysical(networkNodeId) || data.physicalNode(networkNodeId) != null && !SableLoadingNetworkControl.allowsClaim(level, networkNodeId)) {
                    SableChunkStabilizerAccess.setForced(container, subLevel, pos, false);
                    continue;
                }

                loader.refreshLoading();
                long chunk = new ChunkPos(SubLevelBridge.resolve(level, pos).blockPos()).toLong();
                targets.computeIfAbsent(owner, ignored -> new LongOpenHashSet()).add(chunk);
                contributions.put(networkNodeId, chunk);
            }
        }
        Map<UUID, LongSet> previous = OWNERS.getOrDefault(level, Map.of());
        for (Entry<UUID, LongSet> entry : previous.entrySet()) {
            LongSet next = targets.get(entry.getKey());
            for (long chunk : entry.getValue()) {
                if (next != null && next.contains(chunk)) {
                    continue;
                }

                CONTROLLER.forceChunk(level, entry.getKey(), ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false, true);
            }
        }
        for (Entry<UUID, LongSet> entry : targets.entrySet()) {
            LongSet old = previous.get(entry.getKey());
            for (long chunk : entry.getValue()) {
                if (old != null && old.contains(chunk)) {
                    continue;
                }

                CONTROLLER.forceChunk(level, entry.getKey(), ChunkPos.getX(chunk), ChunkPos.getZ(chunk), true, true);
            }
        }
        OWNERS.put(level, targets);
        ChunkStabilizerTickets.recordPhysical(level, contributions);
    }

    static void register() {
        SableChunkStabilizerAccess.initialize();
        ChunkStabilizerBlockEntity.setSubLevelTicker(SableChunkStabilizerTickets::claim);
        NeoForge.EVENT_BUS.addListener(SableChunkStabilizerTickets::onTick);
        NeoForge.EVENT_BUS.addListener(SableChunkStabilizerTickets::onUnload);
    }

    @SuppressWarnings("UnstableApiUsage")
    private static boolean claim(ChunkStabilizerBlockEntity loader) {
        if (!(loader.getLevel() instanceof ServerLevel level)) {
            return false;
        }

        BlockPos pos = loader.getBlockPos();
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null || !(SableCompanion.INSTANCE.getContaining(level, pos) instanceof ServerSubLevel subLevel)) {
            return false;
        }

        LoadingNetworkSavedData data = LoadingNetworkSavedData.get(level);
        UUID networkNodeId = loader.getOrCreateNetworkNodeId();
        if (!CCBConfig.server().opticalPower.chunkStabilizer.enableChunkLoading.get() || !data.allowsPhysical(networkNodeId) || data.isPlacing(GlobalPos.of(level.dimension(), pos)) || data.physicalNode(networkNodeId) != null && !SableLoadingNetworkControl.allowsClaim(level, networkNodeId)) {
            SableChunkStabilizerAccess.setForced(container, subLevel, pos, false);
            return false;
        }

        SubLevelTicketInfo info = container.getAllTickets().get(subLevel.getUniqueId());
        if (info == null || !SableChunkStabilizerAccess.loaders(info).contains(pos)) {
            SableChunkStabilizerAccess.setForced(container, subLevel, pos, true);
        }
        return data.physicalNode(networkNodeId) == null || level.isPositionEntityTicking(SubLevelBridge.resolve(level, pos).blockPos());
    }

    @SubscribeEvent
    private static void registerController(RegisterTicketControllersEvent event) {
        event.register(CONTROLLER);
    }

    private static void onTick(Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }

        refresh(level);
    }

    private static void onUnload(Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }

        OWNERS.remove(level);
    }

    private static void validateTickets(ServerLevel ignoredLevel, TicketHelper helper) {
        for (BlockPos owner : helper.getBlockTickets().keySet()) {
            helper.removeAllTickets(owner);
        }
        for (UUID owner : helper.getEntityTickets().keySet()) {
            helper.removeAllTickets(owner);
        }
    }
}
