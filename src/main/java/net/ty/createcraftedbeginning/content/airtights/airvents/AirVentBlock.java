package net.ty.createcraftedbeginning.content.airtights.airvents;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.Maps;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import com.simibubi.create.foundation.block.ProperWaterloggedBlock;
import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.foundation.block.BoundaryConnectedBlock;
import net.ty.createcraftedbeginning.foundation.block.WrenchRemoval;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;
import net.ty.createcraftedbeginning.registry.CCBSoundEvents;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AirVentBlock extends Block implements IBE<AirVentBlockEntity>, SimpleWaterloggedBlock, IWrenchable, BoundaryConnectedBlock {
    private static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    private static final BooleanProperty EAST = BlockStateProperties.EAST;
    private static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    private static final BooleanProperty WEST = BlockStateProperties.WEST;
    private static final BooleanProperty UP = BlockStateProperties.UP;
    private static final BooleanProperty DOWN = BlockStateProperties.DOWN;
    private static final Map<Direction, BooleanProperty> PROPERTY_BY_DIRECTION = ImmutableMap.copyOf(Util.make(Maps.newEnumMap(Direction.class), properties -> {
        properties.put(Direction.NORTH, NORTH);
        properties.put(Direction.EAST, EAST);
        properties.put(Direction.SOUTH, SOUTH);
        properties.put(Direction.WEST, WEST);
        properties.put(Direction.UP, UP);
        properties.put(Direction.DOWN, DOWN);
    }));
    private static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    public AirVentBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(WATERLOGGED, false).setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false).setValue(WEST, false).setValue(UP, false).setValue(DOWN, false));
    }

    public static BlockState withConnections(BlockState state, BlockGetter level, BlockPos pos) {
        for (Direction direction : Iterate.directions) {
            BlockPos neighbor = pos.relative(direction);
            if (level instanceof Level world && !world.isLoaded(neighbor)) {
                continue;
            }

            boolean connected = level.getBlockState(neighbor).getBlock() instanceof AirVentBlock;
            state = state.setValue(PROPERTY_BY_DIRECTION.get(direction), connected);
        }
        return state;
    }

    static int getConnectionMask(BlockState state) {
        int connectionMask = 0;
        for (Direction direction : Iterate.directions) {
            if (!isConnected(state, direction)) {
                continue;
            }

            connectionMask |= 1 << direction.get3DDataValue();
        }
        return connectionMask;
    }

    static boolean canPassThrough(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        int directionMask = 1 << direction.get3DDataValue();
        return (getPassableMask(state, level, pos) & directionMask) != 0;
    }

    static VentState getVentState(BlockGetter level, BlockPos pos, BlockState state, Direction direction) {
        if (isConnected(state, direction)) {
            return VentState.CONNECTED;
        }

        if (!(level.getBlockEntity(pos) instanceof AirVentBlockEntity airVent)) {
            return VentState.EMPTY;
        }

        return airVent.getLouverState(direction);
    }

    static boolean isInsideAirVent(@Nullable Player player) {
        return player != null && AirVentTraversal.isInside(player);
    }

    private static boolean isConnected(BlockState state, Direction direction) {
        return state.getValue(PROPERTY_BY_DIRECTION.get(direction));
    }

    private static Direction getTargetedFace(BlockPos pos, Vec3 hitLocation, Direction hitFace) {
        double relativeCoordinate = switch (hitFace.getAxis()) {
            case X -> hitLocation.x - pos.getX();
            case Y -> hitLocation.y - pos.getY();
            case Z -> hitLocation.z - pos.getZ();
        };
        return switch (hitFace.getAxis()) {
            case X -> {
                if (relativeCoordinate < 0.5) {
                    yield Direction.WEST;
                }

                yield Direction.EAST;
            }
            case Y -> {
                if (relativeCoordinate < 0.5) {
                    yield Direction.DOWN;
                }

                yield Direction.UP;
            }
            case Z -> {
                if (relativeCoordinate < 0.5) {
                    yield Direction.NORTH;
                }

                yield Direction.SOUTH;
            }
        };
    }

    private static int getPassableMask(BlockState state, BlockGetter level, BlockPos pos) {
        int connectionMask = getConnectionMask(state);
        if (!(level.getBlockEntity(pos) instanceof AirVentBlockEntity airVent)) {
            return connectionMask;
        }

        return connectionMask | airVent.getOpenedLouverMask();
    }

    @Override
    public void refreshBoundaryConnection(ServerLevel level, BlockPos pos, BlockState state, Direction face, BlockPos neighborPos, BlockState neighbor) {
        boolean connected = neighbor.getBlock() instanceof AirVentBlock;
        BooleanProperty property = PROPERTY_BY_DIRECTION.get(face);
        if (state.getValue(property) != connected) {
            state = state.setValue(property, connected);
            level.setBlock(pos, state, UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE);
        }
        if (connected || neighbor.isAir() || !(level.getBlockEntity(pos) instanceof AirVentBlockEntity vent) || !vent.isLouverOpen(face)) {
            return;
        }

        level.neighborShapeChanged(face.getOpposite(), state, neighborPos, pos, UPDATE_ALL, UPDATE_LIMIT);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState rotated = state;
        for (Direction direction : Iterate.directions) {
            rotated = rotated.setValue(PROPERTY_BY_DIRECTION.get(rotation.rotate(direction)), state.getValue(PROPERTY_BY_DIRECTION.get(direction)));
        }
        return rotated;
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        BlockPos pos = context.getClickedPos();
        Direction targetedFace = getTargetedFace(pos, context.getClickLocation(), context.getClickedFace());
        if (isConnected(state, targetedFace)) {
            return InteractionResult.PASS;
        }

        Level level = context.getLevel();
        if (!(level.getBlockEntity(pos) instanceof AirVentBlockEntity airVent)) {
            return InteractionResult.PASS;
        }

        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        boolean hadLouver = airVent.hasLouver(targetedFace);
        airVent.setLouverState(targetedFace, hadLouver ? VentState.EMPTY : VentState.CLOSED);
        if (hadLouver) {
            CCBSoundEvents.AIR_VENT_OUTLET_REMOVED.playOnServer(level, pos, 1, 1);
        }
        else {
            CCBSoundEvents.AIR_VENT_OUTLET_PLACED.playOnServer(level, pos, 1, 1);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        if (isInsideAirVent(context.getPlayer())) {
            return onWrenched(state, context);
        }

        return WrenchRemoval.pickUp(context, state);
    }

    @Override
    public boolean isLadder(BlockState state, LevelReader level, BlockPos pos, @Nullable LivingEntity entity) {
        return entity instanceof Player;
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighbourState, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }

        BooleanProperty connectionProperty = PROPERTY_BY_DIRECTION.get(direction);
        boolean shouldConnect = neighbourState.getBlock() instanceof AirVentBlock;
        if (state.getValue(connectionProperty) != shouldConnect) {
            return state.setValue(connectionProperty, shouldConnect);
        }

        return state;
    }

    @Override
    protected boolean skipRendering(BlockState blockState, BlockState adjacentState, Direction direction) {
        return adjacentState.getBlock() instanceof AirVentBlock && isConnected(blockState, direction) && isConnected(adjacentState, direction.getOpposite());
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (!stack.isEmpty()) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }

        Direction targetedFace = getTargetedFace(pos, hitResult.getLocation(), hitResult.getDirection());
        if (isConnected(state, targetedFace)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        if (!(level.getBlockEntity(pos) instanceof AirVentBlockEntity airVent) || !airVent.hasLouver(targetedFace)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        if (level.isClientSide) {
            return ItemInteractionResult.sidedSuccess(true);
        }

        boolean wasLouverOpen = airVent.isLouverOpen(targetedFace);
        airVent.setLouverState(targetedFace, wasLouverOpen ? VentState.CLOSED : VentState.OPENED);
        if (wasLouverOpen) {
            CCBSoundEvents.AIR_VENT_OUTLET_CLOSED.playOnServer(level, pos, 1, 1);
        }
        else {
            CCBSoundEvents.AIR_VENT_OUTLET_OPENED.playOnServer(level, pos, 1, 1);
        }
        return ItemInteractionResult.sidedSuccess(false);
    }

    @Override
    public FluidState getFluidState(BlockState state) {
        if (!state.getValue(WATERLOGGED)) {
            return Fluids.EMPTY.defaultFluidState();
        }

        return Fluids.WATER.getSource(false);
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return AirVentVoxelShapes.getShape(getPassableMask(state, level, pos));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return AirVentVoxelShapes.getShape(getConnectionMask(state));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return AirVentVoxelShapes.getShape(getPassableMask(state, level, pos));
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        return withConnections(ProperWaterloggedBlock.withWater(level, defaultBlockState(), pos), level, pos);
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(WATERLOGGED, NORTH, EAST, SOUTH, WEST, UP, DOWN);
        super.createBlockStateDefinition(builder);
    }

    @Override
    public Class<AirVentBlockEntity> getBlockEntityClass() {
        return AirVentBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends AirVentBlockEntity> getBlockEntityType() {
        return CCBBlockEntities.AIR_VENT.get();
    }

    public enum VentState {
        OPENED,
        CLOSED,
        EMPTY,
        CONNECTED;

        boolean canHandInteract() {
            return this == OPENED || this == CLOSED;
        }
    }
}
