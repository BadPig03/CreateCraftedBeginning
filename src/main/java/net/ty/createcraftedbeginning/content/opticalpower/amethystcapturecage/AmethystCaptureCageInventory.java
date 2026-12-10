package net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.items.IItemHandler;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record AmethystCaptureCageInventory(AmethystCaptureCageBlockEntity cage) implements IItemHandler {
    static int insertionCount(ItemStack stored, ItemStack incoming) {
        if (incoming.isEmpty() || incoming.getItem() instanceof AmethystCaptureCageItem || !stored.isEmpty() && !ItemStack.isSameItemSameComponents(stored, incoming)) {
            return 0;
        }

        return Math.clamp(incoming.getMaxStackSize() - stored.getCount(), 0, incoming.getCount());
    }

    @Override
    public int getSlots() {
        return 1;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        if (slot != 0 || cage.isRemoved() || cage.components().has(CCBDataComponents.CAGED_MOB)) {
            return ItemStack.EMPTY;
        }

        return cage.components().getOrDefault(CCBDataComponents.CAGED_ITEM, ItemContainerContents.EMPTY).copyOne();
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || !isItemValid(slot, stack)) {
            return stack;
        }

        ItemStack stored = getStackInSlot(slot);
        int moved = insertionCount(stored, stack);
        if (moved <= 0) {
            return stack;
        }

        ItemStack remaining = stack.copyWithCount(stack.getCount() - moved);
        if (simulate) {
            return remaining;
        }

        if (!(cage.getLevel() instanceof ServerLevel level)) {
            return stack;
        }

        ItemStack merged = stack.copyWithCount(stored.getCount() + moved);
        cage.updateContents(level, CCBDataComponents.CAGED_ITEM, ItemContainerContents.fromItems(List.of(merged)), true);
        return remaining;
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        ItemStack stored = getStackInSlot(slot);
        if (amount <= 0 || stored.isEmpty()) {
            return ItemStack.EMPTY;
        }

        ItemStack taken = stored.split(Math.min(amount, stored.getMaxStackSize()));
        if (simulate) {
            return taken;
        }

        if (!(cage.getLevel() instanceof ServerLevel level)) {
            return ItemStack.EMPTY;
        }

        ItemContainerContents remaining = stored.isEmpty() ? null : ItemContainerContents.fromItems(List.of(stored));
        cage.updateContents(level, CCBDataComponents.CAGED_ITEM, remaining, true);
        return taken;
    }

    @Override
    public int getSlotLimit(int slot) {
        return Item.ABSOLUTE_MAX_STACK_SIZE;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return slot == 0 && !cage.isRemoved() && !cage.components().has(CCBDataComponents.CAGED_MOB) && !(stack.getItem() instanceof AmethystCaptureCageItem);
    }
}
