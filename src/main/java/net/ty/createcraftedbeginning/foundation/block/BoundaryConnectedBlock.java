package net.ty.createcraftedbeginning.foundation.block;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public interface BoundaryConnectedBlock {
    default void refreshBoundaryConnection(ServerLevel level, BlockPos pos, BlockState state, Direction face, BlockPos neighborPos, BlockState neighbor) {
        BlockState updated = state.updateShape(face, neighbor, level, pos, neighborPos);
        if (updated == state) {
            return;
        }

        level.setBlock(pos, updated, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }
}
