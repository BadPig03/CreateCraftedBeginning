package net.ty.createcraftedbeginning.content.airtights.airtightbasin;

import com.simibubi.create.content.processing.basin.BasinBlock;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.foundation.block.WrenchRemoval;
import net.ty.createcraftedbeginning.gas.network.GasConnectable;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirtightBasinBlock extends BasinBlock implements GasConnectable {
    public AirtightBasinBlock(Properties properties) {
        super(properties);
    }

    @Override
    public boolean canConnectOnFace(BlockPos currentPos, BlockState currentState, Direction localFace) {
        return localFace.getAxis().isHorizontal();
    }

    @Override
    public boolean canAttachAirtightHatch(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return canConnectOnFace(pos, state, face);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!(level instanceof ServerLevel server) || state.is(newState.getBlock()) || !(level.getBlockEntity(pos) instanceof AirtightBasinBlockEntity basin)) {
            super.onRemove(state, level, pos, newState, isMoving);
            return;
        }

        level.removeBlockEntity(pos);
        basin.settleRemoval(server, isMoving);
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        return WrenchRemoval.pickUp(context, state);
    }

    @Override
    public BlockEntityType<AirtightBasinBlockEntity> getBlockEntityType() {
        return CCBBlockEntities.AIRTIGHT_BASIN.get();
    }
}
