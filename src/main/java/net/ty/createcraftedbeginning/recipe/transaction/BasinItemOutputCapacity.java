package net.ty.createcraftedbeginning.recipe.transaction;

import com.simibubi.create.content.processing.basin.BasinInventory;
import com.simibubi.create.foundation.item.SmartInventory;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class BasinItemOutputCapacity {
    private BasinItemOutputCapacity() {
    }

    public static boolean canFit(SmartInventory outputInventory, List<ItemStack> items) {
        int slots = outputInventory.getSlots();
        ItemStackHandler simulated = new ItemStackHandler(slots);
        for (int i = 0; i < slots; i++) {
            simulated.setStackInSlot(i, outputInventory.getStackInSlot(i).copy());
        }
        boolean packagerMode = outputInventory instanceof BasinInventory inventory && inventory.packagerMode;
        for (ItemStack item : items) {
            if (packagerMode) {
                if (!ItemHandlerHelper.insertItemStacked(simulated, item.copy(), false).isEmpty()) {
                    return false;
                }

                continue;
            }

            int target = findNormalOutputSlot(simulated, item);
            if (target < 0 || !simulated.insertItem(target, item.copy(), false).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public static int findNormalOutputSlot(IItemHandler inventory, ItemStack item) {
        int firstEmpty = -1;
        int matching = -1;
        int slots = inventory.getSlots();
        for (int slot = 0; slot < slots; slot++) {
            ItemStack stored = inventory.getStackInSlot(slot);
            if (stored.isEmpty()) {
                if (firstEmpty < 0) {
                    firstEmpty = slot;
                }

                continue;
            }
            if (!ItemStack.isSameItemSameComponents(stored, item)) {
                continue;
            }
            if (matching >= 0) {
                return -1;
            }

            matching = slot;
        }
        if (matching >= 0) {
            return matching;
        }

        return firstEmpty;
    }
}
