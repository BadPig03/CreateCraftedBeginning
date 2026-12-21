package net.ty.createcraftedbeginning.content.end.endwarpgate;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GateNetwork {
    private GateNetwork() {
    }

    static @Nullable Gate active(ServerLevel level, BlockPos pos) {
        GateStore store = GateStore.get(level);
        for (Gate gate : store.in(level, new ChunkPos(pos))) {
            if (store.partner(gate) != null && (gate.contains(pos) || gate.isFrame(pos))) {
                return gate;
            }
        }
        return null;
    }

    static @Nullable Gate partner(ServerLevel level, Gate gate) {
        return GateStore.get(level).partner(gate);
    }

    static boolean validate(ServerLevel level, Gate gate) {
        BlockState face = CCBBlocks.END_WARP_GATE.getDefaultState().setValue(EndWarpGateBlock.AXIS, gate.axis());
        return level.dimension() == gate.dimension() && GateFrames.intact(level, gate) && gate.checkOpening(pos -> level.getBlockState(pos) == face);
    }

    static GateResult activate(ServerLevel level, BlockHitResult hit, ServerPlayer player) {
        if (!GateFrames.supported(level)) {
            return GateResult.UNAVAILABLE;
        }

        BlockPos pos = hit.getBlockPos();
        try {
            GateStore store = GateStore.get(level);
            for (Gate gate : store.in(level, new ChunkPos(pos))) {
                if (!gate.contains(pos) || store.partner(gate) != null || !GateFrames.intact(level, gate) || !GateFrames.clear(level, gate)) {
                    continue;
                }

                if (!player.mayBuild() || !level.mayInteract(player, pos)) {
                    return GateResult.DENIED;
                }

                return connect(level, gate, player, hit.getLocation());
            }
        }
        catch (RuntimeException exception) {
            CCBAPI.LOGGER.error("Failed to activate the End Warp Gate at {} in {}.", pos, level.dimension().location(), exception);
            return GateResult.FAILED;
        }
        return GateResult.INVALID;
    }

    static GateResult open(ServerLevel source, Gate from, ServerLevel target, Gate to, @Nullable GateSite site, ServerPlayer player, Vec3 hit) {
        GateStore store = GateStore.get(source);
        if (store.partner(from) != null || store.partner(to) != null || !GateFrames.intact(source, from) || !GateFrames.clear(source, from)) {
            return GateResult.INVALID;
        }

        try (GateConstruction entrance = new GateConstruction(source, from); GateConstruction exit = new GateConstruction(target, to)) {
            if (site != null) {
                exit.buildFrame(site);
            }

            if (!entrance.permitted(player) || !exit.permitted(player)) {
                return GateResult.DENIED;
            }

            GateResult first = entrance.apply(player);
            if (first != GateResult.SUCCESS) {
                return first;
            }

            GateResult second = exit.apply(player);
            if (second != GateResult.SUCCESS) {
                return second;
            }

            if (!entrance.complete() || !exit.complete()) {
                return GateResult.FAILED;
            }

            store.bind(from, to);
            entrance.commit();
            exit.commit();
        }

        try {
            EndWarpGateOpening.play(source, from.origin(), from.width(), from.height(), hit);
            EndWarpGateOpening.play(target, to.origin(), to.width(), to.height(), from.mapTo(to, hit));
        }
        catch (RuntimeException exception) {
            CCBAPI.LOGGER.warn("Failed to play the opening animation for the End Warp Gate at {} in {}.", from.origin(), source.dimension().location(), exception);
        }
        return GateResult.SUCCESS;
    }

    static void removed(ServerLevel level, BlockPos pos, boolean frame) {
        if (!GateFrames.supported(level)) {
            return;
        }

        GateStore store = GateStore.get(level);
        for (Gate gate : Set.copyOf(store.in(level, new ChunkPos(pos)))) {
            if (!(frame && gate.isFrame(pos) || !frame && gate.contains(pos))) {
                continue;
            }

            if (frame) {
                GateFrames.broken(level, gate);
            }

            Gate other = store.partner(gate);
            if (other == null) {
                continue;
            }

            close(level, gate, other);
        }
    }

    static void close(ServerLevel level, Gate gate, Gate other) {
        boolean connected = GateTracks.disconnect(level, gate, other);
        GateStore.get(level).unbind(gate, other);
        boolean removed = GateFrames.refresh(level, gate);
        ServerLevel target = level.getServer().getLevel(other.dimension());
        if (target != null && connected) {
            other.chunks().forEach(chunk -> target.getChunk(chunk.x, chunk.z));
        }

        if (target != null && GateFrames.refresh(target, other)) {
            EndWarpGateClosingPacket.send(target, other);
        }

        if (!removed) {
            return;
        }

        EndWarpGateClosingPacket.send(level, gate);
    }

    private static GateResult connect(ServerLevel level, Gate gate, ServerPlayer player, Vec3 hit) {
        ServerLevel target = level.getServer().overworld();
        if (level.dimension() == Level.OVERWORLD) {
            target = level.getServer().getLevel(Level.END);
        }

        if (target == null || !level.getServer().isLevelEnabled(target)) {
            return GateResult.UNAVAILABLE;
        }

        GateStore.get(target).updates(target).flush(target);
        GateMatch match = GateMatch.find(target, gate);
        if (match.conflict()) {
            return GateResult.CONFLICT;
        }

        if (match.gate() != null) {
            return open(level, gate, target, match.gate(), null, player, hit);
        }

        GateSite site = GateSite.find(target, gate);
        if (site == null) {
            return GateResult.NO_SPACE;
        }

        return open(level, gate, target, site.gate(), site, player, hit);
    }
}
