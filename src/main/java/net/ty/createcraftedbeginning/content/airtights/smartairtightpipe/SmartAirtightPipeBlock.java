package net.ty.createcraftedbeginning.content.airtights.smartairtightpipe;

import com.simibubi.create.api.contraption.transformable.TransformableBlock;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.event.EventHooks;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AxisGasPipeBlock;
import net.ty.createcraftedbeginning.content.airtights.gasfilter.FilterInstallation;
import net.ty.createcraftedbeginning.foundation.block.WrenchRemoval;
import net.ty.createcraftedbeginning.gas.behaviour.GasFilteringBehaviour;
import net.ty.createcraftedbeginning.gas.network.GasConnectable;
import net.ty.createcraftedbeginning.gas.visual.GasPipeOrientation;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.EnumSet;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class SmartAirtightPipeBlock extends AxisGasPipeBlock implements IBE<SmartAirtightPipeBlockEntity>, GasConnectable, TransformableBlock {
    public SmartAirtightPipeBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(GasPipeOrientation.PANEL_FACING, Direction.NORTH));
    }

    private static void notifyLoadedNeighbors(ServerLevel level, BlockPos pos, BlockState state) {
        EnumSet<Direction> faces = EnumSet.noneOf(Direction.class);
        for (Direction face : Iterate.directions) {
            if (!level.isLoaded(pos.relative(face))) {
                continue;
            }

            faces.add(face);
        }

        if (!EventHooks.onNeighborNotify(level, pos, state, faces.clone(), false).isCanceled()) {
            for (Direction face : faces) {
                level.neighborChanged(pos.relative(face), state.getBlock(), pos);
            }
        }
        for (Direction face : faces) {
            level.neighborShapeChanged(face.getOpposite(), state, pos.relative(face), pos, UPDATE_CLIENTS, UPDATE_LIMIT - 1);
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!isMoving && !level.isClientSide && !state.is(newState.getBlock())) {
            GasFilteringBehaviour behaviour = BlockEntityBehaviour.get(level, pos, GasFilteringBehaviour.TYPE);
            if (behaviour != null) {
                FilterInstallation.drop(level, pos, behaviour.getFilter());
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(GasPipeOrientation.PANEL_FACING);
        super.createBlockStateDefinition(builder);
    }

    @Override
    protected BlockState getStateForPlacement(BlockPlaceContext context, EnumSet<Axis> candidates) {
        BlockState state = super.getStateForPlacement(context, candidates);
        Axis axis = state.getValue(AXIS);
        Direction nearest = context.getNearestLookingDirections()[0];
        Direction panel = nearest.getOpposite();
        if (axis == Axis.Y) {
            if (candidates.size() == 1) {
                panel = nearest.getAxis().isVertical() ? context.getHorizontalDirection().getOpposite() : nearest;
            }
        }
        else if (panel.getAxis().isHorizontal()) {
            panel = Direction.UP;
        }
        return state.setValue(GasPipeOrientation.PANEL_FACING, panel);
    }

    @Override
    public BlockState getRotatedBlockState(BlockState state, Direction targetedFace) {
        if (targetedFace.getAxis() != Axis.Y) {
            return state;
        }

        return rotate(state, Rotation.CLOCKWISE_90);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        BlockState target = getRotatedBlockState(state, context.getClickedFace());
        if (target == state || !(context.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }

        BlockPos pos = context.getClickedPos();
        SmartAirtightPipeBlockEntity pipe = getBlockEntity(level, pos);
        boolean atBoundary = !level.isAreaLoaded(pos, 1);
        int flags = atBoundary ? UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE : UPDATE_ALL;
        WrenchRemoval.captureTarget(context, level, pos);
        if (!level.setBlock(pos, target, flags) || level.getBlockState(pos) != target) {
            return InteractionResult.PASS;
        }

        if (pipe != null && level.getBlockEntity(pos) == pipe) {
            pipe.transformPorts(new StructureTransform(BlockPos.ZERO, Axis.Y, Rotation.CLOCKWISE_90, Mirror.NONE), level);
        }
        WrenchRemoval.afterUse(context, () -> {
            if (level.getBlockState(pos) != target || level.getBlockEntity(pos) != pipe) {
                return;
            }

            if (atBoundary) {
                notifyLoadedNeighbors(level, pos, target);
            }
            if (target.getValue(BlockStateProperties.WATERLOGGED)) {
                level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
            }
            IWrenchable.playRotateSound(level, pos);
        });
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        return WrenchRemoval.pickUp(context, state);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return super.rotate(state, rotation).setValue(GasPipeOrientation.PANEL_FACING, rotation.rotate(GasPipeOrientation.panel(state, state.getValue(AXIS))));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(GasPipeOrientation.PANEL_FACING, mirror.mirror(GasPipeOrientation.panel(state, state.getValue(AXIS))));
    }

    @Override
    public BlockState transform(BlockState state, StructureTransform transform) {
        if (transform.mirror != null) {
            state = mirror(state, transform.mirror);
        }
        Axis axis = state.getValue(AXIS);
        Direction direction = Direction.fromAxisAndDirection(axis, AxisDirection.POSITIVE);
        Direction panel = GasPipeOrientation.panel(state, axis);
        return state.setValue(AXIS, transform.rotateFacing(direction).getAxis()).setValue(GasPipeOrientation.PANEL_FACING, transform.rotateFacing(panel));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos blockPos, CollisionContext context) {
        Axis axis = state.getValue(AXIS);
        return GasPipeOrientation.shape(axis, GasPipeOrientation.panel(state, axis));
    }

    @Override
    public Class<SmartAirtightPipeBlockEntity> getBlockEntityClass() {
        return SmartAirtightPipeBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends SmartAirtightPipeBlockEntity> getBlockEntityType() {
        return CCBBlockEntities.SMART_AIRTIGHT_PIPE.get();
    }

    @Override
    public boolean canConnectOnFace(BlockPos currentPos, BlockState currentState, Direction localFace) {
        return currentState.getValue(AXIS) == localFace.getAxis();
    }
}
