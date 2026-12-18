package net.ty.createcraftedbeginning.content.airtights.teslaturbine;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import com.simibubi.create.foundation.block.ProperWaterloggedBlock;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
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
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.advancement.CCBAdvancementBehaviour;
import net.ty.createcraftedbeginning.content.airtights.schematic.AirtightSchematicPlacement;
import net.ty.createcraftedbeginning.content.airtights.teslaturbine.TeslaTurbineGeometry.NozzlePort;
import net.ty.createcraftedbeginning.content.airtights.teslaturbine.TeslaTurbineStructuralBlock.TeslaTurbineStructuralPosition;
import net.ty.createcraftedbeginning.foundation.block.CCBShapes;
import net.ty.createcraftedbeginning.foundation.block.WrenchRemoval;
import net.ty.createcraftedbeginning.gas.network.GasConnectable;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class TeslaTurbineNozzleBlock extends DirectionalBlock implements IBE<TeslaTurbineNozzleBlockEntity>, SimpleWaterloggedBlock, IWrenchable, GasConnectable {
    public static final BooleanProperty CLOCKWISE = BooleanProperty.create("clockwise");

    private static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final int UNLOADED_SUPPORT_RETRY_TICKS = 20;

    public TeslaTurbineNozzleBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(WATERLOGGED, false).setValue(CLOCKWISE, false));
    }

    public static boolean isInvalidPlacement(BlockGetter level, Direction inwardDirection, BlockPos nozzlePos) {
        return findPort(level, inwardDirection, nozzlePos) == null;
    }

    @Internal
    public static boolean hasSchematicSupport(Level level, BlockPos nozzle, Direction facing) {
        Direction inward = facing.getOpposite();
        BlockPos support = nozzle.relative(inward);
        if (!AirtightSchematicPlacement.isAccessible(level, support)) {
            return false;
        }

        BlockState shell = level.getBlockState(support);
        if (!(shell.getBlock() instanceof TeslaTurbineStructuralBlock) || findPort(level, inward, nozzle) == null) {
            return false;
        }

        BlockPos center = TeslaTurbineStructuralBlock.getMaster(support, shell);
        if (!AirtightSchematicPlacement.isAccessible(level, center)) {
            return false;
        }

        BlockState core = level.getBlockState(center);
        return core.getBlock() instanceof TeslaTurbineBlock turbine && core.getValue(TeslaTurbineBlock.AXIS) == shell.getValue(TeslaTurbineStructuralBlock.AXIS) && turbine.hasCompleteSchematicStructure(level, center, core);
    }

    static @Nullable NozzlePort findPort(BlockGetter level, Direction inwardDirection, BlockPos nozzlePos) {
        return inspectMount(level, inwardDirection, nozzlePos).port();
    }

    private static MountCheck inspectMount(BlockGetter level, Direction inwardDirection, BlockPos nozzlePos) {
        BlockPos structurePos = nozzlePos.relative(inwardDirection);
        if (level instanceof Level world && !world.isLoaded(structurePos)) {
            return MountCheck.UNLOADED;
        }

        BlockState structureState = level.getBlockState(structurePos);
        if (!(structureState.getBlock() instanceof TeslaTurbineStructuralBlock)) {
            return MountCheck.INVALID;
        }

        Axis structureAxis = structureState.getValue(TeslaTurbineStructuralBlock.AXIS);
        if (structureAxis == inwardDirection.getAxis()) {
            return MountCheck.INVALID;
        }

        TeslaTurbineStructuralPosition structurePosition = structureState.getValue(TeslaTurbineStructuralBlock.STRUCTURAL_POSITION);
        if (TeslaTurbineStructuralPosition.isMid(structurePosition)) {
            return MountCheck.INVALID;
        }

        BlockPos masterPos = TeslaTurbineStructuralBlock.getMaster(structurePos, structureState);
        NozzlePort port = TeslaTurbineGeometry.findNozzlePort(masterPos, structureAxis, nozzlePos);
        if (port == null) {
            return MountCheck.INVALID;
        }

        BlockPos other = port.getOtherCornerPort(masterPos, structureAxis);
        if (level instanceof Level world && !world.isLoaded(other)) {
            return MountCheck.UNLOADED;
        }
        if (level.getBlockState(other).getBlock() instanceof TeslaTurbineNozzleBlock) {
            return MountCheck.INVALID;
        }

        return new MountCheck(port, false);
    }

    @Override
    public boolean canConnectOnFace(BlockPos currentPos, BlockState currentState, Direction localFace) {
        return localFace == currentState.getValue(FACING);
    }

    @Override
    public boolean canAttachAirtightHatch(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis().isHorizontal() && canConnectOnFace(pos, state, face);
    }

    @Override
    public boolean requiresLiveGasHandler() {
        return true;
    }

    @Override
    protected MapCodec<? extends DirectionalBlock> codec() {
        return simpleCodec(TeslaTurbineNozzleBlock::new);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        return WrenchRemoval.pickUp(context, state);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState placementState = super.getStateForPlacement(context);
        if (placementState == null) {
            return null;
        }

        Level level = context.getLevel();
        Direction inwardDirection = context.getClickedFace().getOpposite();
        BlockPos nozzlePos = context.getClickedPos();
        NozzlePort port = findPort(level, inwardDirection, nozzlePos);
        if (port == null) {
            return null;
        }

        Player player = context.getPlayer();
        if (player != null && player.isShiftKeyDown()) {
            return null;
        }

        return ProperWaterloggedBlock.withWater(level, placementState.setValue(FACING, inwardDirection.getOpposite()).setValue(CLOCKWISE, port.clockwise()), nozzlePos);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity entity, ItemStack stack) {
        super.setPlacedBy(level, pos, state, entity, stack);
        CCBAdvancementBehaviour.setPlacedBy(level, pos, entity);
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(FACING, WATERLOGGED, CLOCKWISE);
        super.createBlockStateDefinition(builder);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        if (direction == state.getValue(FACING).getOpposite() && level instanceof Level concreteLevel) {
            withBlockEntityDo(concreteLevel, pos, TeslaTurbineNozzleBlockEntity::invalidateConnection);
            scheduleValidation(concreteLevel, pos);
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moving) {
        super.onPlace(state, level, pos, oldState, moving);
        if (state.is(oldState.getBlock()) && state.getValue(FACING) == oldState.getValue(FACING) && state.getValue(CLOCKWISE) == oldState.getValue(CLOCKWISE)) {
            return;
        }

        scheduleValidation(level, pos);
    }

    @Override
    public void onBlockStateChange(LevelReader level, BlockPos pos, BlockState oldState, BlockState newState) {
        super.onBlockStateChange(level, pos, oldState, newState);
        if (!oldState.is(this) || oldState.getValue(FACING) == newState.getValue(FACING)) {
            return;
        }

        if (!(level.getBlockEntity(pos) instanceof TeslaTurbineNozzleBlockEntity nozzle)) {
            return;
        }

        nozzle.invalidateConnection();
    }

    @Override
    public FluidState getFluidState(BlockState state) {
        if (!state.getValue(WATERLOGGED)) {
            return Fluids.EMPTY.defaultFluidState();
        }

        return Fluids.WATER.defaultFluidState();
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter worldIn, BlockPos pos, CollisionContext context) {
        Direction facing = state.getValue(FACING);
        if (facing.getAxis() == Axis.Y) {
            return CCBShapes.TESLA_TURBINE_NOZZLE_VERTICAL.get(facing);
        }

        return CCBShapes.TESLA_TURBINE_NOZZLE.get(facing);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        Direction inwardDirection = state.getValue(FACING).getOpposite();
        MountCheck mount = inspectMount(level, inwardDirection, pos);
        if (mount.pending()) {
            level.scheduleTick(pos, this, UNLOADED_SUPPORT_RETRY_TICKS);
            return;
        }

        NozzlePort port = mount.port();
        if (port == null) {
            level.destroyBlock(pos, true);
            return;
        }

        if (state.getValue(CLOCKWISE) == port.clockwise()) {
            return;
        }

        level.setBlockAndUpdate(pos, state.setValue(CLOCKWISE, port.clockwise()));
    }

    @Override
    public Class<TeslaTurbineNozzleBlockEntity> getBlockEntityClass() {
        return TeslaTurbineNozzleBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends TeslaTurbineNozzleBlockEntity> getBlockEntityType() {
        return CCBBlockEntities.TESLA_TURBINE_NOZZLE.get();
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        return null;
    }

    private void scheduleValidation(Level level, BlockPos nozzlePos) {
        if (level.isClientSide || level.getBlockTicks().hasScheduledTick(nozzlePos, this)) {
            return;
        }

        level.scheduleTick(nozzlePos, this, 1);
    }

    private record MountCheck(@Nullable NozzlePort port, boolean pending) {
        private static final MountCheck INVALID = new MountCheck(null, false);
        private static final MountCheck UNLOADED = new MountCheck(null, true);
    }
}
