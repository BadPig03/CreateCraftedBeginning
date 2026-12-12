package net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AmethystCaptureMenuTransfer {
    private AmethystCaptureMenuTransfer() {
    }

    static boolean clickSlot(ItemStack cage, Slot slot, ClickAction action, Player player) {
        if (!canTransfer(cage, slot, action, player)) {
            return false;
        }

        ItemStack source = slot.getItem();
        if (source.getItem() instanceof AmethystCaptureCageItem) {
            return false;
        }

        ItemStack stored = AmethystCaptureCageInventory.visible(cage.getComponents());
        if (source.isEmpty()) {
            if (stored.isEmpty()) {
                return false;
            }

            int before = stored.getCount();
            ItemStack remaining = slot.safeInsert(stored);
            if (remaining.getCount() == before) {
                return true;
            }

            setContents(cage, remaining);
            player.playSound(SoundEvents.BUNDLE_REMOVE_ONE);
            return true;
        }

        if (cage.has(CCBDataComponents.CAGED_OUTPUT)) {
            return true;
        }

        int moved = AmethystCaptureCageInventory.insertionCount(stored, source);
        if (moved == 0) {
            return true;
        }

        ItemStack taken = slot.safeTake(moved, moved, player);
        if (taken.isEmpty()) {
            return true;
        }

        setContents(cage, taken.copyWithCount(stored.getCount() + taken.getCount()));
        AmethystCaptureCageItem.awardCapture(player, null);
        player.playSound(SoundEvents.BUNDLE_INSERT);
        return true;
    }

    static boolean clickCage(ItemStack cage, ItemStack carried, Slot slot, ClickAction action, Player player, SlotAccess cursor) {
        if (!canTransfer(cage, slot, action, player) || carried.getItem() instanceof AmethystCaptureCageItem || !slot.allowModification(player)) {
            return false;
        }

        ItemStack stored = AmethystCaptureCageInventory.visible(cage.getComponents());
        ItemStack updated = cage.copy();
        ItemStack nextCursor;
        boolean taking = carried.isEmpty();
        if (taking) {
            if (stored.isEmpty()) {
                return false;
            }

            nextCursor = stored.split(stored.getMaxStackSize());
            setContents(updated, stored);
        }
        else {
            if (cage.has(CCBDataComponents.CAGED_OUTPUT)) {
                return true;
            }

            int moved = AmethystCaptureCageInventory.insertionCount(stored, carried);
            if (moved == 0) {
                return true;
            }

            setContents(updated, carried.copyWithCount(stored.getCount() + moved));
            nextCursor = carried.copyWithCount(carried.getCount() - moved);
        }

        if (!slot.mayPlace(updated) || slot.getMaxStackSize(updated) < updated.getCount() || !cursor.set(nextCursor)) {
            return true;
        }

        slot.setByPlayer(updated, cage);
        if (taking) {
            player.playSound(SoundEvents.BUNDLE_REMOVE_ONE);
            return true;
        }

        AmethystCaptureCageItem.awardCapture(player, null);
        player.playSound(SoundEvents.BUNDLE_INSERT);
        return true;
    }

    private static boolean canTransfer(ItemStack cage, Slot slot, ClickAction action, Player player) {
        return action == ClickAction.SECONDARY && cage.getCount() == 1 && !cage.has(CCBDataComponents.CAGED_MOB) && !player.isSpectator() && slot.isActive() && !slot.isFake();
    }

    private static void setContents(ItemStack cage, ItemStack stack) {
        AmethystCaptureOutput output = cage.get(CCBDataComponents.CAGED_OUTPUT);
        if (output != null) {
            cage.set(CCBDataComponents.CAGED_OUTPUT, output.afterTaking(stack));
            return;
        }

        if (stack.isEmpty()) {
            cage.remove(CCBDataComponents.CAGED_ITEM);
            return;
        }

        cage.set(CCBDataComponents.CAGED_ITEM, ItemContainerContents.fromItems(List.of(stack)));
    }
}
