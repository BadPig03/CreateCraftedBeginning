package net.ty.createcraftedbeginning.content.airtights.airtightpipe;

import com.simibubi.create.content.decoration.bracket.BracketedBlockEntityBehaviour;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent.BreakEvent;
import net.ty.createcraftedbeginning.foundation.block.WrenchRemoval;
import net.ty.createcraftedbeginning.gas.behaviour.GasTransportBehaviour;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AirtightPipeRemoval {
    private AirtightPipeRemoval() {
    }

    static InteractionResult wrench(UseOnContext context, BlockState state) {
        if (!(context.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }

        BlockPos pos = context.getClickedPos().immutable();
        Player player = context.getPlayer();
        BlockEntity original = level.getBlockEntity(pos);
        WrenchRemoval.captureTarget(context, level);
        BreakEvent event = new BreakEvent(level, pos, state, player);
        NeoForge.EVENT_BUS.post(event);
        if (event.isCanceled() || level.getBlockEntity(pos) != original || level.getBlockState(pos) != state) {
            return InteractionResult.SUCCESS;
        }

        List<ItemStack> drops = player == null || player.isCreative() ? List.of() : Block.getDrops(state, level, pos, original, player, context.getItemInHand());
        if (level.getBlockEntity(pos) != original || level.getBlockState(pos) != state) {
            return InteractionResult.SUCCESS;
        }

        boolean removed = WrenchRemoval.remove(context, level, () -> {
            if (player != null) {
                drops.forEach(player.getInventory()::placeItemBackInInventory);
            }
            state.spawnAfterBreak(level, pos, ItemStack.EMPTY, true);
            IWrenchable.playRemoveSound(level, pos);
        });
        if (!removed) {
            return InteractionResult.FAIL;
        }

        return InteractionResult.SUCCESS;
    }

    static void releaseContents(Level level, BlockPos pos) {
        if (!level.isClientSide) {
            GasTransportBehaviour transport = BlockEntityBehaviour.get(level, pos, GasTransportBehaviour.TYPE);
            if (transport != null) {
                WrenchRemoval.afterBlockRemoval(level, pos, transport::finalizePendingTransfersBeforeBlockRemoval);
            }
        }

        BracketedBlockEntityBehaviour bracket = BlockEntityBehaviour.get(level, pos, BracketedBlockEntityBehaviour.TYPE);
        if (bracket == null || !bracket.isBracketPresent()) {
            return;
        }

        BlockPos removedPos = pos.immutable();
        WrenchRemoval.afterBlockRemoval(level, removedPos, () -> {
            BlockState removed = bracket.removeBracket(true);
            if (removed == null) {
                return;
            }

            Block.popResource(level, removedPos, new ItemStack(removed.getBlock()));
        });
    }
}
