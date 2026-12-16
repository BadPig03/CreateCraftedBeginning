package net.ty.createcraftedbeginning.content.airtights.gasfilter;

import com.simibubi.create.content.logistics.filter.FilterItem;
import com.simibubi.create.content.logistics.filter.FilterItemStack;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.content.airtights.gasfilter.GasFilters.GasFilterData;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;
import net.ty.createcraftedbeginning.registry.CCBItems;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class GasFilterItem extends FilterItem implements GasFilter {
    private static final int MAX_SUMMARY_ENTRIES = 4;

    public GasFilterItem(Properties properties) {
        super(properties);
    }

    static GasFilterData getFilterData(ItemStack filter) {
        return filter.getOrDefault(CCBDataComponents.GAS_FILTER_DATA, GasFilterData.EMPTY);
    }

    @Override
    public List<Component> makeSummary(ItemStack filter) {
        GasFilterData filterData = getFilterData(filter);
        List<GasStack> configuredGases = filterData.gases();
        List<Component> tooltips = new ArrayList<>();
        tooltips.add(CCBLang.translateDirect(filterData.blacklist() ? "gui.gas_filter.blacklist" : "gui.gas_filter.whitelist").withStyle(ChatFormatting.GOLD));
        tooltips.add(CCBLang.translateDirect(filterData.respectData() ? "gui.gas_filter.respect_data" : "gui.gas_filter.ignore_data").withStyle(ChatFormatting.DARK_GRAY));

        int displayedEntryCount = 0;
        for (GasStack configuredGas : configuredGases) {
            if (displayedEntryCount == MAX_SUMMARY_ENTRIES) {
                tooltips.add(CCBLang.text("- ...").style(ChatFormatting.DARK_GRAY).component());
                break;
            }

            Component name = filterData.respectData() ? configuredGas.getHoverName() : Component.translatable(configuredGas.getTranslationKey());
            tooltips.add(CCBLang.text("- ").add(name).style(ChatFormatting.GRAY).component());
            displayedEntryCount++;
        }
        return tooltips;
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return GasFilterMenu.create(id, inv, player.getMainHandItem());
    }

    @Override
    public DataComponentType<?> getComponentType() {
        return CCBDataComponents.GAS_FILTER_DATA;
    }

    @Override
    public FilterItemStack makeStackWrapper(ItemStack filter) {
        return new GasRule(filter, compile(filter));
    }

    @Override
    public ItemStack[] getFilterItems(ItemStack stack) {
        GasFilterData rule = getFilterData(stack);
        if (rule.blacklist()) {
            return new ItemStack[0];
        }

        return rule.gases().stream().map(VirtualGasItems::createVirtualItem).toArray(ItemStack[]::new);
    }

    @Override
    public @Nullable GasFilterDescription describe(ItemStack filterItem) {
        if (!filterItem.is(CCBItems.GAS_FILTER)) {
            return null;
        }

        GasFilterData filterData = getFilterData(filterItem);
        return new GasFilterDescription(filterData.blacklist(), filterData.respectData(), filterData.gases());
    }

    @Override
    public boolean test(ItemStack filterItem, GasStack filterGasStack) {
        return filterItem.is(CCBItems.GAS_FILTER) && getFilterData(filterItem).test(filterGasStack);
    }

    @Override
    public Predicate<GasStack> compile(ItemStack filterItem) {
        if (!filterItem.is(CCBItems.GAS_FILTER)) {
            return gas -> false;
        }

        return getFilterData(filterItem).compile();
    }

    private static final class GasRule extends FilterItemStack {
        private final Predicate<GasStack> matches;

        private GasRule(ItemStack filter, Predicate<GasStack> matches) {
            super(filter);
            this.matches = matches;
        }

        @Override
        public boolean test(Level world, ItemStack stack, boolean matchNBT) {
            return stack.is(CCBItems.GAS_VIRTUAL_ITEM) && matches.test(stack.getOrDefault(CCBDataComponents.GAS_VIRTUAL_ITEM_TYPE, GasStack.EMPTY));
        }

        @Override
        public boolean test(Level world, FluidStack stack, boolean matchNBT) {
            return false;
        }
    }
}
