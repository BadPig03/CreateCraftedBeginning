package net.ty.createcraftedbeginning.content.end.endwarpgate;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.ty.createcraftedbeginning.registry.CCBBlocks;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GateConstruction implements AutoCloseable {
    private final ServerLevel level;
    private final Gate gate;
    private final Map<BlockPos, BlockState> plan = new LinkedHashMap<>();
    private final List<BlockSnapshot> changes = new ArrayList<>();

    GateConstruction(ServerLevel level, Gate gate) {
        this.level = level;
        this.gate = gate;
        BlockState face = CCBBlocks.END_WARP_GATE.getDefaultState().setValue(EndWarpGateBlock.AXIS, gate.axis());
        for (int u = 0; u < gate.width(); u++) {
            for (int v = 0; v < gate.height(); v++) {
                plan.put(gate.at(u, v), face);
            }
        }
    }

    @Override
    public void close() {
        IllegalStateException failure = null;
        for (BlockSnapshot snapshot : changes.reversed()) {
            try {
                if (snapshot.restore() || snapshot.getCurrentState() == snapshot.getState()) {
                    continue;
                }

                throw new IllegalStateException("Could not restore the block at " + snapshot.getPos() + '.');
            }
            catch (RuntimeException exception) {
                if (failure == null) {
                    failure = new IllegalStateException("Failed to restore the End Warp Gate at " + gate.origin() + " in " + gate.dimension().location() + '.', exception);
                    continue;
                }

                failure.addSuppressed(exception);
            }
        }

        if (failure != null) {
            throw failure;
        }
    }

    void buildFrame(GateSite site) {
        BlockState frame = CCBBlocks.END_WARP_GATE_FRAME.getDefaultState().setValue(EndWarpGateFrameBlock.GENERATED, true);
        for (int u = -1; u <= gate.width(); u++) {
            plan.put(gate.at(u, -1), frame);
            plan.put(gate.at(u, gate.height()), frame);
        }

        for (int v = 0; v < gate.height(); v++) {
            plan.put(gate.at(-1, v), frame);
            plan.put(gate.at(gate.width(), v), frame);
        }

        site.forEachStone(pos -> plan.put(pos, Blocks.END_STONE.defaultBlockState()));
    }

    boolean permitted(ServerPlayer player) {
        return gate.checkRim(pos -> level.mayInteract(player, pos)) && plan.keySet().stream().allMatch(pos -> level.mayInteract(player, pos));
    }

    GateResult apply(ServerPlayer player) {
        for (Entry<BlockPos, BlockState> block : plan.entrySet()) {
            BlockPos pos = block.getKey();
            BlockState old = level.getBlockState(pos);
            boolean opening = gate.contains(pos);
            if (!old.isAir() && !(opening && CCBBlocks.INACTIVE_END_WARP_GATE.has(old))) {
                return GateResult.FAILED;
            }

            BlockState state = block.getValue();
            if (!opening && !level.isUnobstructed(state, pos, CollisionContext.empty())) {
                return GateResult.NO_SPACE;
            }

            changes.add(BlockSnapshot.create(level.dimension(), level, pos, GateFrames.FLAGS));
            if (!level.setBlock(pos, state, GateFrames.FLAGS)) {
                return GateResult.FAILED;
            }
        }

        if (EventHooks.onMultiBlockPlace(player, List.copyOf(changes), Direction.UP)) {
            return GateResult.DENIED;
        }

        return GateResult.SUCCESS;
    }

    boolean complete() {
        return GateFrames.intact(level, gate) && plan.entrySet().stream().allMatch(block -> level.getBlockState(block.getKey()) == block.getValue());
    }

    void commit() {
        changes.clear();
    }
}
