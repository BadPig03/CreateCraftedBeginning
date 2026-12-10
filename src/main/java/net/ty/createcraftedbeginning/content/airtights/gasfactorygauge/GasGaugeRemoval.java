package net.ty.createcraftedbeginning.content.airtights.gasfactorygauge;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlock;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlock.PanelSlot;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlockEntity;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent.BreakEvent;
import net.ty.createcraftedbeginning.foundation.block.WrenchRemoval;
import net.ty.createcraftedbeginning.registry.CCBItems;

import javax.annotation.ParametersAreNonnullByDefault;

import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasGaugeRemoval {
    private GasGaugeRemoval() {
    }

    public static boolean targetsGas(UseOnContext context) {
        BlockPos pos = context.getClickedPos();
        if (!(context.getLevel().getBlockEntity(pos) instanceof FactoryPanelBlockEntity host)) {
            return false;
        }

        PanelSlot slot = FactoryPanelBlock.getTargetedSlot(pos, host.getBlockState(), context.getClickLocation());
        return host.panels.get(slot) instanceof GasFactoryGaugeBehaviour gas && gas.isActive();
    }

    public static InteractionResult remove(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }

        PanelSlot targetedSlot = FactoryPanelBlock.getTargetedSlot(pos, state, context.getClickLocation());
        if (!(level instanceof ServerLevel server) || !(server.getBlockEntity(pos) instanceof FactoryPanelBlockEntity blockEntity)) {
            return InteractionResult.SUCCESS;
        }

        FactoryPanelBehaviour panelBehaviour = blockEntity.panels.get(targetedSlot);
        if (panelBehaviour == null || !panelBehaviour.isActive()) {
            return InteractionResult.SUCCESS;
        }

        BreakEvent breakEvent = new BreakEvent(level, pos, level.getBlockState(pos), player);
        NeoForge.EVENT_BUS.post(breakEvent);
        if (breakEvent.isCanceled() || level.getBlockState(pos) != state || level.getBlockEntity(pos) != blockEntity || blockEntity.panels.get(targetedSlot) != panelBehaviour || !panelBehaviour.isActive()) {
            return InteractionResult.SUCCESS;
        }

        Runnable returnPanel = () -> {
            if (!player.isCreative()) {
                player.getInventory().placeItemBackInInventory(CCBItems.GAS_FACTORY_GAUGE.asStack());
            }
            IWrenchable.playRemoveSound(level, pos);
        };
        if (blockEntity.activePanels() == 1) {
            if (!WrenchRemoval.remove(context, server, returnPanel)) {
                return InteractionResult.FAIL;
            }

            return InteractionResult.SUCCESS;
        }

        WrenchRemoval.afterUse(context, () -> {
            if (level.getBlockEntity(pos) != blockEntity || blockEntity.panels.get(targetedSlot) != panelBehaviour || blockEntity.activePanels() < 2 || !blockEntity.removePanel(targetedSlot)) {
                return;
            }

            returnPanel.run();
        });
        return InteractionResult.SUCCESS;
    }

    public static List<ItemStack> replaceBaseDrop(List<ItemStack> drops) {
        for (int index = 0; index < drops.size(); index++) {
            ItemStack stack = drops.get(index);
            if (stack.isEmpty() || !AllBlocks.FACTORY_GAUGE.isIn(stack)) {
                continue;
            }

            List<ItemStack> result = new ArrayList<>(drops);
            result.set(index, stack.transmuteCopy(CCBItems.GAS_FACTORY_GAUGE.get(), 1));
            if (stack.getCount() > 1) {
                result.add(index + 1, stack.copyWithCount(stack.getCount() - 1));
            }
            return result;
        }

        return drops;
    }
}
