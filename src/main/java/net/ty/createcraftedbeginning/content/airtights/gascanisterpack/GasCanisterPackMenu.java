package net.ty.createcraftedbeginning.content.airtights.gascanisterpack;

import com.simibubi.create.foundation.gui.menu.MenuBase;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.ty.createcraftedbeginning.api.canister.CanisterCapabilities;
import net.ty.createcraftedbeginning.content.airtights.gascanister.GasCanisterContainerContents;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerSuppliers;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;
import net.ty.createcraftedbeginning.registry.CCBMenuTypes;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

import static net.ty.createcraftedbeginning.content.airtights.gascanisterpack.GasCanisterPackContainerContents.MAX_COUNT;
import static net.ty.createcraftedbeginning.content.airtights.gascanisterpack.GasCanisterPackContainerContents.copyCanister;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class GasCanisterPackMenu extends MenuBase<ItemStack> {
    static final int I_SLOT_INDEX = SlotType.I.getIndex();
    static final int II_SLOT_INDEX = SlotType.II.getIndex();
    static final int III_SLOT_INDEX = SlotType.III.getIndex();
    static final int IV_SLOT_INDEX = SlotType.IV.getIndex();
    private static final int PLAYER_INVENTORY_SLOTS = Inventory.INVENTORY_SIZE;

    private PackItemHandler packInventory;

    public GasCanisterPackMenu(int id, Inventory inv, RegistryFriendlyByteBuf extraData) {
        this(CCBMenuTypes.GAS_CANISTER_PACK_MENU.get(), id, inv, extraData);
    }

    private GasCanisterPackMenu(MenuType<?> type, int id, Inventory inv, RegistryFriendlyByteBuf extraData) {
        super(type, id, inv, extraData);
    }

    GasCanisterPackMenu(MenuType<?> type, int id, Inventory inv, ItemStack contentHolder) {
        super(type, id, inv, contentHolder);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    protected ItemStack createOnClient(RegistryFriendlyByteBuf extraData) {
        return ItemStack.STREAM_CODEC.decode(extraData);
    }

    @Override
    protected void initAndReadInventory(ItemStack pack) {
        if (!(pack.getCapability(CanisterCapabilities.ITEM) instanceof GasCanisterPackContainerContents packContents)) {
            throw new IllegalArgumentException("Cannot open the gas canister pack menu without a gas canister pack.");
        }

        packInventory = new PackItemHandler(packContents);
    }

    @Override
    protected void addSlots() {
        addPlayerSlots(20, 166);
        addSlot(SlotType.createCanisterSlot(packInventory, I_SLOT_INDEX, 23));
        addSlot(SlotType.createCanisterSlot(packInventory, II_SLOT_INDEX, 65));
        addSlot(SlotType.createCanisterSlot(packInventory, III_SLOT_INDEX, 107));
        addSlot(SlotType.createCanisterSlot(packInventory, IV_SLOT_INDEX, 149));
    }

    @Override
    protected void saveData(ItemStack pack) {
    }

    @Override
    public void broadcastChanges() {
        refreshServerSlots();
        super.broadcastChanges();
    }

    @Override
    public void broadcastFullState() {
        refreshServerSlots();
        super.broadcastFullState();
    }

    @Override
    public void sendAllDataToRemote() {
        refreshServerSlots();
        super.sendAllDataToRemote();
    }

    private void refreshServerSlots() {
        if (!player.level().isClientSide) {
            packInventory.refresh();
        }
    }

    @Override
    public boolean stillValid(Player player) {
        ItemStack held = player.getMainHandItem();
        if (player.level().isClientSide) {
            return ItemStack.isSameItem(held, contentHolder);
        }

        return !held.isEmpty() && held == contentHolder;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (!stillValid(player)) {
            return ItemStack.EMPTY;
        }
        refreshServerSlots();

        Slot sourceSlot = slots.get(slotIndex);
        if (!sourceSlot.hasItem()) {
            return ItemStack.EMPTY;
        }

        ItemStack movedStack = sourceSlot.getItem();
        ItemStack originalStack = movedStack.copy();
        if (slotIndex >= PLAYER_INVENTORY_SLOTS) {
            if (!moveItemStackTo(movedStack, 0, PLAYER_INVENTORY_SLOTS, false)) {
                return ItemStack.EMPTY;
            }
        }
        else if (!moveItemStackTo(movedStack, PLAYER_INVENTORY_SLOTS, PLAYER_INVENTORY_SLOTS + MAX_COUNT, false)) {
            return ItemStack.EMPTY;
        }

        if (movedStack.isEmpty()) {
            sourceSlot.set(ItemStack.EMPTY);
        }
        else {
            sourceSlot.setChanged();
        }
        return originalStack;
    }

    @Override
    public void clicked(int slotId, int dragType, ClickType clickType, Player player) {
        if (!stillValid(player) || clickType == ClickType.SWAP && dragType == playerInventory.selected) {
            return;
        }

        int selectedHotbarSlotId = playerInventory.selected + PLAYER_INVENTORY_SLOTS - 9;
        if (slotId == selectedHotbarSlotId && clickType != ClickType.THROW) {
            return;
        }
        refreshServerSlots();

        super.clicked(slotId, dragType, clickType, player);
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slotIn) {
        return slotIn.container == playerInventory;
    }

    @Override
    public boolean canDragTo(Slot slotIn) {
        return slotIn.container == playerInventory;
    }

    public void updateCanister(int slotIndex, ItemStack canister) {
        if (slotIndex < 0 || slotIndex >= MAX_COUNT || !(canister.getCapability(CanisterCapabilities.ITEM) instanceof GasCanisterContainerContents)) {
            return;
        }

        packInventory.display(slotIndex, copyCanister(canister));
    }

    IItemHandler getPackInventory() {
        return packInventory;
    }

    private enum SlotType {
        I(0),
        II(1),
        III(2),
        IV(3);

        private final int index;

        SlotType(int index) {
            this.index = index;
        }

        private static SlotItemHandler createCanisterSlot(PackItemHandler itemHandler, int slotIndex, int x) {
            return new SlotItemHandler(itemHandler, slotIndex, x, 89) {
                @Override
                public void setChanged() {
                    super.setChanged();
                    itemHandler.onContentsChanged(slotIndex);
                }

                @Override
                public boolean mayPlace(ItemStack stack) {
                    return stack.getCapability(CanisterCapabilities.ITEM) instanceof GasCanisterContainerContents;
                }

                @Override
                public int getMaxStackSize(ItemStack stack) {
                    return 1;
                }
            };
        }

        private int getIndex() {
            return index;
        }
    }

    private final class PackItemHandler extends ItemStackHandler {
        private final GasCanisterPackContainerContents contents;
        private final NonNullList<ItemStack> displayedSlots = NonNullList.withSize(MAX_COUNT, ItemStack.EMPTY);
        private @Nullable ItemContainerContents fullyDisplayedContents;

        private PackItemHandler(GasCanisterPackContainerContents contents) {
            super(MAX_COUNT);
            this.contents = contents;
            refresh();
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            ItemStack edited = getStackInSlot(slot);
            if (!stillValid(player) || ItemStack.matches(edited, displayedSlots.get(slot))) {
                return;
            }

            display(slot, edited);
            contents.setCanister(slot, edited);
            CanisterContainerSuppliers.invalidateCache(player);
        }

        private void refresh() {
            ItemContainerContents current = contentHolder.getOrDefault(CCBDataComponents.GAS_CANISTER_PACK_CONTENTS, ItemContainerContents.EMPTY);
            if (current == fullyDisplayedContents) {
                return;
            }

            for (int slot = 0; slot < MAX_COUNT; slot++) {
                display(slot, contents.getCanister(slot));
            }
            fullyDisplayedContents = current;
        }

        private void display(int slot, ItemStack canister) {
            stacks.set(slot, canister);
            displayedSlots.set(slot, copyCanister(canister));
            fullyDisplayedContents = null;
        }
    }
}
