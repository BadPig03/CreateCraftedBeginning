package net.ty.createcraftedbeginning.content.end.endwarpgate;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent.Load;
import net.neoforged.neoforge.event.level.ExplosionEvent.Detonate;
import net.neoforged.neoforge.event.tick.LevelTickEvent.Post;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID)
final class GateFrames {
    static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private final Set<BlockPos> seeds = new LinkedHashSet<>();
    private final Set<Gate> dirty = new LinkedHashSet<>();

    static void placed(ServerLevel level, BlockPos pos) {
        if (!supported(level)) {
            return;
        }

        GateStore.get(level).updates(level).seeds.add(pos.immutable());
        changed(level, pos);
    }

    static void changed(ServerLevel level, BlockPos pos) {
        if (!supported(level)) {
            return;
        }

        GateStore store = GateStore.get(level);
        for (Gate gate : store.in(level, new ChunkPos(pos))) {
            if (!gate.contains(pos) && !gate.isFrame(pos)) {
                continue;
            }

            store.updates(level).dirty.add(gate);
        }
    }

    static void broken(ServerLevel level, Gate gate) {
        GateFrames updates = GateStore.get(level).updates(level);
        updates.dirty.add(gate);
        updates.seeds.add(gate.at(-1, -1));
        updates.seeds.add(gate.at(gate.width(), gate.height()));
    }

    static boolean supported(ServerLevel level) {
        return level.dimension() == Level.OVERWORLD || level.dimension() == Level.END;
    }

    static boolean intact(ServerLevel level, Gate gate) {
        return gate.checkRim(pos -> CCBBlocks.END_WARP_GATE_FRAME.has(level.getBlockState(pos)));
    }

    static boolean clear(ServerLevel level, Gate gate) {
        return gate.checkOpening(pos -> vacant(level.getBlockState(pos), gate.axis()));
    }

    static boolean refresh(ServerLevel level, Gate gate) {
        if (!gate.checkRim(level::isLoaded)) {
            return false;
        }

        GateStore store = GateStore.get(level);
        Gate other = store.partner(gate);
        if (other != null) {
            if (!GateNetwork.validate(level, gate)) {
                GateNetwork.close(level, gate, other);
            }
            return false;
        }

        if (store.overlaps(level, gate)) {
            return false;
        }

        boolean complete = gate.equals(rectangle(level, gate.at(-1, -1), gate.along()));
        if (complete) {
            store.add(gate);
        }
        else {
            store.remove(gate);
        }

        boolean blocked = complete && !gate.checkOpening(pos -> {
            BlockState state = level.getBlockState(pos);
            return vacant(state, gate.axis()) || face(state, gate.axis());
        });
        BlockState fill = Blocks.AIR.defaultBlockState();
        if (complete) {
            fill = CCBBlocks.INACTIVE_END_WARP_GATE.getDefaultState().setValue(InactiveEndWarpGateBlock.AXIS, gate.axis()).setValue(InactiveEndWarpGateBlock.BLOCKED, blocked);
        }

        boolean removedSurface = false;
        for (int u = 0; u < gate.width(); u++) {
            for (int v = 0; v < gate.height(); v++) {
                BlockPos pos = gate.at(u, v);
                BlockState state = level.getBlockState(pos);
                boolean active = face(state, gate.axis());
                if (state == fill || !active && !vacant(state, gate.axis()) || !complete && state.isAir()) {
                    continue;
                }

                if (!level.setBlock(pos, fill, FLAGS)) {
                    continue;
                }

                removedSurface |= active;
            }
        }
        return removedSurface;
    }

    private static boolean vacant(BlockState state, Axis axis) {
        return state.isAir() || CCBBlocks.INACTIVE_END_WARP_GATE.has(state) && state.getValue(InactiveEndWarpGateBlock.AXIS) == axis;
    }

    private static boolean face(BlockState state, Axis axis) {
        return CCBBlocks.END_WARP_GATE.has(state) && state.getValue(EndWarpGateBlock.AXIS) == axis;
    }

    private static boolean isProtected(BlockState state) {
        return CCBBlocks.END_WARP_GATE_FRAME.has(state) || CCBBlocks.END_WARP_GATE.has(state);
    }

    @SubscribeEvent
    private static void onDetonate(Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }

