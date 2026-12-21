package net.ty.createcraftedbeginning.content.airtights.airtightupgrades;

import com.simibubi.create.foundation.gui.menu.MenuBase;
import com.simibubi.create.foundation.item.ItemHelper;
import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public abstract class AirtightUpgradableMenu extends MenuBase<ItemStack> {
    public static final int MATERIAL_SLOT_COUNT = 1;
    public static final int UPGRADE_SLOT_INDEX = 0;
    protected static final int PLAYER_INVENTORY_SLOTS = Inventory.INVENTORY_SIZE;
    private static final int OPEN_COOLDOWN_TICKS = 10;

    private final InteractionHand sourceHand;
    private final Set<ResourceLocation> pendingUpgradeRequests = new HashSet<>();
    protected InventoryHandler menuInventory;
    protected List<AirtightUpgradeStatus> currentStatusList;

    protected AirtightUpgradableMenu(MenuType<?> type, int id, Inventory inventory, RegistryFriendlyByteBuf extraData) {
        super(type, id, inventory, extraData);
        sourceHand = extraData.readEnum(InteractionHand.class);
    }

    protected AirtightUpgradableMenu(MenuType<?> type, int id, Inventory inventory, ItemStack contentHolder, InteractionHand sourceHand) {
        super(type, id, inventory, contentHolder);
        this.sourceHand = sourceHand;
        menuInventory.sourceStack = contentHolder;
    }

    public static InteractionResultHolder<ItemStack> open(Player player, InteractionHand hand, int slotCount, MenuProvider provider) {
        ItemStack equipment = player.getItemInHand(hand);
        boolean clientSide = player.level().isClientSide;
        if (hasOverflow(equipment, slotCount)) {
            if (!clientSide) {
                player.displayClientMessage(CCBLang.translateDirect("gui.upgrade_inventory_overflow"), true);
            }
            return InteractionResultHolder.fail(equipment);
        }

        if (clientSide) {
            return InteractionResultHolder.sidedSuccess(equipment, true);
        }

        player.openMenu(provider, buffer -> writeOpeningData(buffer, equipment, hand));
        player.getCooldowns().addCooldown(equipment.getItem(), OPEN_COOLDOWN_TICKS);
        return InteractionResultHolder.sidedSuccess(equipment, false);
    }

    public static boolean hasOverflow(ItemStack equipment, int slotCount) {
        ItemContainerContents contents = equipment.get(CCBDataComponents.AIRTIGHT_UPGRADABLE_INVENTORY);
        return contents != null && contents.getSlots() > slotCount && contents.stream().skip(slotCount).anyMatch(stack -> !stack.isEmpty());
    }

    public static void writeOpeningData(RegistryFriendlyByteBuf buffer, ItemStack contentHolder, InteractionHand sourceHand) {
        ItemStack.STREAM_CODEC.encode(buffer, contentHolder);
        buffer.writeEnum(sourceHand);
    }

    protected static InventoryHandler getInventoryHandler(ItemStack stack, int slotCount) {
        ItemContainerContents inventoryContents = stack.get(CCBDataComponents.AIRTIGHT_UPGRADABLE_INVENTORY);
        if (inventoryContents == null) {
            return new InventoryHandler(slotCount);
        }

        InventoryHandler inventoryHandler = new InventoryHandler(Math.max(slotCount, inventoryContents.getSlots()));
        ItemHelper.fillItemStackHandler(inventoryContents, inventoryHandler);
        return inventoryHandler;
    }

    protected static List<AirtightUpgradeStatus> normalizeStatusList(List<AirtightUpgradeStatus> savedStatuses, List<AirtightUpgrade> upgrades) {
        Map<ResourceLocation, AirtightUpgradeStatus> statusesById = new HashMap<>();
        for (AirtightUpgradeStatus status : savedStatuses) {
            statusesById.put(status.id(), status);
        }

        List<AirtightUpgradeStatus> normalizedStatuses = new ArrayList<>(upgrades.size());
        for (AirtightUpgrade upgrade : upgrades) {
            ResourceLocation upgradeId = upgrade.getID();
            AirtightUpgradeStatus status = statusesById.get(upgradeId);
            if (status == null) {
                normalizedStatuses.add(new AirtightUpgradeStatus(upgradeId, upgrade.startsEnabled(), upgrade.startsInstalled()));
                continue;
            }

            boolean isInstalled = status.isInstalled();
            boolean isEnabled = isInstalled && status.isEnabled();
            normalizedStatuses.add(new AirtightUpgradeStatus(upgradeId, isEnabled, isInstalled));
        }

        return normalizedStatuses;
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    protected ItemStack createOnClient(RegistryFriendlyByteBuf extraData) {
        return ItemStack.STREAM_CODEC.decode(extraData);
    }

    @Override
    protected void initAndReadInventory(ItemStack stack) {
        menuInventory = getInventoryHandler(stack, getMaxSlots());
        updateStatus(stack);
    }

    @Override
    protected void addSlots() {
        addPlayerSlots(16, 160);
        addSlot(new SlotItemHandler(menuInventory, UPGRADE_SLOT_INDEX, 85, 77) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return isValidUpgrade(stack);
            }

            @Override
            public int getMaxStackSize(ItemStack stack) {
                return 1;
            }
        });
    }

    @Override
    protected void saveData(ItemStack stack) {
        if (!stillValid(player)) {
            return;
        }

        stack.set(CCBDataComponents.AIRTIGHT_UPGRADABLE_INVENTORY, ItemHelper.containerContentsFromHandler(menuInventory));
        stack.set(CCBDataComponents.AIRTIGHT_UPGRADE_STATUS, List.copyOf(currentStatusList));
    }

    @Override
    public boolean stillValid(Player player) {
        ItemStack sourceStack = player.getItemInHand(sourceHand);
        if (player.level().isClientSide) {
            return ItemStack.isSameItem(sourceStack, contentHolder);
        }

        return !sourceStack.isEmpty() && sourceStack == contentHolder;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        Slot slot = slots.get(slotIndex);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }

        ItemStack slotStack = slot.getItem();
        ItemStack originalStack = slotStack.copy();
        if (slotIndex >= PLAYER_INVENTORY_SLOTS) {
            if (!moveItemStackTo(slotStack, 0, PLAYER_INVENTORY_SLOTS, true)) {
                return ItemStack.EMPTY;
            }
        }
        else {
            if (!menuInventory.getStackInSlot(UPGRADE_SLOT_INDEX).isEmpty() || !isValidUpgrade(slotStack)) {
                return ItemStack.EMPTY;
            }

            int upgradeSlotIndex = PLAYER_INVENTORY_SLOTS + UPGRADE_SLOT_INDEX;
            if (!moveItemStackTo(slotStack, upgradeSlotIndex, upgradeSlotIndex + 1, false)) {
                return ItemStack.EMPTY;
            }
        }

        if (slotStack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        }
        else {
            slot.setChanged();
        }

        if (slotStack.getCount() == originalStack.getCount()) {
            return ItemStack.EMPTY;
        }

        slot.onTake(player, slotStack);
        return originalStack;
    }

    @Override
    public void clicked(int slotIndex, int dragType, ClickType clickType, Player player) {
        int selectedHotbarSlotIndex = playerInventory.selected + PLAYER_INVENTORY_SLOTS - 9;
        if (sourceHand == InteractionHand.MAIN_HAND && slotIndex == selectedHotbarSlotIndex && clickType != ClickType.THROW) {
            return;
        }

        super.clicked(slotIndex, dragType, clickType, player);
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.container == playerInventory;
    }

    @Override
    public boolean canDragTo(Slot slot) {
        return slot.container == playerInventory;
    }

    public boolean canToggleUpgrade(AirtightUpgrade upgrade) {
        return getStatus(upgrade).isInstalled();
    }

    public AirtightUpgradeStatus getStatus(AirtightUpgrade upgrade) {
        int statusIndex = findStatusIndex(upgrade.getID());
        if (statusIndex < 0) {
            return new AirtightUpgradeStatus(upgrade.getID(), upgrade.startsEnabled(), upgrade.startsInstalled());
        }

        return currentStatusList.get(statusIndex);
    }

    public ItemStack getUpgradeMaterial() {
        return menuInventory.getStackInSlot(UPGRADE_SLOT_INDEX).copy();
    }

    public List<AirtightUpgradeStatus> getCurrentStatusList() {
        return List.copyOf(currentStatusList);
    }

    @Nullable
    protected abstract AirtightUpgrade getUpgradeById(ResourceLocation id);

    protected boolean isValidUpgrade(ItemStack stack) {
        if (stack == player.getItemInHand(sourceHand)) {
            return false;
        }

        Level level = player.level();
        return AirtightItemUpgrades.getAllUpgrades(contentHolder).stream().anyMatch(upgrade -> !getStatus(upgrade).isInstalled() && upgrade.testUpgradeItem(stack, level));
    }

    protected int getMaxSlots() {
        return MATERIAL_SLOT_COUNT;
    }

    protected abstract void updateStatus(ItemStack stack);

    boolean tryInstallUpgrade(ResourceLocation upgradeId) {
        AirtightUpgrade upgrade = getUpgradeById(upgradeId);
        if (upgrade == null) {
            return false;
        }

        AirtightUpgradeStatus status = getStatus(upgrade);
        if (status.isInstalled() || findStatusIndex(upgradeId) < 0) {
            return false;
        }

        if (player.isCreative()) {
            return setStatus(new AirtightUpgradeStatus(upgradeId, true, true));
        }

        ItemStack upgradeStack = menuInventory.getStackInSlot(UPGRADE_SLOT_INDEX);
        if (upgradeStack.isEmpty() || !upgrade.testUpgradeItem(upgradeStack, player.level())) {
            return false;
        }

        menuInventory.extractItem(UPGRADE_SLOT_INDEX, 1, false);
        return setStatus(new AirtightUpgradeStatus(upgradeId, true, true));
    }

    boolean tryToggleUpgrade(ResourceLocation upgradeId) {
        AirtightUpgrade upgrade = getUpgradeById(upgradeId);
        if (upgrade == null) {
            return false;
        }

        AirtightUpgradeStatus status = getStatus(upgrade);
        return canToggleUpgrade(upgrade) && findStatusIndex(upgradeId) >= 0 && setStatus(new AirtightUpgradeStatus(upgradeId, !status.isEnabled(), true));
    }

    @OnlyIn(Dist.CLIENT)
    void sendUpgradeRequest(ResourceLocation upgradeId, boolean install) {
        if (!pendingUpgradeRequests.add(upgradeId)) {
            return;
        }

        CatnipServices.NETWORK.sendToServer(new AirtightUpgradePacket(containerId, upgradeId, install));
    }

    void syncToClient(ServerPlayer player, ResourceLocation upgradeId) {
        ItemStack upgradeStack = menuInventory.getStackInSlot(UPGRADE_SLOT_INDEX).copy();
        CatnipServices.NETWORK.sendToClient(player, new AirtightUpgradeMenuSyncPacket(containerId, upgradeId, List.copyOf(currentStatusList), upgradeStack));
    }

    void applyServerState(ResourceLocation upgradeId, List<AirtightUpgradeStatus> statuses, ItemStack upgradeStack) {
        currentStatusList = new ArrayList<>(statuses);
        menuInventory.setStackInSlot(UPGRADE_SLOT_INDEX, upgradeStack.copy());
        pendingUpgradeRequests.remove(upgradeId);
    }

    private int findStatusIndex(ResourceLocation upgradeId) {
        for (int statusIndex = 0; statusIndex < currentStatusList.size(); statusIndex++) {
            if (!currentStatusList.get(statusIndex).id().equals(upgradeId)) {
                continue;
            }

            return statusIndex;
        }
        return -1;
    }

    private boolean setStatus(AirtightUpgradeStatus status) {
        int statusIndex = findStatusIndex(status.id());
        if (statusIndex < 0) {
            return false;
        }

        currentStatusList.set(statusIndex, status);
        return true;
    }

    public static class InventoryHandler extends ItemStackHandler {
        private @Nullable ItemStack sourceStack;

        public InventoryHandler(int slotCount) {
            super(slotCount);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            if (sourceStack == null) {
                return;
            }

            sourceStack.set(CCBDataComponents.AIRTIGHT_UPGRADABLE_INVENTORY, ItemHelper.containerContentsFromHandler(this));
        }
    }
}
