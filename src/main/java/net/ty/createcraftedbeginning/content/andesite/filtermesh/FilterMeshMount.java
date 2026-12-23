package net.ty.createcraftedbeginning.content.andesite.filtermesh;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.ApiStatus.Internal;

import javax.annotation.ParametersAreNonnullByDefault;

@Internal
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public interface FilterMeshMount {
    boolean hasInstalledFilter();

    boolean isFilterLocked();

    boolean installFilter(ItemStack stack);

    ItemStack exchangeInstalledFilter(ItemStack replacement);

    default ItemStack removeInstalledFilter() {
        return exchangeInstalledFilter(ItemStack.EMPTY);
    }
}
