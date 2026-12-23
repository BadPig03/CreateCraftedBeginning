package net.ty.createcraftedbeginning.content.airtights.boilersteamoutlet;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.foundation.block.IBE;
import com.simibubi.create.foundation.block.ProperWaterloggedBlock;
import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.foundation.block.CCBShapes;
import net.ty.createcraftedbeginning.foundation.block.WrenchRemoval;
import net.ty.createcraftedbeginning.gas.network.GasConnectable;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class BoilerSteamOutletBlock extends FaceAttachedHorizontalDirectionalBlock implements IBE<BoilerSteamOutletBlockEntity>, SimpleWaterloggedBlock, IWrenchable, GasConnectable {
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    private static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final int SIGNAL_RADIUS = 2;
    private static final int SIGNAL_RECHECK_TICKS = 20;

    public BoilerSteamOutletBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(WATERLOGGED, false).setValue(POWERED, false));
    }

    public static boolean isActive(BlockState state) {
        return state.getBlock() instanceof BoilerSteamOutletBlock && !state.getValue(POWERED);
    }

    static Direction getFacing(BlockState state) {
        return getConnectedDirection(state);
    }

    static BlockPos getAttachedTankPos(BlockState state, BlockPos pos) {
        return pos.relative(getFacing(state).getOpposite());
    }

    static boolean isSupportUnavailable(Level level, BlockPos tankPos) {
        return !level.isOutsideBuildHeight(tankPos) && !level.isLoaded(tankPos);
    }

    private static boolean hasPower(Level level, BlockPos pos, boolean previous) {
        if (level.isAreaLoaded(pos, SIGNAL_RADIUS)) {
            return level.hasNeighborSignal(pos);
        }

        boolean unknown = false;
        for (Direction face : Iterate.directions) {
            BlockPos neighbor = pos.relative(face);
            if (level.isOutsideBuildHeight(neighbor)) {
                continue;
            }

            if (!level.isLoaded(neighbor)) {
                unknown = true;
                continue;
            }

            BlockState source = level.getBlockState(neighbor);
            if (source.getSignal(level, neighbor, face) > 0) {
                return true;
            }

            if (!source.shouldCheckWeakPower(level, neighbor, face)) {
                continue;
            }

            for (Direction side : Iterate.directions) {
                BlockPos direct = neighbor.relative(side);
                if (level.isOutsideBuildHeight(direct)) {
                    continue;
                }

                if (!level.isLoaded(direct)) {
                    unknown = true;
                    continue;
                }

                if (level.getDirectSignal(direct, side) > 0) {
                    return true;
                }
            }
        }
        return unknown && previous;
    }

    private static void updatePower(BlockState state, ServerLevel level, BlockPos pos) {
        boolean previous = state.getValue(POWERED);
        boolean powered = hasPower(level, pos, previous);
        if (!level.isAreaLoaded(pos, SIGNAL_RADIUS)) {
            level.scheduleTick(pos, state.getBlock(), SIGNAL_RECHECK_TICKS);
        }

        if (powered == previous) {
            return;
        }

        level.setBlock(pos, state.setValue(POWERED, powered), UPDATE_ALL);
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(FACE, FACING, WATERLOGGED, POWERED);
        super.createBlockStateDefinition(builder);
    }

    @Override
    protected MapCodec<? extends FaceAttachedHorizontalDirectionalBlock> codec() {
        return simpleCodec(BoilerSteamOutletBlock::new);
    }

    @Override
    public boolean canConnectOnFace(BlockState state, Direction face) {
        return face == getFacing(state);
    }

    @Override
    public boolean canAttachAirtightHatch(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return false;
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos tankPos = getAttachedTankPos(state, pos);
        return (!(level instanceof Level world) || world.isLoaded(tankPos)) && level.getBlockState(tankPos).getBlock() instanceof FluidTankBlock;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction clickedFace = context.getClickedFace();
        Direction horizontalFacing = context.getHorizontalDirection();
        BlockState state = switch (clickedFace) {
            case UP -> defaultBlockState().setValue(FACE, AttachFace.FLOOR).setValue(FACING, horizontalFacing);
            case DOWN -> defaultBlockState().setValue(FACE, AttachFace.CEILING).setValue(FACING, horizontalFacing);
            default -> defaultBlockState().setValue(FACE, AttachFace.WALL).setValue(FACING, clickedFace);
        };
        return ProperWaterloggedBlock.withWater(level, state, pos).setValue(POWERED, hasPower(level, pos, false));
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighbourState, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (!state.getValue(WATERLOGGED)) {
            return state;
        }

        level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return state;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType pathComputationType) {
        return false;
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block otherBlock, BlockPos neighbourPos, boolean isMoving) {
        super.neighborChanged(state, level, pos, otherBlock, neighbourPos, isMoving);
        if (!(level instanceof ServerLevel server)) {
            return;
        }

        if (!isSupportUnavailable(server, getAttachedTankPos(state, pos)) && !canSurvive(state, server, pos)) {
            server.destroyBlock(pos, true);
            return;
        }

        updatePower(state, server, pos);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        updatePower(state, level, pos);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (!(level instanceof ServerLevel server) || level.restoringBlockSnapshots && WrenchRemoval.capturingAt(level, pos) != null) {
            return;
        }

        BlockPos tankPos = getAttachedTankPos(state, pos);
        Direction activeFace = isActive(state) ? getFacing(state) : null;
        if (!oldState.is(this)) {
            if (!server.isAreaLoaded(pos, SIGNAL_RADIUS)) {
                server.scheduleTick(pos, this, SIGNAL_RECHECK_TICKS);
            }
            BoilerSteamOutletUpdates.request(server, tankPos, activeFace);
            return;
        }

        boolean powerChanged = state.getValue(POWERED) != oldState.getValue(POWERED);
        boolean facingChanged = getFacing(state) != getFacing(oldState);
        if (!powerChanged && !facingChanged) {
            return;
        }

        if (powerChanged && state.getValue(POWERED) && level.getBlockEntity(pos) instanceof BoilerSteamOutletBlockEntity outlet) {
            outlet.stopProduction();
        }

        server.invalidateCapabilities(pos);
        if (facingChanged) {
            BlockPos oldTankPos = getAttachedTankPos(oldState, pos);
            FluidTankBlockEntity oldTank = BoilerSteamOutletIntegration.findControllerTank(server, oldTankPos);
            if (oldTank == null || oldTank != BoilerSteamOutletIntegration.findControllerTank(server, tankPos)) {
                BoilerSteamOutletUpdates.request(server, oldTankPos, null);
            }
        }
        BoilerSteamOutletUpdates.request(server, tankPos, activeFace);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (level instanceof ServerLevel server && !state.is(newState.getBlock())) {
            BlockPos tankPos = getAttachedTankPos(state, pos);
            WrenchRemoval.afterBlockRemoval(level, pos, () -> BoilerSteamOutletUpdates.request(server, tankPos, null));
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        return WrenchRemoval.pickUp(context, state);
    }

    @Override
    public FluidState getFluidState(BlockState state) {
        if (!state.getValue(WATERLOGGED)) {
            return Fluids.EMPTY.defaultFluidState();
        }

        return Fluids.WATER.getSource(false);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return CCBShapes.BOILER_STEAM_OUTLET.get(getFacing(state));
    }

    @Override
    public Class<BoilerSteamOutletBlockEntity> getBlockEntityClass() {
        return BoilerSteamOutletBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends BoilerSteamOutletBlockEntity> getBlockEntityType() {
        return CCBBlockEntities.BOILER_STEAM_OUTLET.get();
    }
}
