package net.ty.createcraftedbeginning.content.airtights.teslaturbine;

import com.simibubi.create.AllItems;
import com.simibubi.create.api.schematic.requirement.SpecialBlockItemRequirement;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.ItemUseType;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.StackRequirement;
import com.simibubi.create.foundation.block.IBE;
import com.simibubi.create.foundation.block.ProperWaterloggedBlock;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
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
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.ty.createcraftedbeginning.advancement.CCBAdvancementBehaviour;
import net.ty.createcraftedbeginning.content.airtights.schematic.AirtightSchematicPlacement;
import net.ty.createcraftedbeginning.content.airtights.schematic.SchematicMachine;
import net.ty.createcraftedbeginning.content.airtights.teslaturbine.TeslaTurbineStructuralBlock.TeslaTurbineStructuralPosition;
import net.ty.createcraftedbeginning.foundation.block.CCBShapes;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import net.ty.createcraftedbeginning.registry.CCBItems;
import net.ty.createcraftedbeginning.registry.CCBSoundEvents;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class TeslaTurbineBlock extends RotatedPillarKineticBlock implements IBE<TeslaTurbineBlockEntity>, SimpleWaterloggedBlock, SpecialBlockItemRequirement, SchematicMachine {
    private static final int MAX_ROTORS = 8;
    public static final int MAX_LEVEL = 16;
    public static final int BASE_ROTATION_SPEED = 16;
    public static final int BASE_STRESS_CAPACITY = 4096;
    public static final IntegerProperty ROTOR = IntegerProperty.create("rotor", 0, MAX_ROTORS);
    private static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    public TeslaTurbineBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(WATERLOGGED, false).setValue(ROTOR, 0));
    }

    static ItemInteractionResult tryInstallRotor(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player) {
        int rotorCount = state.getValue(ROTOR);
        if (rotorCount >= MAX_ROTORS) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }

        level.setBlockAndUpdate(pos, state.setValue(ROTOR, rotorCount + 1));
        CCBSoundEvents.ROTOR_ADDED.playOnServer(level, pos, 1, 1);
        if (!player.isCreative()) {
            stack.shrink(1);
        }
        return ItemInteractionResult.SUCCESS;
    }

    private static @Nullable BlockPos findStructureConflict(Level level, BlockPos center, Axis axis, boolean allowUnformed) {
        for (int u = -1; u <= 1; u++) {
            for (int v = -1; v <= 1; v++) {
                if (u == 0 && v == 0) {
                    continue;
                }

                BlockPos part = TeslaTurbineGeometry.calculateStructurePos(center, axis, u, v);
                if (!AirtightSchematicPlacement.isAccessible(level, part)) {
                    return part;
                }

                BlockState actual = level.getBlockState(part);
                if ((allowUnformed && actual.canBeReplaced()) || matchesStructure(actual, axis, TeslaTurbineStructuralPosition.fromOffset(u, v))) {
                    continue;
                }

                return part;
            }
        }
        return null;
    }

    private static boolean matchesStructure(BlockState state, Axis axis, TeslaTurbineStructuralPosition position) {
        return state.getBlock() instanceof TeslaTurbineStructuralBlock && state.getValue(AXIS) == axis && state.getValue(TeslaTurbineStructuralBlock.STRUCTURAL_POSITION) == position;
    }

    @Override
    public @Nullable BlockPos findSchematicObstruction(Level level, BlockPos pos, BlockState state) {
        return findStructureConflict(level, pos, state.getValue(AXIS), true);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return InteractionResult.PASS;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (level.getBlockTicks().hasScheduledTick(pos, this)) {
            return;
        }

        level.scheduleTick(pos, this, 1);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (state.is(newState.getBlock())) {
            return;
        }

        if (isMoving) {
            level.removeBlockEntity(pos);
            return;
        }

        super.onRemove(state, level, pos, newState, false);
        if (level.isClientSide) {
            return;
        }

        Axis axis = state.getValue(AXIS);
        for (int u = -1; u <= 1; u++) {
            for (int v = -1; v <= 1; v++) {
                if (u == 0 && v == 0) {
                    continue;
                }

                BlockPos structuralPos = TeslaTurbineGeometry.calculateStructurePos(pos, axis, u, v);
                BlockState structuralState = level.getBlockState(structuralPos);
                if (!matchesStructure(structuralState, axis, TeslaTurbineStructuralPosition.fromOffset(u, v))) {
                    continue;
                }

                level.destroyBlock(structuralPos, false);
            }
        }
        int rotorCount = state.getValue(ROTOR);
        if (rotorCount == 0) {
            return;
        }

        ItemStack rotorStack = new ItemStack(CCBItems.TESLA_TURBINE_ROTOR.asItem(), rotorCount);
        Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, rotorStack);
    }

    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis() == getRotationAxis(state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity entity, ItemStack stack) {
        super.setPlacedBy(level, pos, state, entity, stack);
        CCBAdvancementBehaviour.setPlacedBy(level, pos, entity);
    }

    @Override
    public Axis getRotationAxis(BlockState state) {
        return state.getValue(AXIS);
    }

    @Override
    public Class<TeslaTurbineBlockEntity> getBlockEntityClass() {
        return TeslaTurbineBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends TeslaTurbineBlockEntity> getBlockEntityType() {
        return CCBBlockEntities.TESLA_TURBINE.get();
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
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        ItemStack heldItem = player.getItemInHand(hand);
        if (heldItem.is(CCBItems.TESLA_TURBINE_ROTOR)) {
            return tryInstallRotor(heldItem, state, level, pos, player);
        }

        int rotorCount = state.getValue(ROTOR);
        if (!heldItem.is(AllItems.WRENCH) || rotorCount == 0) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        level.setBlockAndUpdate(pos, state.setValue(ROTOR, rotorCount - 1));
        CCBSoundEvents.ROTOR_REMOVED.playOnServer(level, pos, 1, 1);
        if (player.isCreative()) {
            return ItemInteractionResult.SUCCESS;
        }

        ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(CCBItems.TESLA_TURBINE_ROTOR.asItem()));
        return ItemInteractionResult.SUCCESS;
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
        Axis axis = state.getValue(AXIS);
        for (int u = -1; u <= 1; u++) {
            for (int v = -1; v <= 1; v++) {
                if (u == 0 && v == 0) {
                    continue;
                }

                BlockPos structuralPos = TeslaTurbineGeometry.calculateStructurePos(pos, axis, u, v);
                TeslaTurbineStructuralPosition structuralPosition = TeslaTurbineStructuralPosition.fromOffset(u, v);
                BlockState structuralState = CCBBlocks.TESLA_TURBINE_STRUCTURAL_BLOCK.getDefaultState().setValue(TeslaTurbineStructuralBlock.AXIS, axis).setValue(TeslaTurbineStructuralBlock.STRUCTURAL_POSITION, structuralPosition);
                structuralState = ProperWaterloggedBlock.withWater(level, structuralState, structuralPos);

                BlockState existingState = level.getBlockState(structuralPos);
                if (!existingState.canBeReplaced()) {
                    if (!matchesStructure(existingState, axis, structuralPosition)) {
                        level.destroyBlock(pos, false);
                        return;
                    }

                    continue;
                }

                level.setBlockAndUpdate(structuralPos, structuralState);
            }
        }

        if (!(level.getBlockEntity(pos) instanceof TeslaTurbineBlockEntity turbine)) {
            return;
        }

        turbine.refreshStructure();
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(WATERLOGGED).add(ROTOR);
        super.createBlockStateDefinition(builder);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState placementState = super.getStateForPlacement(context);
        if (placementState == null) {
            return null;
        }

        Level level = context.getLevel();
        Axis axis = placementState.getValue(AXIS);
        BlockPos turbinePos = context.getClickedPos();
        for (int u = -1; u <= 1; u++) {
            for (int v = -1; v <= 1; v++) {
                if (u == 0 && v == 0) {
                    continue;
                }

                BlockPos structuralPos = TeslaTurbineGeometry.calculateStructurePos(turbinePos, axis, u, v);
                if (!level.getBlockState(structuralPos).canBeReplaced()) {
                    return null;
                }
            }
        }

        return ProperWaterloggedBlock.withWater(level, placementState, turbinePos);
    }

    @Override
    public ItemRequirement getRequiredItems(BlockState state, @Nullable BlockEntity blockEntity) {
        List<StackRequirement> requirements = new ArrayList<>();
        requirements.add(new StackRequirement(new ItemStack(asItem()), ItemUseType.CONSUME));
        int rotorCount = state.getValue(ROTOR);
        if (rotorCount <= 0) {
            return new ItemRequirement(requirements);
        }

        requirements.add(new StackRequirement(new ItemStack(CCBItems.TESLA_TURBINE_ROTOR.asItem(), rotorCount), ItemUseType.CONSUME));
        return new ItemRequirement(requirements);
    }

    @Internal
    public boolean hasCompleteSchematicStructure(Level level, BlockPos pos, BlockState state) {
        return findStructureConflict(level, pos, state.getValue(AXIS), false) == null;
    }

    public @Nullable Axis getAxisForPlacement(BlockPlaceContext context) {
        BlockState placementState = super.getStateForPlacement(context);
        if (placementState == null) {
            return null;
        }

        return placementState.getValue(AXIS);
    }
}
