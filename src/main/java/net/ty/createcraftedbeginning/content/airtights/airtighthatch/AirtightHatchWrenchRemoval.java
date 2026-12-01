package net.ty.createcraftedbeginning.content.airtights.airtighthatch;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.ty.createcraftedbeginning.foundation.block.WrenchRemoval;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AirtightHatchWrenchRemoval {
    private AirtightHatchWrenchRemoval() {
    }

    static boolean remove(UseOnContext context, ServerLevel level, Player player, BlockState state, List<ItemStack> drops) {
        BlockPos pos = context.getClickedPos().immutable();
        List<ItemStack> payout = List.copyOf(drops);
        return WrenchRemoval.remove(context, level, () -> {
            for (ItemStack stack : payout) {
                ItemHandlerHelper.giveItemToPlayer(player, stack);
            }
            state.spawnAfterBreak(level, pos, ItemStack.EMPTY, true);
            IWrenchable.playRemoveSound(level, pos);
        });
    }
}
