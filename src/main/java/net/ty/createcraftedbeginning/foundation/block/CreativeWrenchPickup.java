package net.ty.createcraftedbeginning.foundation.block;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent.BreakEvent;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class CreativeWrenchPickup {
    private CreativeWrenchPickup() {
    }

    public static void pickUp(BlockState state, UseOnContext context, Player player, Predicate<BlockEntity> hasContents) {
        if (!(context.getLevel() instanceof ServerLevel level)) {
            return;
        }

        BlockPos pos = context.getClickedPos();
        BlockEntity entity = level.getBlockEntity(pos);
        BreakEvent event = new BreakEvent(level, pos, state, player);
        NeoForge.EVENT_BUS.post(event);
        if (event.isCanceled() || level.getBlockEntity(pos) != entity || level.getBlockState(pos) != state) {
            return;
        }

        if (entity != null && hasContents.test(entity)) {
            Block.getDrops(state, level, pos, entity, player, context.getItemInHand()).forEach(player.getInventory()::placeItemBackInInventory);
        }
        state.spawnAfterBreak(level, pos, ItemStack.EMPTY, true);
        level.destroyBlock(pos, false);
        IWrenchable.playRemoveSound(level, pos);
    }
}
