package net.ty.createcraftedbeginning.compat.sable;

import dev.ryanhcode.sable.util.LevelAccelerator;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.ApiStatus.Internal;

import javax.annotation.ParametersAreNonnullByDefault;

@Internal
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class LoadedVoxelView extends LevelAccelerator {
    private final ServerLevel level;

    public LoadedVoxelView(ServerLevel level) {
        super(level);
        this.level = level;
    }

    public static boolean atBorder(BlockPos pos) {
        int x = pos.getX() & 15;
        int z = pos.getZ() & 15;
        return x == 0 || x == 15 || z == 0 || z == 15;
    }

    @Override
    public BlockState getBlockState(BlockPos pos) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        return chunk == null ? Blocks.AIR.defaultBlockState() : getBlockState(chunk, pos);
    }
}
