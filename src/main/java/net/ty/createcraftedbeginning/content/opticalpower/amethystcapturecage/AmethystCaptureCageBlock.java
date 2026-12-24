package net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.Tags.Items;
import net.ty.createcraftedbeginning.advancement.CCBAdvancementBehaviour;
import net.ty.createcraftedbeginning.foundation.block.CreativeWrenchPickup;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AmethystCaptureCageBlock extends TransparentBlock implements IBE<AmethystCaptureCageBlockEntity>, IWrenchable {
    public AmethystCaptureCageBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends TransparentBlock> codec() {
        return simpleCodec(AmethystCaptureCageBlock::new);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity entity, ItemStack stack) {
        super.setPlacedBy(level, pos, state, entity, stack);
        CCBAdvancementBehaviour.setPlacedBy(level, pos, entity);
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING, rotation.rotate(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING, mirror.mirror(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    @Override
    public Class<AmethystCaptureCageBlockEntity> getBlockEntityClass() {
        return AmethystCaptureCageBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends AmethystCaptureCageBlockEntity> getBlockEntityType() {
        return CCBBlockEntities.AMETHYST_CAPTURE_CAGE.get();
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof AmethystCaptureCageBlockEntity cage)) {
            return;
        }

        cage.tickBurn(level);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.isSecondaryUseActive() || stack.is(Items.TOOLS_WRENCH) || stack.getItem() instanceof AmethystCaptureCageItem) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        if (player.isSpectator() || !level.mayInteract(player, pos) || !player.mayUseItemAt(pos, hit.getDirection(), stack) || !(level.getBlockEntity(pos) instanceof AmethystCaptureCageBlockEntity cage)) {
            return ItemInteractionResult.FAIL;
        }

        if (stack.isEmpty()) {
            ItemStack taken = cage.inventory.takeByHand(level.isClientSide);
            if (taken.isEmpty()) {
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            }

            if (!level.isClientSide) {
                player.setItemInHand(hand, taken);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        ItemStack remaining = cage.inventory.insertItem(0, stack, level.isClientSide);
        if (remaining.getCount() == stack.getCount()) {
            return ItemInteractionResult.CONSUME_PARTIAL;
        }

        if (!level.isClientSide && !player.getAbilities().instabuild) {
            player.setItemInHand(hand, remaining);
        }
        AmethystCaptureCageItem.awardCapture(player, null);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return InteractionResult.FAIL;
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !player.isCreative()) {
            return IWrenchable.super.onSneakWrenched(state, context);
        }

        CreativeWrenchPickup.pickUp(state, context, player, entity -> AmethystCaptureCageItem.isFilled(entity.components()));
        return InteractionResult.SUCCESS;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && level.getBlockEntity(pos) instanceof AmethystCaptureCageBlockEntity cage && AmethystCaptureCageItem.isFilled(cage.components())) {
            ItemStack drop = new ItemStack(this);
            drop.applyComponents(cage.collectComponents());
            popResource(level, pos, drop);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
}
