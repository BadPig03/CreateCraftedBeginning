package net.ty.createcraftedbeginning.gas.behaviour;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.logistics.filter.FilterItem;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.utility.CreateLang;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags.Items;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.content.airtights.gasfilter.FilterInstallation;
import net.ty.createcraftedbeginning.content.airtights.gasfilter.GasFilters;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.gas.interaction.GasInteractionFeedback;
import net.ty.createcraftedbeginning.platform.client.ClientContextBridge;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.Consumer;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class GasFilteringBehaviour extends BlockEntityBehaviour implements ValueSettingsBehaviour {
    public static final BehaviourType<GasFilteringBehaviour> TYPE = new BehaviourType<>();

    private static final String COMPOUND_KEY_FILTER = "Filter";
    private static final String COMPOUND_KEY_FILTERING = "Filtering";

    private final ValueBoxTransform slotPositioning;

    private ItemStack filter;
    private Predicate<GasStack> compiledFilter;
    private Consumer<ItemStack> callback;

    public GasFilteringBehaviour(SmartBlockEntity blockEntity, ValueBoxTransform slot) {
        super(blockEntity);
        filter = ItemStack.EMPTY;
        compiledFilter = GasFilters.compile(ItemStack.EMPTY);
        slotPositioning = slot;
        callback = ignoredStack -> {};
    }

    private static int findFilterSlot(Inventory inventory, ItemStack filter) {
        int configured = -1;
        int size = inventory.getContainerSize();
        for (int slot = 0; slot < size; slot++) {
            ItemStack candidate = inventory.getItem(slot);
            if (!ItemStack.isSameItem(candidate, filter)) {
                continue;
            }

            if (candidate.isComponentsPatchEmpty()) {
                return slot;
            }

            if (configured >= 0) {
                continue;
            }

            configured = slot;
        }
        return configured;
    }

    @Override
    public BehaviourType<?> getType() {
        return TYPE;
    }

    @Override
    public void read(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.read(compoundTag, provider, clientPacket);
        storeFilter(ItemStack.parseOptional(provider, compoundTag.getCompound(COMPOUND_KEY_FILTER)));
    }

    @Override
    public void write(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.write(compoundTag, provider, clientPacket);
        compoundTag.put(COMPOUND_KEY_FILTER, filter.saveOptional(provider));
    }

    @Override
    public boolean isSafeNBT() {
        return true;
    }

    @Override
    public ItemRequirement getRequiredItems() {
        return FilterInstallation.requirement(filter);
    }

    @Override
    public boolean testHit(Vec3 hit) {
        Vec3 localHit = hit.subtract(Vec3.atLowerCornerOf(blockEntity.getBlockPos()));
        return slotPositioning.testHit(getWorld(), getPos(), blockEntity.getBlockState(), localHit);
    }

    @Override
    public boolean isActive() {
        return true;
    }

    @Override
    public ValueBoxTransform getSlotPositioning() {
        return slotPositioning;
    }

    @Override
    public @Nullable ValueSettingsBoard createBoard(Player player, BlockHitResult hitResult) {
        return null;
    }

    @Override
    public void setValueSettings(Player player, ValueSettings settings, boolean ctrlDown) {
    }

    @Override
    public @Nullable ValueSettings getValueSettings() {
        return null;
    }

    @Override
    public boolean acceptsValueSettings() {
        return false;
    }

    @Override
    public String getClipboardKey() {
        return COMPOUND_KEY_FILTERING;
    }

    @Override
    public boolean writeToClipboard(Provider provider, CompoundTag compoundTag, Direction side) {
        compoundTag.put(COMPOUND_KEY_FILTER, filter.saveOptional(provider));
        return true;
    }

    @Override
    public boolean readFromClipboard(Provider registries, CompoundTag compoundTag, Player player, Direction side, boolean simulate) {
        if (!mayInteract(player) || !compoundTag.contains(COMPOUND_KEY_FILTER)) {
            return false;
        }

        ItemStack filterItem = ItemStack.parseOptional(registries, compoundTag.getCompound(COMPOUND_KEY_FILTER));
        if (!filterItem.isEmpty() && !GasFilters.isFilter(filterItem)) {
            return false;
        }

        if (simulate || getWorld().isClientSide) {
            return true;
        }

        if (player.isCreative() || ItemStack.isSameItem(filter, filterItem)) {
            setFilter(filterItem);
            return true;
        }

        Inventory inventory = player.getInventory();
        boolean install = filterItem.getItem() instanceof FilterItem;
        int payment = install ? findFilterSlot(inventory, filterItem) : -1;
        if (install && payment < 0) {
            player.displayClientMessage(CreateLang.translate("logistics.filter.requires_item_in_inventory", filterItem.getHoverName().copy().withStyle(ChatFormatting.WHITE)).style(ChatFormatting.RED).component(), true);
            AllSoundEvents.DENY.playOnServer(player.level(), player.blockPosition(), 1, 1);
            return false;
        }

        ItemStack previous = filter;
        setFilter(filterItem);
        if (install) {
            inventory.removeItem(payment, 1);
        }

        if (previous.getItem() instanceof FilterItem) {
            inventory.placeItemBackInInventory(previous.copy());
        }
        return true;
    }

    @Override
    public void onShortInteract(Player player, InteractionHand hand, Direction side, BlockHitResult hitResult) {
        Level level = getWorld();
        if (level.isClientSide) {
            return;
        }

        ItemStack heldItem = player.getItemInHand(hand);
        if (AllBlocks.MECHANICAL_ARM.isIn(heldItem) || heldItem.is(Items.TOOLS_WRENCH)) {
            return;
        }

        if (!heldItem.isEmpty() && !GasFilters.isFilter(heldItem)) {
            GasInteractionFeedback.sendWarningFeedback(player, "gui.warnings.invalid_item", heldItem.getHoverName());
            return;
        }

        ItemStack previous = filter;
        setFilter(heldItem);
        boolean creative = player.isCreative();
        if (!creative && heldItem.getItem() instanceof FilterItem) {
            heldItem.shrink(1);
        }

        Inventory inventory = player.getInventory();
        if (previous.getItem() instanceof FilterItem && (!creative || !inventory.contains(previous))) {
            inventory.placeItemBackInInventory(previous.copy());
        }

        level.playSound(null, getPos(), SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.25f, 0.1f);
    }

    @Override
    public int netId() {
        return 2;
    }

    public ItemStack getFilter() {
        return filter;
    }

    public boolean test(GasStack gasStack) {
        return compiledFilter.test(gasStack);
    }

    public GasFilteringBehaviour withCallback(Consumer<ItemStack> filterCallback) {
        callback = filterCallback;
        return this;
    }

    public MutableComponent getLabel() {
        return CCBLang.translateDirect("gui.gas_filter");
    }

    public MutableComponent getTip() {
        String translationKey = filter.isEmpty() ? "gui.filter.click_to_set" : "gui.filter.click_to_replace";
        return CCBLang.translateDirect(translationKey);
    }

    public float getRenderDistance() {
        return ClientContextBridge.getFilterItemRenderDistance();
    }

    private void storeFilter(ItemStack stack) {
        filter = GasFilters.normalizeStack(stack);
        compiledFilter = GasFilters.compile(filter);
    }

    private void setFilter(ItemStack stack) {
        if (ItemStack.isSameItemSameComponents(filter, stack)) {
            return;
        }

        storeFilter(stack);
        callback.accept(filter);
        blockEntity.setChanged();
        blockEntity.sendData();
    }
}
