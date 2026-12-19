package net.ty.createcraftedbeginning.content.magmacubeburner;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.ty.createcraftedbeginning.foundation.block.CCBShapes;
import net.ty.createcraftedbeginning.foundation.block.StockKeeperInteraction;
import net.ty.createcraftedbeginning.foundation.block.WrenchRemoval;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class MagmaCubeBurnerBlock extends HorizontalDirectionalBlock implements IBE<MagmaCubeBurnerBlockEntity>, IWrenchable {
    static final int EVENT_BURNING_BURST = 1;
    private static final int HEATED_COMPARATOR_SIGNAL = 5;
    private static final int SUPERHEATED_COMPARATOR_SIGNAL = 15;

    public MagmaCubeBurnerBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(BlazeBurnerBlock.HEAT_LEVEL, HeatLevel.SMOULDERING));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(MagmaCubeBurnerBlock::new);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockState getRotatedBlockState(BlockState originalState, Direction targetedFace) {
        return originalState.setValue(FACING, originalState.getValue(FACING).getClockWise());
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        return WrenchRemoval.pickUp(context, state);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        if (level.isClientSide) {
            return;
        }

        BlockPos heatedPos = pos.above();
        if (!level.isLoaded(heatedPos)) {
            return;
        }

        BlockEntity heatedBlockEntity = level.getBlockEntity(heatedPos);
        if (!(heatedBlockEntity instanceof BasinBlockEntity basin)) {
            return;
        }

        basin.notifyChangeOfContents();
    }

    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int eventId, int eventData) {
        if (eventId != EVENT_BURNING_BURST) {
            return super.triggerEvent(state, level, pos, eventId, eventData);
        }

        if (level.isClientSide && level.getBlockEntity(pos) instanceof MagmaCubeBurnerBlockEntity burner) {
            burner.spawnParticleBurst(HeatLevel.byIndex(eventData));
        }
        return true;
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(10) != 0) {
            return;
        }

        level.playLocalSound(pos.getX() + 0.5f, pos.getY() + 0.5f, pos.getZ() + 0.5f, SoundEvents.MAGMA_CUBE_SQUISH_SMALL, SoundSource.BLOCKS, 0.1f, random.nextFloat() * 0.7f + 0.6f, false);
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(FACING, BlazeBurnerBlock.HEAT_LEVEL);
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return switch (state.getValue(BlazeBurnerBlock.HEAT_LEVEL)) {
            case KINDLED -> HEATED_COMPARATOR_SIGNAL;
            case SEETHING -> SUPERHEATED_COMPARATOR_SIGNAL;
            default -> 0;
        };
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return CCBShapes.COOLER_BLOCK_SHAPE;
    }

    @Override
    public Class<MagmaCubeBurnerBlockEntity> getBlockEntityClass() {
        return MagmaCubeBurnerBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends MagmaCubeBurnerBlockEntity> getBlockEntityType() {
        return CCBBlockEntities.MAGMA_CUBE_BURNER.get();
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (context == CollisionContext.empty()) {
            return CCBShapes.COOLER_BLOCK_SPECIAL_COLLISION_SHAPE;
        }

        return getShape(state, level, pos, context);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof MagmaCubeBurnerBlockEntity burner)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        boolean automatic = player instanceof FakePlayer;
        if (!automatic && AllItems.GOGGLES.isIn(stack)) {
            if (!level.isClientSide) {
                burner.setGoggles(true);
            }
            return ItemInteractionResult.SUCCESS;
        }

        if (!automatic && StockKeeperInteraction.tryInteract(player, level, pos)) {
            return ItemInteractionResult.SUCCESS;
        }

        if (stack.isEmpty() && burner.hasGoggles()) {
            if (!level.isClientSide) {
                burner.setGoggles(false);
            }
            return ItemInteractionResult.SUCCESS;
        }

        if (AllItems.CREATIVE_BLAZE_CAKE.isIn(stack)) {
            burner.cycleCreative();
            return ItemInteractionResult.SUCCESS;
        }

        MagmaCubeBurnerFuel fuel = MagmaCubeBurnerFuel.resolve(level, stack);
        if (fuel == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        if (!burner.feed(fuel, automatic, false)) {
            return ItemInteractionResult.CONSUME;
        }

        if (level.isClientSide || player.isCreative()) {
            return ItemInteractionResult.SUCCESS;
        }

        stack.shrink(1);
        ItemStack remainder = fuel.remainder();
        if (stack.isEmpty()) {
            player.setItemInHand(hand, remainder);
        }
        else if (!remainder.isEmpty() && !player.getInventory().add(remainder)) {
            player.drop(remainder, false);
        }
        return ItemInteractionResult.SUCCESS;
    }
}
