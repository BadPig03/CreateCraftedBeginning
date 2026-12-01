package net.ty.createcraftedbeginning.content.airtights.gasfilter;

import com.simibubi.create.foundation.gui.menu.MenuBase;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.ty.createcraftedbeginning.api.canister.CanisterCapabilities;
import net.ty.createcraftedbeginning.api.canister.GasCanisterContainer;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.content.airtights.gasfilter.GasFilterScreenPacket.Action;
import net.ty.createcraftedbeginning.content.airtights.gasfilter.GasFilters.GasFilterData;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;
import net.ty.createcraftedbeginning.registry.CCBMenuTypes;
import org.jetbrains.annotations.Contract;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class GasFilterMenu extends MenuBase<ItemStack> {
    private static final int PLAYER_INVENTORY_SLOTS = Inventory.INVENTORY_SIZE;
    private final int sourceSlot;
    private GasFilterData openingRule;
    boolean blacklist;
    boolean respectData;
    private ItemStackHandler filterInventory;

    public GasFilterMenu(int id, Inventory inv, RegistryFriendlyByteBuf extraData) {
        super(CCBMenuTypes.GAS_FILTER_MENU.get(), id, inv, extraData);
        sourceSlot = inv.selected;
    }

    private GasFilterMenu(MenuType<?> type, int id, Inventory inv, ItemStack stack) {
        super(type, id, inv, stack);
        sourceSlot = inv.selected;
    }

    @Contract("_, _, _ -> new")
    static GasFilterMenu create(int id, Inventory inv, ItemStack filter) {
        return new GasFilterMenu(CCBMenuTypes.GAS_FILTER_MENU.get(), id, inv, filter);
    }

    @Override
    protected ItemStack createOnClient(RegistryFriendlyByteBuf extraData) {
        return ItemStack.STREAM_CODEC.decode(extraData);
    }

    @Override
    protected void initAndReadInventory(ItemStack filter) {
        openingRule = GasFilterItem.getFilterData(filter);
        blacklist = openingRule.blacklist();
        respectData = openingRule.respectData();
        filterInventory = new ItemStackHandler(GasFilterData.MAX_ENTRIES);
        List<GasStack> samples = openingRule.gases();
        for (int slot = 0; slot < samples.size(); slot++) {
            filterInventory.setStackInSlot(slot, VirtualGasItems.createVirtualItem(samples.get(slot)));
        }
    }

    @Override
    protected void addSlots() {
        addPlayerSlots(38, 121);
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new SlotItemHandler(filterInventory, col + row * 9, 23 + col * 18, 25 + row * 18));
            }
        }
    }

    @Override
    protected void saveData(ItemStack filter) {
        if (player.level().isClientSide || !stillValid(player)) {
            return;
        }

        int slotCount = filterInventory.getSlots();
        List<GasStack> configuredGases = new ArrayList<>(slotCount);
        for (int slotIndex = 0; slotIndex < slotCount; slotIndex++) {
            GasStack configuredGas = VirtualGasItems.readGasSample(filterInventory.getStackInSlot(slotIndex));
            if (configuredGas.isEmpty()) {
                continue;
            }

            configuredGases.add(configuredGas);
        }

        GasFilterData filterData = new GasFilterData(blacklist, respectData, configuredGases);
        if (filterData.equals(openingRule)) {
            return;
        }

        GasFilterData currentRule = GasFilterItem.getFilterData(filter);
        if (filterData.equals(currentRule)) {
            return;
        }

        if (!currentRule.equals(openingRule)) {
            player.displayClientMessage(CCBLang.translateDirect("gui.gas_filter.edit_conflict"), true);
            return;
        }

        if (filterData.isDefault()) {
            filter.remove(CCBDataComponents.GAS_FILTER_DATA);
            return;
        }

        filter.set(CCBDataComponents.GAS_FILTER_DATA, filterData);
    }

    @Override
    public boolean stillValid(Player player) {
        Inventory inventory = player.getInventory();
        ItemStack held = inventory.getSelected();
        if (inventory.selected != sourceSlot || held.isEmpty()) {
            return false;
        }

        if (player.level().isClientSide) {
            return ItemStack.isSameItem(held, contentHolder);
        }

        return held == contentHolder;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (isHeldFilterSlot(index)) {
            return ItemStack.EMPTY;
        }

        if (index >= PLAYER_INVENTORY_SLOTS) {
            filterInventory.extractItem(index - PLAYER_INVENTORY_SLOTS, 1, false);
            getSlot(index).setChanged();
            return ItemStack.EMPTY;
        }

        tryToInsert(slots.get(index).getItem());
        return ItemStack.EMPTY;
    }

    @Override
    public void clicked(int slotId, int dragType, ClickType clickType, Player player) {
        if (isHeldFilterSlot(slotId) || clickType == ClickType.SWAP && dragType == playerInventory.selected) {
            return;
        }

        if (slotId < PLAYER_INVENTORY_SLOTS) {
            super.clicked(slotId, dragType, clickType, player);
            return;
        }

        if (clickType == ClickType.THROW || clickType == ClickType.CLONE) {
            return;
        }

        ItemStack carriedStack = getCarried();
        if (carriedStack.isEmpty()) {
            filterInventory.setStackInSlot(slotId - PLAYER_INVENTORY_SLOTS, ItemStack.EMPTY);
            getSlot(slotId).setChanged();
            return;
        }

        tryToInsert(carriedStack);
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return super.canTakeItemForPickAll(stack, slot) && !isHeldFilterSlot(slot);
    }

    @Override
    protected boolean moveItemStackTo(ItemStack stack, int startIndex, int endIndex, boolean reverseDirection) {
        return false;
    }

    @Override
    public boolean canDragTo(Slot slotIn) {
        return slotIn.container == playerInventory && !isHeldFilterSlot(slotIn);
    }

    public void setGas(int slotIndex, GasStack gasStack) {
        if (slotIndex < 0 || slotIndex >= filterInventory.getSlots() || gasStack.isEmpty()) {
            return;
        }

        GasStack normalizedGas = gasStack.copyWithAmount(1);
        if (containsGas(normalizedGas, slotIndex)) {
            return;
        }

        ItemStack virtualItem = VirtualGasItems.createVirtualItem(normalizedGas);
        if (virtualItem.isEmpty()) {
            return;
        }

        filterInventory.setStackInSlot(slotIndex, virtualItem);
        getSlot(slotIndex + PLAYER_INVENTORY_SLOTS).setChanged();
    }

    void applyAction(Action action) {
        switch (action) {
            case WHITELIST -> blacklist = false;
            case BLACKLIST -> blacklist = true;
            case RESPECT_DATA -> respectData = true;
            case IGNORE_DATA -> respectData = false;
            case CLEAR -> {
                for (int slot = 0; slot < filterInventory.getSlots(); slot++) {
                    filterInventory.setStackInSlot(slot, ItemStack.EMPTY);
                }
            }
        }
    }

    private void tryToInsert(ItemStack canisterStack) {
        GasCanisterContainer canisterContainer = canisterStack.getCapability(CanisterCapabilities.ITEM);
        if (canisterContainer == null) {
            return;
        }

        for (ItemStack virtualItem : canisterContainer.createVirtualItems()) {
            GasStack gasType = VirtualGasItems.readGasSample(virtualItem);
            if (gasType.isEmpty()) {
                continue;
            }

            int targetSlot = findFirstEmptySlot();
            if (targetSlot < 0) {
                return;
            }

            setGas(targetSlot, gasType);
        }
    }

    private boolean isHeldFilterSlot(int slotId) {
        return slotId >= 0 && slotId < slots.size() && isHeldFilterSlot(slots.get(slotId));
    }

    private boolean isHeldFilterSlot(Slot slot) {
        return slot.container == playerInventory && slot.getContainerSlot() == playerInventory.selected;
    }

    private int findFirstEmptySlot() {
        for (int slotIndex = 0; slotIndex < filterInventory.getSlots(); slotIndex++) {
            if (!filterInventory.getStackInSlot(slotIndex).isEmpty()) {
                continue;
            }

            return slotIndex;
        }
        return -1;
    }

    private boolean containsGas(GasStack gasType, int ignoredSlot) {
        for (int slotIndex = 0; slotIndex < filterInventory.getSlots(); slotIndex++) {
            if (slotIndex == ignoredSlot) {
                continue;
            }

            GasStack existingGas = VirtualGasItems.readGasSample(filterInventory.getStackInSlot(slotIndex));
            if (existingGas.isEmpty()) {
                continue;
            }

            boolean matchesGas = respectData ? GasStack.isSameGasSameComponents(existingGas, gasType) : GasStack.isSameGas(existingGas, gasType);
            if (!matchesGas) {
                continue;
            }

            return true;
        }
        return false;
    }
}
