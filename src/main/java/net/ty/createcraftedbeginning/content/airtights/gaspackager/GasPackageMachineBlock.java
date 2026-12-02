package net.ty.createcraftedbeginning.content.airtights.gaspackager;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.inventory.CapManipulationBehaviourBase;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.ty.createcraftedbeginning.foundation.block.WrenchRemoval;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public interface GasPackageMachineBlock extends IWrenchable {
    static void removeOrRotate(BlockState state, Level level, BlockPos pos, BlockState next) {
        if (state.is(next.getBlock())) {
            if (state.getValue(BlockStateProperties.FACING) != next.getValue(BlockStateProperties.FACING) && level.getBlockEntity(pos) instanceof PackagerBlockEntity machine) {
                for (BlockEntityBehaviour behaviour : machine.getAllBehaviours()) {
                    if (behaviour instanceof CapManipulationBehaviourBase<?, ?> port) {
                        port.onNeighborChanged(port.getTarget().getConnectedPos());
                    }
                }
                if (machine instanceof GasPackagerBlockEntity packager) {
                    packager.markGasInventoryChanged();
                }
            }
            return;
        }

        if (level.getBlockEntity(pos) instanceof PackagerBlockEntity machine) {
            WrenchRemoval.afterBlockRemoval(level, pos, machine::destroy);
        }
        level.removeBlockEntity(pos);
    }

    @Override
    default InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        return WrenchRemoval.pickUp(context, state);
    }
}
