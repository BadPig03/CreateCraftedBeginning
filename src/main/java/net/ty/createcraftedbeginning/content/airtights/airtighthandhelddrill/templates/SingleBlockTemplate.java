package net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.templates;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.stream.Stream;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class SingleBlockTemplate extends BaseTemplate {
    @Override
    public Set<BlockPos> getTargetPositions(ItemStack drill, BlockPos basePos, Level level, BlockState baseState, Direction miningDirection, BiPredicate<BlockPos, BlockState> canTraverse) {
        return Set.of(basePos.immutable());
    }

    @Override
    public boolean usesSpatialParameters() {
        return false;
    }

    @Override
    public int getMinValue() {
        return 1;
    }

    @Override
    Stream<BlockPos> getBaseAreaStream(int @NotNull [] miningSize) {
        return Stream.of(BlockPos.ZERO);
    }
}
