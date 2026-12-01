package net.ty.createcraftedbeginning.content.airtights.airtightcheckvalve;

import com.simibubi.create.api.contraption.transformable.TransformableBlock;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import com.simibubi.create.foundation.block.ProperWaterloggedBlock;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AxisGasPipeBlock;
import net.ty.createcraftedbeginning.foundation.block.CCBShapes;
import net.ty.createcraftedbeginning.gas.network.DirectionalGasPipe;
import net.ty.createcraftedbeginning.gas.network.GasConnectable;
import net.ty.createcraftedbeginning.gas.visual.GasPlacementHelper;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.UnaryOperator;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AirtightCheckValveBlock extends AxisGasPipeBlock implements IBE<AirtightCheckValveBlockEntity>, DirectionalGasPipe, GasConnectable, TransformableBlock {
    public static final BooleanProperty INVERTED = BlockStateProperties.INVERTED;

    public AirtightCheckValveBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(INVERTED, false).setValue(DIRECTIONAL_FACING, DirectionalFacing.NULL));
    }

    public static Direction getOutputDirection(BlockState state) {
        AxisDirection axisDirection = state.getValue(INVERTED) ? AxisDirection.POSITIVE : AxisDirection.NEGATIVE;
        return Direction.fromAxisAndDirection(state.getValue(AXIS), axisDirection);
    }

    private static BlockState setOutputDirection(BlockState state, Direction output) {
        return state.setValue(AXIS, output.getAxis()).setValue(INVERTED, output.getAxisDirection() == AxisDirection.POSITIVE);
    }

    private static BlockState transformDirections(BlockState state, UnaryOperator<Direction> transform) {
        Direction output = getOutputDirection(state);
        Direction transformedOutput = transform.apply(output);
        BlockState result = setOutputDirection(state, transformedOutput);
        if (output.getAxis().isHorizontal() && transformedOutput.getAxis().isVertical()) {
            return result.setValue(DIRECTIONAL_FACING, DirectionalFacing.getFacingDirection(transform.apply(Direction.UP)));
        }

        DirectionalFacing facing = state.getValue(DIRECTIONAL_FACING);
        if (facing == DirectionalFacing.NULL) {
            return result;
        }

        return result.setValue(DIRECTIONAL_FACING, DirectionalFacing.getFacingDirection(transform.apply(DirectionalFacing.getDirection(facing))));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return transformDirections(state, rotation::rotate);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return transformDirections(state, mirror::mirror);
    }

    @Override
    public BlockState transform(BlockState state, StructureTransform transform) {
        return transformDirections(state, direction -> transform.rotateFacing(transform.mirrorFacing(direction)));
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide) {
            return InteractionResult.sidedSuccess(true);
        }

        BlockPos pos = context.getClickedPos();
        level.setBlockAndUpdate(pos, state.setValue(INVERTED, !state.getValue(INVERTED)));
        IWrenchable.playRotateSound(level, pos);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(INVERTED, DIRECTIONAL_FACING);
        super.createBlockStateDefinition(builder);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction output = GasPlacementHelper.choosePumpFacing(context);
        DirectionalFacing facing = DirectionalFacing.getFacingDirection(context.getHorizontalDirection());
        BlockState state = setOutputDirection(defaultBlockState(), output).setValue(DIRECTIONAL_FACING, facing);
        return ProperWaterloggedBlock.withWater(context.getLevel(), state, context.getClickedPos());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos blockPos, CollisionContext context) {
        return CCBShapes.AIRTIGHT_CHECK_VALVE.get(state.getValue(AXIS));
    }

    @Override
    public Class<AirtightCheckValveBlockEntity> getBlockEntityClass() {
        return AirtightCheckValveBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends AirtightCheckValveBlockEntity> getBlockEntityType() {
        return CCBBlockEntities.AIRTIGHT_CHECK_VALVE.get();
    }

    @Override
    public boolean canConnectOnFace(BlockPos currentPos, BlockState currentState, Direction localFace) {
        return currentState.getValue(AXIS) == localFace.getAxis();
    }
}
