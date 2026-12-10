package net.ty.createcraftedbeginning.content.airtights.balloon;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.compat.CCBCompatBootstrap;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID)
final class GasPackageEvents {
    private GasPackageEvents() {
    }

    @SubscribeEvent
    private static void onRightClickBlock(RightClickBlock event) {
        if (!shouldBlockOpen(event)) {
            return;
        }

        event.setCancellationResult(InteractionResult.PASS);
        event.setCanceled(true);
    }

    @SubscribeEvent
    private static void onRightClickItem(RightClickItem event) {
        if (!shouldBlockOpen(event)) {
            return;
        }

        event.setCancellationResult(InteractionResult.PASS);
        event.setCanceled(true);
    }

    @SubscribeEvent
    private static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack box = event.getItemStack();
        if (CCBCompatBootstrap.hasActiveGasPackageTooltip() || BalloonItem.isBalloon(box) || box.has(DataComponents.HIDE_ADDITIONAL_TOOLTIP) || !GasPackageCargo.containsGas(box)) {
            return;
        }

        List<Component> tooltip = event.getToolTip();
        int cargoEnd = Math.min(1, tooltip.size());
        List<Component> preview = new ArrayList<>();
        box.getItem().appendHoverText(box, event.getContext(), preview, event.getFlags());
        if (!preview.isEmpty()) {
            int start = Collections.indexOfSubList(tooltip, preview);
            if (start >= 0) {
                cargoEnd = start + preview.size();
            }
        }

        GasPackageCargo.appendTooltip(box, tooltip.subList(0, cargoEnd));
    }

    private static boolean shouldBlockOpen(PlayerInteractEvent event) {
        if (!event.getEntity().isShiftKeyDown()) {
            return false;
        }

        ItemStack box = event.getItemStack();
        return !BalloonItem.isBalloon(box) && GasPackageCargo.containsGas(box);
    }
}
