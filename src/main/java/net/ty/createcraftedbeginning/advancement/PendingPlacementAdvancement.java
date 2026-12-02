package net.ty.createcraftedbeginning.advancement;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.UUID;
import java.util.function.BiConsumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class PendingPlacementAdvancement {
    private final BiConsumer<ServerLevel, ServerPlayer> onCommitted;
    private @Nullable UUID pendingPlacer;

    public PendingPlacementAdvancement(BiConsumer<ServerLevel, ServerPlayer> onCommitted) {
        this.onCommitted = onCommitted;
    }

    public void place(ServerLevel level, ServerPlayer player) {
        pendingPlacer = player.getUUID();
        if (level.captureBlockSnapshots) {
            return;
        }

        commit(level);
    }

    public void commit(ServerLevel level) {
        UUID placer = pendingPlacer;
        pendingPlacer = null;
        if (placer == null || !(level.getPlayerByUUID(placer) instanceof ServerPlayer player)) {
            return;
        }

        onCommitted.accept(level, player);
    }
}
