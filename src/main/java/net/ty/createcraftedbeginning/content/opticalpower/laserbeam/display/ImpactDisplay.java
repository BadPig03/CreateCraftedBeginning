package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class ImpactDisplay {
    private final Map<BlockPos, ImpactSite> bySource = new HashMap<>();
    private final Long2ObjectOpenHashMap<Map<BlockPos, ImpactSite>> byColumn = new Long2ObjectOpenHashMap<>();

    void change(ServerLevel level, BlockPos source, @Nullable ImpactSite next, short brightness) {
        ImpactSite previous = bySource.get(source);
        if (next == null) {
            if (previous == null) {
                return;
            }

            removeFromColumn(level, source, previous.column());
            bySource.remove(source);
            return;
        }

        if (next.equals(previous)) {
            return;
        }

        long column = next.column();
        if (previous != null) {
            long previousColumn = previous.column();
            if (previousColumn != column) {
                removeFromColumn(level, source, previousColumn);
            }
        }
        bySource.put(source, next);
        byColumn.computeIfAbsent(column, ignored -> new HashMap<>()).put(source, next);
        PacketDistributor.sendToPlayersTrackingChunk(level, new ChunkPos(column), new ImpactPacket(level.dimension().location(), source, column, next, brightness));
    }

    @Nullable ImpactSite site(BlockPos source) {
        return bySource.get(source);
    }

    void tracking(ServerPlayer player, ServerLevel level, long column, boolean leaving, Map<BlockPos, Short> brightnessBySource) {
        Map<BlockPos, ImpactSite> members = byColumn.get(column);
        if (members == null) {
            return;
        }

        ResourceLocation dimension = level.dimension().location();
        if (leaving) {
            for (BlockPos source : members.keySet()) {
                PacketDistributor.sendToPlayer(player, new ImpactPacket(dimension, source, column, null, ImpactPacket.REMOVE));
            }
            return;
        }

        members.forEach((source, site) -> PacketDistributor.sendToPlayer(player, new ImpactPacket(dimension, source, column, site, brightnessBySource.getOrDefault(source, BeamBrightnessPacket.FULL))));
    }

    private void removeFromColumn(ServerLevel level, BlockPos source, long column) {
        Map<BlockPos, ImpactSite> members = byColumn.get(column);
        members.remove(source);
        if (members.isEmpty()) {
            byColumn.remove(column);
        }
        PacketDistributor.sendToPlayersTrackingChunk(level, new ChunkPos(column), new ImpactPacket(level.dimension().location(), source, column, null, ImpactPacket.REMOVE));
    }
}
