package net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer.management.ChunkStabilizerMenu;
import net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork.LoadingNetworkSavedData;
import net.ty.createcraftedbeginning.foundation.block.WrenchRemoval;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class ChunkStabilizerBlock extends Block implements IBE<ChunkStabilizerBlockEntity>, IWrenchable {
    public ChunkStabilizerBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof ChunkStabilizerBlockEntity loader) || ChunkStabilizerNetwork.antenna(loader) == null) {
            return InteractionResult.PASS;
        }

        if (player instanceof ServerPlayer serverPlayer) {
            ChunkStabilizerMenu.open(loader, serverPlayer);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel) {
            BlockPos target = pos.immutable();
            WrenchRemoval.afterBlockRemoval(serverLevel, target, () -> {
                ChunkStabilizerBlockEntity remaining = serverLevel.isLoaded(target) && serverLevel.getBlockState(target).is(this) && serverLevel.getBlockEntity(target) instanceof ChunkStabilizerBlockEntity loader ? loader : null;
                if (remaining == null || !remaining.isLoadingActive()) {
                    ChunkStabilizerTickets.setForced(serverLevel, target, false);
                }
                LoadingNetworkSavedData.get(serverLevel).removeLoaderExcept(GlobalPos.of(serverLevel.dimension(), target), remaining == null ? null : remaining.networkNodeId());
            });
        }
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        if (!level.isClientSide) {
            withBlockEntityDo(level, context.getClickedPos(), ChunkStabilizerBlockEntity::toggleShowOutline);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        return WrenchRemoval.pickUp(context, state);
    }

    @Override
    public Class<ChunkStabilizerBlockEntity> getBlockEntityClass() {
        return ChunkStabilizerBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ChunkStabilizerBlockEntity> getBlockEntityType() {
        return CCBBlockEntities.CHUNK_STABILIZER.get();
    }
}