        event.getAffectedBlocks().removeIf(pos -> isProtected(level.getBlockState(pos)));
    }

    @SubscribeEvent
    private static void onLivingDestroyBlock(LivingDestroyBlockEvent event) {
        LivingEntity entity = event.getEntity();
        if (!(entity instanceof EnderDragon || entity instanceof WitherBoss) || !(entity.level() instanceof ServerLevel) || !isProtected(event.getState())) {
            return;
        }

        event.setCanceled(true);
    }

    @SubscribeEvent
    private static void onLoad(Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk) || !supported(level) || event.isNewChunk()) {
            return;
        }

        GateStore store = GateStore.get(level);
        GateFrames changes = store.updates(level);
        changes.dirty.addAll(store.in(level, chunk.getPos()));
        chunk.findBlocks(CCBBlocks.END_WARP_GATE_FRAME::has, (pos, state) -> changes.seeds.add(pos.immutable()));
    }

    @SubscribeEvent
    private static void onTick(Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !supported(level)) {
            return;
        }

        GateStore.get(level).updates(level).flush(level);
    }

    private static boolean frame(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos) && CCBBlocks.END_WARP_GATE_FRAME.has(level.getBlockState(pos));
    }

    private static void collect(ServerLevel level, BlockPos seed, Direction first, Direction second, Set<BlockPos> corners) {
        for (int u = 0; u <= Gate.MAX_SIZE + 1; u++) {
            BlockPos edge = seed.relative(first, u);
            if (!frame(level, edge)) {
                break;
            }

            for (int v = 0; v <= Gate.MAX_SIZE + 1; v++) {
                BlockPos corner = edge.relative(second, v);
                if (!frame(level, corner)) {
                    break;
                }

                corners.add(corner);
            }
        }
    }

    private static @Nullable Gate rectangle(ServerLevel level, BlockPos corner, Direction along) {
        BlockPos origin = corner.relative(along).above();
        for (int w = Gate.MIN_SIZE; w <= Gate.MAX_SIZE; w++) {
            BlockPos right = corner.relative(along, w + 1);
            if (!frame(level, right)) {
                break;
            }

            if (!frame(level, right.above())) {
                continue;
            }

            for (int h = Gate.MIN_SIZE; h <= Gate.MAX_SIZE; h++) {
                if (!frame(level, corner.above(h + 1))) {
                    break;
                }

                if (!frame(level, right.above(h + 1))) {
                    continue;
                }

                Gate gate = new Gate(level.dimension(), origin, along.getAxis(), w, h);
                if (!gate.checkRim(pos -> frame(level, pos))) {
                    continue;
                }

                int u = leadingInset(level, origin, along, w, Direction.UP, h);
                int v = leadingInset(level, origin, Direction.UP, h, along, w);
                if (u == 0 && v == 0) {
                    return gate;
                }

                return new Gate(level.dimension(), gate.at(u, v), gate.axis(), w - u, h - v);
            }
        }
        return null;
    }

    private static int leadingInset(ServerLevel level, BlockPos origin, Direction along, int size, Direction across, int span) {
        int limit = Math.min(Gate.MIN_SIZE, size - Gate.MIN_SIZE);
        for (int offset = limit - 1; offset >= 0; offset--) {
            BlockPos start = origin.relative(along, offset);
            int length = 0;
            while (length < span && frame(level, start.relative(across, length))) {
                length++;
            }

            if (length == span) {
                return offset + 1;
            }
        }
        return 0;
    }

    void flush(ServerLevel level) {
        if (!seeds.isEmpty()) {
            discover(level, Direction.EAST);
            discover(level, Direction.SOUTH);
            seeds.clear();
        }

        if (dirty.isEmpty()) {
            return;
        }

        Set<Gate> batch = new LinkedHashSet<>(dirty);
        dirty.clear();
        for (Gate gate : batch) {
            refresh(level, gate);
        }
    }

    private void discover(ServerLevel level, Direction along) {
        Set<BlockPos> corners = new HashSet<>();
        for (BlockPos seed : seeds) {
            collect(level, seed, along.getOpposite(), Direction.DOWN, corners);
            collect(level, seed, Direction.DOWN, along.getOpposite(), corners);
        }

        for (BlockPos corner : corners) {
            if (!frame(level, corner.relative(along)) || !frame(level, corner.above())) {
                continue;
            }

            Gate gate = rectangle(level, corner, along);
            if (gate == null) {
                continue;
            }

            dirty.add(gate);
        }
    }
}
