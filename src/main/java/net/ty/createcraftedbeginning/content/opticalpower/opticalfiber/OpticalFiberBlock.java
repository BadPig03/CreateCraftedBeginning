package net.ty.createcraftedbeginning.content.opticalpower.opticalfiber;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.api.contraption.transformable.TransformableBlock;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlockRotation;
import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.content.opticalpower.network.OpticalPowerConsumer;
import net.ty.createcraftedbeginning.content.opticalpower.network.OpticalPowerNetworkManager;
import net.ty.createcraftedbeginning.content.opticalpower.network.OpticalPowerSource;
import net.ty.createcraftedbeginning.foundation.block.BoundaryConnectedBlock;
import net.ty.createcraftedbeginning.foundation.block.WrenchRemoval;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class OpticalFiberBlock extends PipeBlock implements IWrenchable, BoundaryConnectedBlock, TransformableBlock {
    static final int CONNECTION_BITS = Iterate.directions.length;

    private static final int CONNECTION_MASK = (1 << CONNECTION_BITS) - 1;
    private static final float FIBER_APOTHEM = 0.125F;
    private static final int FULL_LIGHT_LEVEL = 15;

    private final OpticalFiberShapes shapes = new OpticalFiberShapes();

    public OpticalFiberBlock(Properties properties) {
        super(FIBER_APOTHEM, properties);
        registerDefaultState(defaultBlockState().setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false).setValue(WEST, false).setValue(UP, false).setValue(DOWN, false));
        for (BlockState state : getStateDefinition().getPossibleStates()) {
            int shapeIndex = getAABBIndex(state);
            shapeByIndex[shapeIndex] = OpticalFiberShapes.createBaseShape(state, shapeByIndex[shapeIndex]);
        }
    }

    public static boolean isConnected(BlockState state, Direction direction) {
        return state.getBlock() instanceof OpticalFiberBlock && state.getValue(PROPERTY_BY_DIRECTION.get(direction));
    }

    public static boolean canConnectTo(BlockGetter level, BlockPos pos, BlockState state, Direction sideOnNeighbor) {
        Block block = state.getBlock();
        if (block instanceof OpticalPowerConsumer consumer) {
            return consumer.canConnectOpticalPower(state, sideOnNeighbor);
        }

        if (block instanceof OpticalPowerSource source) {
            return source.canConnectOpticalPower(state, sideOnNeighbor);
        }

        return block instanceof OpticalFiberBlock || state.getLightEmission(level, pos) >= FULL_LIGHT_LEVEL && state.isCollisionShapeFullBlock(level, pos);
    }

    static int getDeviceConnections(BlockGetter level, BlockPos pos, BlockState state) {
        return getShapeKey(level, pos, state) >>> CONNECTION_BITS;
    }

    @SuppressWarnings("ConstantValue")
    private static int getShapeKey(BlockGetter level, BlockPos pos, BlockState state) {
        int key = 0;
        for (Direction direction : Iterate.directions) {
            if (!isConnected(state, direction)) {
                continue;
            }

            int connection = 1 << direction.get3DDataValue();
            key |= connection;
            BlockPos neighborPos = pos.relative(direction);
            if (level instanceof Level world && !world.isLoaded(neighborPos)) {
                continue;
            }

            BlockState neighborState = level.getBlockState(neighborPos);
            if (neighborState == null || neighborState.getBlock() instanceof OpticalFiberBlock || !canConnectTo(level, neighborPos, neighborState, direction.getOpposite())) {
                continue;
            }

            key |= connection << CONNECTION_BITS;
        }
        return key;
    }

    private static void invalidateNetworkAround(Level level, BlockPos pos) {
        BlockPos fiberPos = pos.immutable();
        WrenchRemoval.afterBlockRemoval(level, fiberPos, () -> OpticalPowerNetworkManager.invalidateAround(level, fiberPos));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = defaultBlockState();
        for (Direction direction : Iterate.directions) {
            BlockPos neighborPos = pos.relative(direction);
            if (!level.isLoaded(neighborPos)) {
                continue;
            }

            BlockState neighborState = level.getBlockState(neighborPos);
            state = state.setValue(PROPERTY_BY_DIRECTION.get(direction), canConnectTo(level, neighborPos, neighborState, direction.getOpposite()));
        }
        return state;
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        return WrenchRemoval.pickUp(context, state);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return FluidPipeBlockRotation.rotate(state, rotation);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return FluidPipeBlockRotation.mirror(state, mirror);
    }

    @Override
    public BlockState transform(BlockState state, StructureTransform transform) {
        return FluidPipeBlockRotation.transform(state, transform);
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST, UP, DOWN);
        super.createBlockStateDefinition(builder);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        boolean connected = canConnectTo(level, neighborPos, neighborState, direction.getOpposite());
        BooleanProperty property = PROPERTY_BY_DIRECTION.get(direction);
        if (level instanceof ServerLevel serverLevel && state.getValue(property) != connected) {
            OpticalPowerNetworkManager.invalidateAt(serverLevel, pos);
        }
        if (level instanceof Level world && world.isClientSide) {
            world.sendBlockUpdated(pos, state, state, UPDATE_CLIENTS);
        }
        return state.setValue(property, connected);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (level.isClientSide || oldState.is(state.getBlock())) {
            return;
        }

        invalidateNetworkAround(level, pos);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!level.isClientSide && !state.is(newState.getBlock())) {
            invalidateNetworkAround(level, pos);
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int key = getShapeKey(level, pos, state);
        return shapes.getShape(shapeByIndex[key & CONNECTION_MASK], key);
    }

    @Override
    protected MapCodec<? extends PipeBlock> codec() {
        return simpleCodec(OpticalFiberBlock::new);
    }
}
