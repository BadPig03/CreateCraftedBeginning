package net.ty.createcraftedbeginning.gas.network;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@FunctionalInterface
public interface GasConnectable {
    static boolean hasFixedPort(BlockPos pos, BlockState state, Direction face) {
        return state.getBlock() instanceof GasConnectable component && !component.requiresLiveGasHandler() && component.canConnectOnFace(pos, state, face);
    }

    boolean canConnectOnFace(BlockPos currentPos, BlockState currentState, Direction localFace);

    default boolean canAttachAirtightHatch(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return canConnectOnFace(pos, state, face) && Block.canSupportCenter(level, pos, face);
    }

    default boolean requiresLiveGasHandler() {
        return false;
    }

    default boolean blocksAtmosphere(BlockPos pos, BlockState state, Direction face) {
        return false;
    }
}
