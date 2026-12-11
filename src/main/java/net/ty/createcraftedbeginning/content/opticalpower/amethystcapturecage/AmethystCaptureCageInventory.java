package net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.component.DataComponentMap;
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
        if (!canStore(incoming) || !stored.isEmpty() && !ItemStack.isSameItemSameComponents(stored, incoming)) {
            return 0;
        }

        return Math.clamp(incoming.getMaxStackSize() - stored.getCount(), 0, incoming.getCount());
    }

    static ItemStack visible(DataComponentMap contents) {
        AmethystCaptureOutput output = contents.get(CCBDataComponents.CAGED_OUTPUT);
        if (output != null) {
            return output.copyFirst();
        }

        return contents.getOrDefault(CCBDataComponents.CAGED_ITEM, ItemContainerContents.EMPTY).copyOne();
    }

    private static boolean canStore(ItemStack stack) {
        return !stack.isEmpty() && stack.canFitInsideContainerItems();
    }

    @Override
    public int getSlots() {
        return 2;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        DataComponentMap contents = cage.components();
        if (cage.isRemoved() || contents.has(CCBDataComponents.CAGED_MOB)) {
            return ItemStack.EMPTY;
        }

        if (slot == 1 && contents.has(CCBDataComponents.CAGED_OUTPUT)) {
            return visible(contents);
        }

        if (slot != 0) {
            return ItemStack.EMPTY;
        }

        return contents.getOrDefault(CCBDataComponents.CAGED_ITEM, ItemContainerContents.EMPTY).copyOne();
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (!inputOpen(slot)) {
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

        if (stored.isEmpty()) {
            cage.conveyor.resetRoute();
        }
        ItemStack merged = stack.copyWithCount(stored.getCount() + moved);
        cage.updateContents(level, CCBDataComponents.CAGED_ITEM, ItemContainerContents.fromItems(List.of(merged)), true);
        return remaining;
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (slot != 1) {
            return ItemStack.EMPTY;
        }

        return take(amount, simulate, false);
    }

    @Override
    public int getSlotLimit(int slot) {
        return Item.ABSOLUTE_MAX_STACK_SIZE;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return inputOpen(slot) && canStore(stack);
    }

    ItemStack takeByHand(boolean simulate) {
        return take(Integer.MAX_VALUE, simulate, true);
    }

    private boolean inputOpen(int slot) {
        DataComponentMap contents = cage.components();
        return slot == 0 && !cage.isRemoved() && !contents.has(CCBDataComponents.CAGED_MOB) && !contents.has(CCBDataComponents.CAGED_OUTPUT);
    }

    private ItemStack take(int amount, boolean simulate, boolean allowInput) {
        DataComponentMap contents = cage.components();
        if (amount <= 0 || cage.isRemoved() || contents.has(CCBDataComponents.CAGED_MOB)) {
            return ItemStack.EMPTY;
        }

        AmethystCaptureOutput output = contents.get(CCBDataComponents.CAGED_OUTPUT);
        if (output == null && !allowInput) {
            return ItemStack.EMPTY;
        }

        ItemStack stored = output != null ? output.copyFirst() : contents.getOrDefault(CCBDataComponents.CAGED_ITEM, ItemContainerContents.EMPTY).copyOne();
        if (stored.isEmpty()) {
            return ItemStack.EMPTY;
        }

        ItemStack taken = stored.split(Math.min(amount, stored.getMaxStackSize()));
        if (simulate) {
            return taken;
        }

        if (!(cage.getLevel() instanceof ServerLevel level)) {
            return ItemStack.EMPTY;
        }

        if (output != null) {
            cage.updateContents(level, CCBDataComponents.CAGED_OUTPUT, output.afterTaking(stored), true);
        }
        else {
            ItemContainerContents remaining = stored.isEmpty() ? null : ItemContainerContents.fromItems(List.of(stored));
            cage.updateContents(level, CCBDataComponents.CAGED_ITEM, remaining, true);
        }
        return taken;
    }
}
