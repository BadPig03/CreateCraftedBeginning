package net.ty.createcraftedbeginning.content.airtights.schematic;

import com.simibubi.create.foundation.block.ProperWaterloggedBlock;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.ty.createcraftedbeginning.foundation.transaction.ResourceTransaction;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.BooleanSupplier;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class SchematicShellPlacement {
    private SchematicShellPlacement() {
    }

    static boolean matches(BlockState actual, BlockState shell) {
        if (actual.hasProperty(BlockStateProperties.WATERLOGGED)) {
            actual = actual.setValue(BlockStateProperties.WATERLOGGED, false);
        }
        return actual == shell;
    }

    static boolean place(Level level, BlockPos center, BlockState state, SchematicMachine machine, BooleanSupplier placeCenter) {
        if (!AirtightSchematicPlacement.isAccessible(level, center)) {
            return false;
        }

        BlockState original = level.getBlockState(center);
        BlockEntity previous = level.getBlockEntity(center);
        ResourceTransaction shells = new ResourceTransaction();
        BlockPos conflict = machine.findRejectedShell(center, state, (pos, shell) -> {
            if (!AirtightSchematicPlacement.isAccessible(level, pos)) {
                return false;
            }

            BlockState actual = level.getBlockState(pos);
            if (matches(actual, shell)) {
                return true;
            }
            if (!actual.canBeReplaced()) {
                return false;
            }
            if (shell.hasProperty(BlockStateProperties.WATERLOGGED)) {
                shell = ProperWaterloggedBlock.withWater(level, shell, pos);
            }
            SchematicBlockWrite change = new SchematicBlockWrite(level, pos, shell, Block.UPDATE_ALL);
            shells.add(ResourceTransaction.participant(() -> true, () -> change, change::write, SchematicBlockWrite::restore));
            return true;
        });
        return conflict == null && shells.commit(() -> level.isLoaded(center) && level.getBlockState(center) == original && level.getBlockEntity(center) == previous && machine.hasCompleteSchematicStructure(level, center, state) && placeCenter.getAsBoolean());
    }
}
