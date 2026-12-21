package net.ty.createcraftedbeginning.content.end.endwarpgate;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class EndWarpGateFrameBlock extends Block implements IWrenchable {
    public static final BooleanProperty GENERATED = BooleanProperty.create("generated");

    public EndWarpGateFrameBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(GENERATED, false));
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(GENERATED);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!(level instanceof ServerLevel server) || oldState.is(this)) {
            return;
        }

        GateFrames.placed(server, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!(level instanceof ServerLevel server) || newState.is(this)) {
            return;
        }

        GateNetwork.removed(server, pos, true);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, BlockPos neighborPos, boolean movedByPiston) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }

        GateFrames.changed(server, pos);
    }
}
