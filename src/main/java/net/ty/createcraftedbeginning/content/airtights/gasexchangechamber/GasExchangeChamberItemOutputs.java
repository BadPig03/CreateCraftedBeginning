package net.ty.createcraftedbeginning.content.airtights.gasexchangechamber;

import com.simibubi.create.foundation.item.ItemHelper;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasExchangeChamberItemOutputs {
    private GasExchangeChamberItemOutputs() {
    }

    static void add(List<ItemStack> results, ItemStack output) {
        ItemStack remaining = output.copy();
        while (!remaining.isEmpty()) {
            ItemHelper.addToList(remaining.split(remaining.getMaxStackSize()), results);
        }
    }
}
