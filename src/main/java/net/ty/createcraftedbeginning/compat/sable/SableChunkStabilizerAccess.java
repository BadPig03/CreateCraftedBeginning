package net.ty.createcraftedbeginning.compat.sable;

import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.ticket.SubLevelLoadingTicket;
import dev.ryanhcode.sable.api.sublevel.ticket.SubLevelLoadingTicketType;
import dev.ryanhcode.sable.api.sublevel.ticket.SubLevelTicketInfo;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.holding.GlobalSavedSubLevelPointer;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.ty.createcraftedbeginning.api.CCBAPI;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class SableChunkStabilizerAccess {
    private static final SubLevelLoadingTicketType<BlockPos> RECOVERY_TYPE = SubLevelLoadingTicketType.create(CCBAPI.asResource("chunk_stabilizer_recovery"), BlockPos.CODEC);
    private static final SubLevelLoadingTicketType<BlockPos> LOADER_TYPE = SubLevelLoadingTicketType.create(CCBAPI.asResource("chunk_stabilizer"), BlockPos.CODEC);

    private SableChunkStabilizerAccess() {
    }

    @SuppressWarnings("EmptyMethod")
    static void initialize() {
    }

    static @Nullable ServerSubLevel subLevel(ServerSubLevelContainer container, UUID id) {
        return (ServerSubLevel) container.getSubLevel(id);
    }

    @SuppressWarnings("UnstableApiUsage")
    static List<BlockPos> loaders(SubLevelTicketInfo info) {
        return positions(info, LOADER_TYPE);
    }

    @SuppressWarnings("UnstableApiUsage")
    static List<BlockPos> recoveries(SubLevelTicketInfo info) {
        return positions(info, RECOVERY_TYPE);
    }

    static void recover(ServerSubLevelContainer container, UUID host, ChunkPos chunk) {
        GlobalSavedSubLevelPointer pointer = new GlobalSavedSubLevelPointer(chunk, (short) 0, (short) 0);
        container.getHoldingChunkMap().snatchAndLoad(pointer, host);
    }

    static void setForced(ServerSubLevelContainer container, ServerSubLevel host, BlockPos pos, boolean forced) {
        setTicket(container, host, LOADER_TYPE, pos, forced);
    }

    static void setRecovery(ServerSubLevelContainer container, ServerSubLevel host, BlockPos pos, boolean forced) {
        setTicket(container, host, RECOVERY_TYPE, pos, forced);
    }

    @SuppressWarnings("UnstableApiUsage")
    private static List<BlockPos> positions(SubLevelTicketInfo info, SubLevelLoadingTicketType<BlockPos> type) {
        List<BlockPos> positions = new ArrayList<>();
        for (SubLevelLoadingTicket<?> ticket : info.tickets()) {
            if (ticket.type() != type) {
                continue;
            }

            positions.add((BlockPos) ticket.key());
        }
        return positions;
    }

    private static void setTicket(ServerSubLevelContainer container, ServerSubLevel host, SubLevelLoadingTicketType<BlockPos> type, BlockPos pos, boolean forced) {
        if (!forced) {
            container.removeForceLoadTicket(host, type, pos);
            return;
        }

        container.addForceLoadTicket(host, type, pos);
    }
}
