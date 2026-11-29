package net.ty.createcraftedbeginning.content.airtights.airtighttank;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class HorizontalAirtightTankBlock extends AirtightTankBlock {
    public static final EnumProperty<Axis> HORIZONTAL_AXIS = BlockStateProperties.HORIZONTAL_AXIS;

    public HorizontalAirtightTankBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(HORIZONTAL_AXIS, Axis.X));
    }

    private static BlockState orient(BlockState state, Direction positiveEnd) {
        BlockState oriented = state.setValue(HORIZONTAL_AXIS, positiveEnd.getAxis());
        if (positiveEnd.getAxisDirection() == AxisDirection.POSITIVE) {
            return oriented;
        }

        return oriented.setValue(TOP, state.getValue(BOTTOM)).setValue(BOTTOM, state.getValue(TOP));
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        Direction positiveEnd = Direction.get(AxisDirection.POSITIVE, state.getValue(HORIZONTAL_AXIS));
        return orient(state, rotation.rotate(positiveEnd));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        Direction positiveEnd = Direction.get(AxisDirection.POSITIVE, state.getValue(HORIZONTAL_AXIS));
        return orient(state, mirror.mirror(positiveEnd));
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(HORIZONTAL_AXIS);
        super.createBlockStateDefinition(builder);
    }

    @Override
    public BlockEntityType<? extends AirtightTankBlockEntity> getBlockEntityType() {
        return CCBBlockEntities.HORIZONTAL_AIRTIGHT_TANK.get();
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return InteractionResult.PASS;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Player player = context.getPlayer();
        if (player == null || !player.isShiftKeyDown()) {
            BlockPos placedOnPos = context.getClickedPos().relative(context.getClickedFace().getOpposite());
            BlockState placedOnState = context.getLevel().getBlockState(placedOnPos);
            if (placedOnState.getBlock() == this && placedOnState.hasProperty(HORIZONTAL_AXIS)) {
                return defaultBlockState().setValue(HORIZONTAL_AXIS, placedOnState.getValue(HORIZONTAL_AXIS)).setValue(TOP, true).setValue(BOTTOM, true);
            }
        }

        Axis placementAxis = context.getClickedFace().getAxis();
        if (placementAxis.isHorizontal()) {
            return defaultBlockState().setValue(HORIZONTAL_AXIS, placementAxis).setValue(TOP, true).setValue(BOTTOM, true);
        }

        placementAxis = context.getHorizontalDirection().getAxis();
        return defaultBlockState().setValue(HORIZONTAL_AXIS, placementAxis).setValue(TOP, true).setValue(BOTTOM, true);
    }
}
