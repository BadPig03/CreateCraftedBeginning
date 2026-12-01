package net.ty.createcraftedbeginning.content.airtights.airtighttank;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.gas.multiblock.GasTankMultiblockConnectivity;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class HorizontalAirtightTankItem extends AirtightTankItem {
    public HorizontalAirtightTankItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Nullable
    private static Axis getHorizontalAxis(BlockState state) {
        if (!state.hasProperty(HorizontalAirtightTankBlock.HORIZONTAL_AXIS)) {
            return null;
        }

        Axis horizontalAxis = state.getValue(HorizontalAirtightTankBlock.HORIZONTAL_AXIS);
        if (!horizontalAxis.isHorizontal()) {
            return null;
        }

        return horizontalAxis;
    }

    private static int coordinate(BlockPos pos, Axis axis) {
        return axis.choose(pos.getX(), pos.getY(), pos.getZ());
    }

    @Override
    void tryMultiPlace(BlockPlaceContext context) {
        Player player = context.getPlayer();
        if (player == null || player.isShiftKeyDown()) {
            return;
        }

        Direction clickedFace = context.getClickedFace();
        Axis clickedAxis = clickedFace.getAxis();
        if (!clickedAxis.isHorizontal()) {
            return;
        }

        Level level = context.getLevel();
        BlockPos placementPos = context.getClickedPos();
        BlockPos placedOnPos = placementPos.relative(clickedFace.getOpposite());
        BlockState placedOnState = level.getBlockState(placedOnPos);
        if (placedOnState.getBlock() != getBlock()) {
            return;
        }

        Axis placedOnAxis = getHorizontalAxis(placedOnState);
        if (placedOnAxis == null) {
            return;
        }

        HorizontalAirtightTankBlockEntity placedOnTank = GasTankMultiblockConnectivity.partAt(CCBBlockEntities.HORIZONTAL_AIRTIGHT_TANK.get(), level, placedOnPos);
        if (placedOnTank == null) {
            return;
        }

        if (!(placedOnTank.getControllerBE() instanceof HorizontalAirtightTankBlockEntity horizontalController)) {
            return;
        }

        Axis tankAxis = horizontalController.getMainConnectionAxis();
        if (tankAxis != placedOnAxis) {
            return;
        }

        if (clickedAxis != tankAxis) {
            return;
        }

        int width = horizontalController.getWidth();
        if (width == 1 || horizontalController.getHeight() >= horizontalController.getMaxLength(tankAxis, width)) {
            return;
        }

        Direction positiveDirection = Direction.fromAxisAndDirection(tankAxis, AxisDirection.POSITIVE);
        BlockPos controllerPos = horizontalController.getBlockPos();
        BlockPos layerStartPos = clickedFace == positiveDirection.getOpposite() ? controllerPos.relative(positiveDirection.getOpposite()) : controllerPos.relative(positiveDirection, horizontalController.getHeight());
        if (coordinate(layerStartPos, tankAxis) != coordinate(placementPos, tankAxis)) {
            return;
        }

        placeTankLayer(context, player, layerStartPos, tankAxis, width);
    }
}
