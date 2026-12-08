package net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer.management;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer.ChunkStabilizerLocation;
import net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer.ChunkStabilizerMovingTickets;
import net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer.ChunkStabilizerTickets;
import net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer.ChunkStabilizerTrainPositions;
import net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer.ChunkStabilizerTrainTickets;
import net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer.management.ChunkStabilizerSnapshot.Member;
import net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer.map.ChunkStabilizerMapOverlay;
import net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork.LoadingNetworkMoving;
import net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork.LoadingNetworkRuntime.Status;
import net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork.LoadingNetworkSavedData;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class ChunkStabilizerMapCoverage {
    private ChunkStabilizerMapCoverage() {
    }

    static ChunkStabilizerMapOverlay capture(ServerLevel level, List<Member> members, UUID selected, BlockPos center) {
        LoadingNetworkSavedData data = LoadingNetworkSavedData.get(level);
        Set<BlockPos> markers = new HashSet<>();
        LongSet chunks = new LongOpenHashSet();
        Set<UUID> trains = new HashSet<>();
        for (Member member : members) {
            if (!member.train() || selected.equals(member.identity())) {
                continue;
            }

            trains.add(member.identity());
        }
        Map<UUID, ChunkStabilizerLocation> trainPositions = trains.isEmpty() ? Map.of() : ChunkStabilizerTrainPositions.resolve(level.getServer(), trains);
        for (Member member : members) {
            UUID identity = member.identity();
            if (member.train()) {
                ChunkStabilizerTrainTickets.collect(level, identity, chunks);
            }
            else if (member.moving()) {
                LoadingNetworkMoving moving = data.moving();
                UUID host = moving.host(identity);
                if (host != null) {
                    ChunkStabilizerMovingTickets.collect(level, host, identity, chunks);
                    if (moving.allows(identity)) {
                        for (BlockPos pos : moving.recoverySupport(level, host)) {
                            chunks.add(new ChunkPos(pos).toLong());
                        }
                    }
                }
            }
            else if (member.physical()) {
                ChunkStabilizerTickets.collectPhysical(level, identity, chunks);
            }
            else {
                GlobalPos position = member.position();
                if (member.status() == Status.ASSEMBLED || position.dimension() != level.dimension()) {
                    continue;
                }

                BlockPos pos = position.pos();
                if (ChunkStabilizerTickets.holdsFixed(level, pos) || data.runtime().holdsRecovery(position, identity)) {
                    chunks.add(new ChunkPos(pos).toLong());
                }
                if (!selected.equals(identity)) {
                    markers.add(new BlockPos(pos.getX(), 0, pos.getZ()));
                }
                continue;
            }

            if (selected.equals(identity)) {
                continue;
            }

            ChunkStabilizerLocation location = member.train() ? trainPositions.get(identity) : ChunkStabilizerMapTarget.resolve(level.getServer(), member);
            if (location == null || location.dimension() != level.dimension()) {
                continue;
            }

            BlockPos pos = location.blockPosition().pos();
            markers.add(new BlockPos(pos.getX(), 0, pos.getZ()));
        }
        return ChunkStabilizerMapOverlay.within(center, markers, chunks);
    }
}
