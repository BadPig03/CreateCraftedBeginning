package net.ty.createcraftedbeginning.content.airtights.airtightpipe;

import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AirtightPipeBoundaryShapes {
    private static final Predicate<BlockState> BARE_PIPE = state -> state.getBlock() instanceof AirtightPipeBlock && !state.getValue(AirtightPipeBlock.CASED);
    private static final Map<ServerLevel, Set<ChunkPos>> ACCESSIBLE = new IdentityHashMap<>();

    private AirtightPipeBoundaryShapes() {
    }

    static void enqueue(ServerLevel level, ChunkPos chunk) {
        ACCESSIBLE.computeIfAbsent(level, ignored -> new HashSet<>()).add(chunk);
    }

    static void unload(ServerLevel level) {
        ACCESSIBLE.remove(level);
    }

    static void refresh(ServerLevel level) {
        Set<ChunkPos> pending = ACCESSIBLE.remove(level);
        if (pending == null) {
            return;
        }

        Set<BlockPos> pipes = new HashSet<>();
        for (ChunkPos pos : pending) {
            LevelChunk chunk = findChunk(level, pos);
            if (chunk == null) {
                continue;
            }

            for (Direction face : Iterate.horizontalDirections) {
                ChunkPos neighborPos = new ChunkPos(pos.x + face.getStepX(), pos.z + face.getStepZ());
                if (face.getAxisDirection() == AxisDirection.NEGATIVE && pending.contains(neighborPos)) {
                    continue;
                }

                LevelChunk neighbor = findChunk(level, neighborPos);
                if (neighbor == null) {
                    continue;
                }

                collect(chunk, face, pipes);
                collect(neighbor, face.getOpposite(), pipes);
            }
        }

        for (BlockPos pos : pipes) {
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof AirtightPipeBlock pipe) || state.getValue(AirtightPipeBlock.CASED)) {
                continue;
            }

            pipe.tick(state, level, pos, level.random);
        }
    }

    private static @Nullable LevelChunk findChunk(ServerLevel level, ChunkPos chunk) {
        if (!level.isLoaded(new BlockPos(chunk.getMinBlockX(), level.getMinBuildHeight(), chunk.getMinBlockZ()))) {
            return null;
        }

        return level.getChunkSource().getChunkNow(chunk.x, chunk.z);
    }

    private static void collect(LevelChunk chunk, Direction face, Set<BlockPos> pipes) {
        LevelChunkSection[] sections = chunk.getSections();
        boolean eastWest = face.getAxis() == Axis.X;
        int edge = face.getAxisDirection() == AxisDirection.POSITIVE ? SectionPos.SECTION_MAX_INDEX : 0;
        ChunkPos pos = chunk.getPos();
        for (int index = 0; index < sections.length; index++) {
            LevelChunkSection section = sections[index];
            if (!section.maybeHas(BARE_PIPE)) {
                continue;
            }

            int minY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(index));
            for (int offset = 0; offset < SectionPos.SECTION_SIZE; offset++) {
                int x = eastWest ? edge : offset;
                int z = eastWest ? offset : edge;
                for (int y = 0; y < SectionPos.SECTION_SIZE; y++) {
                    if (!BARE_PIPE.test(section.getBlockState(x, y, z))) {
                        continue;
                    }

                    pipes.add(new BlockPos(pos.getMinBlockX() + x, minY + y, pos.getMinBlockZ() + z));
                }
            }
        }
    }
}
