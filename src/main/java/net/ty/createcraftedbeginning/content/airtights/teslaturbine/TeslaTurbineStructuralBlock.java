package net.ty.createcraftedbeginning.content.airtights.teslaturbine;

import com.simibubi.create.api.equipment.goggles.IProxyHoveringInformation;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.createmod.catnip.lang.Lang;
import net.createmod.catnip.placement.IPlacementHelper;
import net.createmod.catnip.placement.PlacementHelpers;
import net.createmod.catnip.placement.PlacementOffset;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.content.airtights.teslaturbine.TeslaTurbineGeometry.NozzlePort;
import net.ty.createcraftedbeginning.foundation.block.BoundaryConnectedBlock;
import net.ty.createcraftedbeginning.foundation.block.CCBShapes;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import net.ty.createcraftedbeginning.registry.CCBItems;
import org.jetbrains.annotations.Contract;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class TeslaTurbineStructuralBlock extends RotatedPillarBlock implements IWrenchable, SimpleWaterloggedBlock, IProxyHoveringInformation, BoundaryConnectedBlock {
    public static final EnumProperty<TeslaTurbineStructuralPosition> STRUCTURAL_POSITION = EnumProperty.create("structural_position", TeslaTurbineStructuralPosition.class);
    private static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final int PLACEMENT_HELPER_ID = PlacementHelpers.register(new NozzlePlacementHelper());

    public TeslaTurbineStructuralBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(WATERLOGGED, false).setValue(STRUCTURAL_POSITION, TeslaTurbineStructuralPosition.TOP_MID));
    }

    public static BlockPos getMaster(BlockPos pos, BlockState state) {
        TeslaTurbineStructuralPosition structuralPosition = state.getValue(STRUCTURAL_POSITION);
        int u = structuralPosition.u;
        int v = structuralPosition.v;
        BlockPos structureOffset = switch (state.getValue(AXIS)) {
            case X -> new BlockPos(0, v, u);
            case Z -> new BlockPos(u, v, 0);
            default -> new BlockPos(u, 0, v);
        };
        return pos.subtract(structureOffset);
    }

    private static BlockState transformPosition(BlockState state, BlockState transformed, Mirror mirror, Rotation rotation) {
        BlockPos offset = StructureTemplate.transform(getMaster(BlockPos.ZERO, state).multiply(-1), mirror, rotation, BlockPos.ZERO);
        Axis axis = transformed.getValue(AXIS);
        int u = axis == Axis.X ? offset.getZ() : offset.getX();
        int v = axis == Axis.Y ? offset.getZ() : offset.getY();
        return transformed.setValue(STRUCTURAL_POSITION, TeslaTurbineStructuralPosition.fromOffset(u, v));
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return transformPosition(state, super.rotate(state, rotation), Mirror.NONE, rotation);
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return transformPosition(state, state, mirror, Rotation.NONE);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        BlockPos clickedPos = context.getClickedPos();
        Level level = context.getLevel();
        BlockPos masterPos = getMaster(clickedPos, state);
        if (!level.isLoaded(masterPos)) {
            return InteractionResult.FAIL;
        }
        if (!stillValid(level, clickedPos, state)) {
            return IWrenchable.super.onSneakWrenched(state, context);
        }

        BlockHitResult hit = new BlockHitResult(context.getClickLocation(), context.getClickedFace(), masterPos, context.isInside());
        UseOnContext masterContext = new UseOnContext(level, context.getPlayer(), context.getHand(), context.getItemInHand(), hit);
        return IWrenchable.super.onSneakWrenched(level.getBlockState(masterPos), masterContext);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return new ItemStack(CCBBlocks.TESLA_TURBINE_BLOCK);
    }

    @Override
    public boolean addLandingEffects(BlockState blockState1, ServerLevel level, BlockPos pos, BlockState blockState2, LivingEntity entity, int numberOfParticles) {
        return true;
    }

    @Override
    public PushReaction getPistonPushReaction(BlockState state) {
        return PushReaction.BLOCK;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!stillValid(level, pos, state)) {
            return super.playerWillDestroy(level, pos, state, player);
        }

        BlockPos masterPos = getMaster(pos, state);
        level.destroyBlockProgress(masterPos.hashCode(), masterPos, -1);
        if (level.isClientSide || !player.isCreative()) {
            return super.playerWillDestroy(level, pos, state, player);
        }

        level.destroyBlock(masterPos, false);
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(WATERLOGGED).add(STRUCTURAL_POSITION);
        super.createBlockStateDefinition(builder);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor accessor, BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(WATERLOGGED)) {
            accessor.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(accessor));
        }
        if (!stillValid(accessor, pos, state)) {
            if (!(accessor instanceof Level level) || level.isClientSide) {
                return state;
            }

            if (!level.getBlockTicks().hasScheduledTick(pos, this)) {
                level.scheduleTick(pos, this, 1);
            }
            return state;
        }

        BlockPos masterPos = getMaster(pos, state);
        if (accessor.getBlockTicks().hasScheduledTick(masterPos, CCBBlocks.TESLA_TURBINE_BLOCK.get())) {
            return state;
        }

        accessor.scheduleTick(masterPos, CCBBlocks.TESLA_TURBINE_BLOCK.get(), 1);
        return state;
    }

    @Override
    public void onBlockStateChange(LevelReader reader, BlockPos pos, BlockState oldState, BlockState newState) {
        super.onBlockStateChange(reader, pos, oldState, newState);
        if (!(reader instanceof ServerLevel level) || oldState.is(this) && oldState.getValue(AXIS) == newState.getValue(AXIS) && oldState.getValue(STRUCTURAL_POSITION) == newState.getValue(STRUCTURAL_POSITION)) {
            return;
        }

        level.invalidateCapabilities(pos);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!newState.is(this) && level instanceof ServerLevel server) {
            server.invalidateCapabilities(pos);
        }
        if (moving || level.isClientSide || level.restoringBlockSnapshots || state.is(newState.getBlock()) || !stillValid(level, pos, state)) {
            return;
        }

        level.destroyBlock(getMaster(pos, state), true);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (stack.is(CCBItems.TESLA_TURBINE_ROTOR)) {
            BlockPos masterPos = getMaster(pos, state);
            if (!level.isLoaded(masterPos)) {
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            }

            BlockState masterState = level.getBlockState(masterPos);
            if (!(masterState.getBlock() instanceof TeslaTurbineBlock) || masterState.getValue(TeslaTurbineBlock.AXIS) != state.getValue(AXIS)) {
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            }

            return TeslaTurbineBlock.tryInstallRotor(stack, masterState, level, masterPos, player);
        }

        IPlacementHelper placementHelper = PlacementHelpers.get(PLACEMENT_HELPER_ID);
        if (!placementHelper.matchesItem(stack)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        PlacementOffset offset = placementHelper.getOffset(player, level, state, pos, hitResult);
        return offset.placeInWorld(level, (BlockItem) stack.getItem(), player, hand, hitResult);
    }

    @Override
    public FluidState getFluidState(BlockState state) {
        if (!state.getValue(WATERLOGGED)) {
            return Fluids.EMPTY.defaultFluidState();
        }

        return Fluids.WATER.defaultFluidState();
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return CCBShapes.TESLA_TURBINE.get(state.getValue(BlockStateProperties.AXIS));
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!level.isLoaded(getMaster(pos, state))) {
            level.scheduleTick(pos, this, TeslaTurbineBlock.STRUCTURE_LOAD_RETRY_TICKS);
            return;
        }
        if (stillValid(level, pos, state)) {
            return;
        }

        level.destroyBlock(pos, false);
    }

    @Override
    public BlockPos getInformationSource(Level level, BlockPos pos, BlockState state) {
        if (!stillValid(level, pos, state)) {
            return pos;
        }

        return getMaster(pos, state);
    }

    public boolean stillValid(BlockGetter level, BlockPos pos, BlockState state) {
        if (!state.is(this)) {
            return false;
        }

        BlockPos masterPos = getMaster(pos, state);
        if (level instanceof Level world && !world.isLoaded(masterPos)) {
            return false;
        }

        BlockState masterState = level.getBlockState(masterPos);
        return masterState.getBlock() instanceof TeslaTurbineBlock && masterState.getValue(TeslaTurbineBlock.AXIS) == state.getValue(AXIS);
    }

    public enum TeslaTurbineStructuralPosition implements StringRepresentable {
        TOP_LEFT(-1, 1),
        TOP_MID(0, 1),
        TOP_RIGHT(1, 1),
        MID_LEFT(-1, 0),
        MID_RIGHT(1, 0),
        BOTTOM_LEFT(-1, -1),
        BOTTOM_MID(0, -1),
        BOTTOM_RIGHT(1, -1);

        private final int u;
        private final int v;

        TeslaTurbineStructuralPosition(int u, int v) {
            this.u = u;
            this.v = v;
        }

        @Contract(pure = true)
        public static boolean isMid(TeslaTurbineStructuralPosition position) {
            return position.u == 0 || position.v == 0;
        }

        public static Set<Direction> getPossiblePosition(TeslaTurbineStructuralPosition position, Axis axis) {
            Set<Direction> directions = new HashSet<>();
            int u = position.u;
            int v = position.v;
            if (axis == Axis.X) {
                directions.add(u > 0 ? Direction.SOUTH : Direction.NORTH);
                directions.add(v > 0 ? Direction.UP : Direction.DOWN);
            }
            else if (axis == Axis.Z) {
                directions.add(u > 0 ? Direction.EAST : Direction.WEST);
                directions.add(v > 0 ? Direction.UP : Direction.DOWN);
            }
            else {
                directions.add(u > 0 ? Direction.EAST : Direction.WEST);
                directions.add(v > 0 ? Direction.SOUTH : Direction.NORTH);
            }
            return directions;
        }

        static TeslaTurbineStructuralPosition fromOffset(int u, int v) {
            for (TeslaTurbineStructuralPosition position : values()) {
                if (position.u == u && position.v == v) {
                    return position;
                }
            }

            return TOP_MID;
        }

        @Override
        public String getSerializedName() {
            return Lang.asId(name());
        }

        BlockPos getWorldPosition(BlockPos center, Axis axis) {
            return TeslaTurbineGeometry.calculateStructurePos(center, axis, u, v);
        }
    }

    private static class NozzlePlacementHelper implements IPlacementHelper {

        @Contract(pure = true)
        @Override
        public Predicate<ItemStack> getItemPredicate() {
            return CCBBlocks.TESLA_TURBINE_NOZZLE_BLOCK::isIn;
        }

        @Contract(pure = true)
        @Override
        public Predicate<BlockState> getStatePredicate() {
            return state -> state.getBlock() instanceof TeslaTurbineStructuralBlock;
        }

        @Override
        public PlacementOffset getOffset(Player player, Level level, BlockState state, BlockPos pos, BlockHitResult ray) {
            BlockPos masterPos = getMaster(pos, state);
            Axis axis = state.getValue(BlockStateProperties.AXIS);
            BlockPos nearestNozzlePos = null;
            NozzlePort nearestPort = null;
            double nearestDistanceSqr = Double.MAX_VALUE;
            Vec3 hitLocation = ray.getLocation();
            for (NozzlePort port : TeslaTurbineGeometry.getNozzlePorts()) {
                BlockPos candidatePos = port.getWorldPosition(masterPos, axis);
                if (!level.isLoaded(candidatePos) || !level.getBlockState(candidatePos).canBeReplaced()) {
                    continue;
                }

                Direction candidateFacing = port.getOutwardDirection(axis);
                if (TeslaTurbineNozzleBlock.isInvalidPlacement(level, candidateFacing.getOpposite(), candidatePos)) {
                    continue;
                }

                double distanceSqr = candidatePos.distToCenterSqr(hitLocation);
                if (!(distanceSqr < nearestDistanceSqr)) {
                    continue;
                }

                nearestDistanceSqr = distanceSqr;
                nearestNozzlePos = candidatePos;
                nearestPort = port;
            }
            if (nearestNozzlePos == null) {
                return PlacementOffset.fail();
            }

            Direction nozzleFacing = nearestPort.getOutwardDirection(axis);
            boolean isClockwise = nearestPort.clockwise();
            return PlacementOffset.success(nearestNozzlePos, ignoredState -> CCBBlocks.TESLA_TURBINE_NOZZLE_BLOCK.get().defaultBlockState().setValue(TeslaTurbineNozzleBlock.FACING, nozzleFacing).setValue(TeslaTurbineNozzleBlock.CLOCKWISE, isClockwise));
        }
    }
}
