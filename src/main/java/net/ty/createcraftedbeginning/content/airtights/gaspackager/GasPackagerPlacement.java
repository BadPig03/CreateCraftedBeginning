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
        Direction facing = null;
        for (Direction direction : context.getNearestLookingDirections()) {
            BlockPos adjacent = pos.relative(direction);
            if (!level.isLoaded(adjacent)) {
                continue;
            }

            BlockEntity target = level.getBlockEntity(adjacent);
            if (target == null || target instanceof PackagerBlockEntity || level.getCapability(ItemHandler.BLOCK, adjacent, null) == null) {
                continue;
            }

            facing = direction.getOpposite();
            break;
        }

        if (facing == null) {
            facing = fallbackFacing(context, player);
        }

        BlockPos targetPos = pos.relative(facing.getOpposite());
        if (player != null && !(player instanceof FakePlayer) && level.isLoaded(targetPos) && AllBlocks.PORTABLE_STORAGE_INTERFACE.has(level.getBlockState(targetPos))) {
            CreateLang.translate("packager.no_portable_storage").sendStatus(player);
            return null;
        }

        boolean powered = false;
        for (Direction direction : Iterate.directions) {
            BlockPos adjacent = pos.relative(direction);
            if (!level.isLoaded(adjacent) || level.getSignal(adjacent, direction) <= 0) {
                continue;
            }

            powered = true;
            break;
        }

        return baseState.setValue(BlockStateProperties.FACING, facing).setValue(PackagerBlock.POWERED, powered);
    }

    @Nullable
    public static BlockState withGasFacing(BlockPlaceContext context, @Nullable BlockState baseState) {
        if (baseState == null) {
            return null;
        }

        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        Direction facing = null;
        for (Direction direction : context.getNearestLookingDirections()) {
            BlockPos adjacent = pos.relative(direction);
            if (!level.isLoaded(adjacent)) {
                continue;
            }

            BlockEntity target = level.getBlockEntity(adjacent);
            Direction targetSide = direction.getOpposite();
            if (target == null || target instanceof GasPackagerBlockEntity || level.getCapability(GasCapabilities.BLOCK, adjacent, targetSide) == null) {
                continue;
            }

            facing = targetSide;
            break;
        }

        if (facing == null) {
            facing = fallbackFacing(context, player);
        }

        BlockPos targetPos = pos.relative(facing.getOpposite());
        if (player != null && !(player instanceof FakePlayer) && level.isLoaded(targetPos) && level.getBlockState(targetPos).getBlock() instanceof PortableGasInterfaceBlock) {
            CCBLang.translate("gui.warnings.no_gas_portable_interface").sendStatus(player);
            return null;
        }

        return baseState.setValue(BlockStateProperties.FACING, facing);
    }

    private static Direction fallbackFacing(BlockPlaceContext context, @Nullable Player player) {
        Direction look = context.getNearestLookingDirection();
        if (player != null && player.isShiftKeyDown()) {
            return look;
        }

        return look.getOpposite();
    }
}
