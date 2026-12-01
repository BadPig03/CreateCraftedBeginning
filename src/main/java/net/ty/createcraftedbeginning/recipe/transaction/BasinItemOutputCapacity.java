package net.ty.createcraftedbeginning.recipe.transaction;

import com.simibubi.create.content.processing.basin.BasinInventory;
import com.simibubi.create.foundation.item.SmartInventory;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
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

            int target = -1;
            for (int i = 0; i < slots; i++) {
                ItemStack stored = simulated.getStackInSlot(i);
                if (ItemStack.isSameItemSameComponents(stored, item)) {
                    target = i;
                    break;
                }

                if (target >= 0 || !stored.isEmpty()) {
                    continue;
                }

                target = i;
            }
            if (target < 0 || !simulated.insertItem(target, item.copy(), false).isEmpty()) {
                return false;
            }
        }
        return true;
    }
}
