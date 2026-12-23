package net.ty.createcraftedbeginning.content.andesite.filtermesh;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.ApiStatus.Internal;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Optional;

@Internal
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class FilterMeshSlot {
    @Internal
    public static final String COMPOUND_KEY_INSTALLED_FILTER = "InstalledFilter";

    private ItemStack installedFilter = ItemStack.EMPTY;

    @Internal
    public boolean install(ItemStack stack) {
        if (hasInstalledFilter() || !FilterMeshItem.isFilter(stack)) {
            return false;
        }

        installedFilter = stack.copyWithCount(1);
        return true;
    }

    public ItemStack exchange(ItemStack replacement) {
        if (replacement.isEmpty()) {
            return remove();
        }

        if (!hasInstalledFilter() || !FilterMeshItem.isFilter(replacement) || ItemStack.isSameItemSameComponents(installedFilter, replacement)) {
            return ItemStack.EMPTY;
        }

        ItemStack previous = installedFilter;
        installedFilter = replacement.copyWithCount(1);
        return previous;
    }

    public boolean hasInstalledFilter() {
        return !installedFilter.isEmpty();
    }

    public ItemStack getInstalledFilter() {
        return installedFilter;
    }

    public Optional<ResourceLocation> getFanProcessingTypeId() {
        return FilterMeshItem.getFanProcessingTypeId(installedFilter);
    }

    public ItemStack remove() {
        ItemStack removedFilter = installedFilter;
        installedFilter = ItemStack.EMPTY;
        return removedFilter;
    }

    public void writeInstalledFilter(CompoundTag compoundTag, Provider provider) {
        if (installedFilter.isEmpty()) {
            return;
        }

        compoundTag.put(COMPOUND_KEY_INSTALLED_FILTER, installedFilter.saveOptional(provider));
    }

    public void readInstalledFilter(CompoundTag compoundTag, Provider provider) {
        installedFilter = compoundTag.contains(COMPOUND_KEY_INSTALLED_FILTER) ? ItemStack.parseOptional(provider, compoundTag.getCompound(COMPOUND_KEY_INSTALLED_FILTER)) : ItemStack.EMPTY;
        if (!FilterMeshItem.isFilter(installedFilter)) {
            installedFilter = ItemStack.EMPTY;
            return;
        }

        installedFilter.setCount(1);
    }
}
