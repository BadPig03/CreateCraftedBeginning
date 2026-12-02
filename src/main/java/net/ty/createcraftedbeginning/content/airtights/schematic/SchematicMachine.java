package net.ty.createcraftedbeginning.content.airtights.schematic;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;

@FunctionalInterface
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public interface SchematicMachine {
    @Nullable BlockPos findRejectedShell(BlockPos center, BlockState state, BiPredicate<BlockPos, BlockState> accepts);

    default @Nullable BlockPos findSchematicObstruction(Level level, BlockPos center, BlockState state) {
        return findRejectedShell(center, state, (pos, shell) -> {
            if (!AirtightSchematicPlacement.isAccessible(level, pos)) {
                return false;
            }

            BlockState actual = level.getBlockState(pos);
            return actual.canBeReplaced() || SchematicShellPlacement.matches(actual, shell);
        });
    }

    default boolean hasCompleteSchematicStructure(Level level, BlockPos center, BlockState state) {
        return findRejectedShell(center, state, (pos, shell) -> AirtightSchematicPlacement.isAccessible(level, pos) && SchematicShellPlacement.matches(level.getBlockState(pos), shell)) == null;
    }

    default boolean placeSchematicStructure(Level level, BlockPos center, BlockState state, BooleanSupplier placeCenter) {
        return SchematicShellPlacement.place(level, center, state, this, placeCenter);
    }
}
