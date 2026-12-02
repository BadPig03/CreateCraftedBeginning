package net.ty.createcraftedbeginning.content.airtights.gaspackager;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.logistics.packager.PackagerBlock;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import com.simibubi.create.foundation.utility.CreateLang;
import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities.ItemHandler;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.ty.createcraftedbeginning.api.gas.GasCapabilities;
import net.ty.createcraftedbeginning.content.airtights.portablegasinterface.PortableGasInterfaceBlock;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasPackagerPlacement {
    private GasPackagerPlacement() {
    }

    @Nullable
    public static BlockState withItemFacing(BlockPlaceContext context, BlockState baseState) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        Direction look = context.getNearestLookingDirection();
        Direction facing = player != null && player.isShiftKeyDown() ? look : look.getOpposite();
        for (Direction direction : context.getNearestLookingDirections()) {
            BlockPos adjacent = pos.relative(direction);
            if (!level.isLoaded(adjacent)) {
                continue;
            }

            BlockEntity target = level.getBlockEntity(adjacent);
            if (target != null && !(target instanceof PackagerBlockEntity) && level.getCapability(ItemHandler.BLOCK, adjacent, null) != null) {
                facing = direction.getOpposite();
                break;
            }
        }

        BlockPos targetPos = pos.relative(facing.getOpposite());
        if (player != null && !(player instanceof FakePlayer) && level.isLoaded(targetPos) && AllBlocks.PORTABLE_STORAGE_INTERFACE.has(level.getBlockState(targetPos))) {
            CreateLang.translate("packager.no_portable_storage").sendStatus(player);
            return null;
        }

        return baseState.setValue(BlockStateProperties.FACING, facing).setValue(PackagerBlock.POWERED, hasLoadedNeighborSignal(level, pos));
    }

    @Nullable
    public static BlockState withGasFacing(BlockPlaceContext context, @Nullable BlockState baseState) {
        if (baseState == null) {
            return null;
        }

        Level level = context.getLevel();
        BlockPos clickedPos = context.getClickedPos();
        Player player = context.getPlayer();
        boolean isSneaking = player != null && player.isShiftKeyDown();
        Direction preferredFacing = isSneaking ? null : findConnectedGasDirection(context, level, clickedPos);
        if (preferredFacing == null) {
            Direction lookDirection = context.getNearestLookingDirection();
            preferredFacing = isSneaking ? lookDirection : lookDirection.getOpposite();
        }

        BlockPos targetPos = clickedPos.relative(preferredFacing.getOpposite());
        if (player != null && !(player instanceof FakePlayer) && level.isLoaded(targetPos) && level.getBlockState(targetPos).getBlock() instanceof PortableGasInterfaceBlock) {
            CCBLang.translate("gui.warnings.no_gas_portable_interface").sendStatus(player);
            return null;
        }

        return baseState.setValue(BlockStateProperties.FACING, preferredFacing);
    }

    private static boolean hasLoadedNeighborSignal(Level level, BlockPos pos) {
        for (Direction direction : Iterate.directions) {
            BlockPos adjacent = pos.relative(direction);
            if (level.isLoaded(adjacent) && level.getSignal(adjacent, direction) > 0) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    private static Direction findConnectedGasDirection(BlockPlaceContext context, Level level, BlockPos clickedPos) {
        for (Direction direction : context.getNearestLookingDirections()) {
            BlockPos targetPos = clickedPos.relative(direction);
            if (!level.isLoaded(targetPos)) {
                continue;
            }

            BlockEntity targetBlockEntity = level.getBlockEntity(targetPos);
            if (targetBlockEntity instanceof GasPackagerBlockEntity) {
                continue;
            }

            Direction targetSide = direction.getOpposite();
            if (targetBlockEntity == null || level.getCapability(GasCapabilities.BLOCK, targetPos, targetSide) == null) {
                continue;
            }

            return targetSide;
        }
        return null;
    }
}
