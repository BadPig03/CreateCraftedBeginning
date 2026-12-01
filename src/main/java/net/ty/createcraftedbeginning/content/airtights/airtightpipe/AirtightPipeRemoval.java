package net.ty.createcraftedbeginning.content.airtights.airtightpipe;

import com.simibubi.create.content.decoration.bracket.BracketedBlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.foundation.block.WrenchRemoval;
import net.ty.createcraftedbeginning.gas.behaviour.GasTransportBehaviour;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AirtightPipeRemoval {
    private AirtightPipeRemoval() {
    }

    static void releaseContents(Level level, BlockPos pos) {
        if (!level.isClientSide) {
            GasTransportBehaviour transport = BlockEntityBehaviour.get(level, pos, GasTransportBehaviour.TYPE);
            if (transport != null) {
                WrenchRemoval.afterBlockRemoval(level, pos, transport::finalizePendingTransfersBeforeBlockRemoval);
            }
        }

        BracketedBlockEntityBehaviour bracket = BlockEntityBehaviour.get(level, pos, BracketedBlockEntityBehaviour.TYPE);
        if (bracket == null || !bracket.isBracketPresent()) {
            return;
        }

        BlockPos removedPos = pos.immutable();
        WrenchRemoval.afterBlockRemoval(level, removedPos, () -> {
            BlockState removed = bracket.removeBracket(true);
            if (removed == null) {
                return;
            }

            Block.popResource(level, removedPos, new ItemStack(removed.getBlock()));
        });
    }
}
