package net.ty.createcraftedbeginning.content.airtights.airtightreactorkettle;

import com.simibubi.create.foundation.item.SmartInventory;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.ApiStatus.Internal;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@Internal
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AirtightReactorKettleInventory extends SmartInventory {
    private static final int SLOT_LIMIT = 64;

    private final AirtightReactorKettleBlockEntity blockEntity;

    AirtightReactorKettleInventory(int slots, AirtightReactorKettleBlockEntity blockEntity) {
        super(new SyncedStackHandler(slots, blockEntity, true, SLOT_LIMIT) {
            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (!isInsertionAllowed(this, slot, stack)) {
                    return stack;
                }

                return super.insertItem(slot, stack, simulate);
            }
        }, SLOT_LIMIT, true);
        this.blockEntity = blockEntity;
    }

    private static boolean insertOutputs(IItemHandler inventory, List<ItemStack> outputs) {
        for (ItemStack output : outputs) {
            if (output.isEmpty() || ItemHandlerHelper.insertItemStacked(inventory, output.copy(), false).isEmpty()) {
                continue;
            }

            return false;
        }

        return true;
    }

    private static boolean isInsertionAllowed(IItemHandler inventory, int slot, ItemStack stack) {
        int firstFreeSlot = -1;
        for (int candidateSlot = 0; candidateSlot < inventory.getSlots(); candidateSlot++) {
            ItemStack storedStack = inventory.getStackInSlot(candidateSlot);
            if (candidateSlot != slot && ItemStack.isSameItemSameComponents(stack, storedStack)) {
                return false;
            }

            if (!storedStack.isEmpty() || firstFreeSlot != -1) {
                continue;
            }

            firstFreeSlot = candidateSlot;
        }
        return !inventory.getStackInSlot(slot).isEmpty() || firstFreeSlot == slot;
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        ItemStack extractedStack = super.extractItem(slot, amount, simulate);
        if (simulate || extractedStack.isEmpty()) {
            return extractedStack;
        }

        blockEntity.notifyContentsChanged();
        return extractedStack;
    }

    boolean insertOutputs(List<ItemStack> outputs) {
        return insertOutputs(wrapped, outputs);
    }

    boolean canAcceptOutputs(List<ItemStack> outputs) {
        ItemStackHandler simulation = new ItemStackHandler(getSlots()) {
            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (!isInsertionAllowed(this, slot, stack)) {
                    return stack;
                }

                return super.insertItem(slot, stack, simulate);
            }

            @Override
            public int getSlotLimit(int slot) {
                return AirtightReactorKettleInventory.this.getSlotLimit(slot);
            }
        };
        for (int slot = 0; slot < getSlots(); slot++) {
            simulation.setStackInSlot(slot, getStackInSlot(slot).copy());
        }

        return insertOutputs(simulation, outputs);
    }
}
