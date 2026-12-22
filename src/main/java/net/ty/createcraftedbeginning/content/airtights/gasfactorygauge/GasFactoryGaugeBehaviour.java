package net.ty.createcraftedbeginning.content.airtights.gasfactorygauge;

import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.Create;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlock;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlock.PanelSlot;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlockEntity;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelConnection;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelEffectPacket;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelSupportBehaviour;
import com.simibubi.create.content.logistics.packager.IdentifiedInventory;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import com.simibubi.create.content.logistics.packagerLink.RequestPromise;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.ItemUseType;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import net.createmod.catnip.lang.LangBuilder;
import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.ty.createcraftedbeginning.advancement.CCBAdvancementBehaviour;
import net.ty.createcraftedbeginning.advancement.GasPackagingAdvancements;
import net.ty.createcraftedbeginning.content.airtights.gasfactorygauge.GasFactoryGaugeRestockController.Result;
import net.ty.createcraftedbeginning.content.airtights.gasfactorygauge.GasFactoryGaugeRestockController.Status;
import net.ty.createcraftedbeginning.content.airtights.gasfilter.VirtualGasItems;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.GasPackagerBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.GasRequestFormat;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.gasunpackager.GasUnpackagerBlockEntity;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.gas.visual.GasUnitFormat;
import net.ty.createcraftedbeginning.platform.client.ClientScreenBridge;
import net.ty.createcraftedbeginning.registry.CCBItems;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.UUID;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasFactoryGaugeBehaviour extends FactoryPanelBehaviour {
    private static final int BOARD_MAX_VALUE = 100;
    private static final int[] ROW_MULTIPLIERS = {1, 10, 100, 1000, 10000};

    public static final int MAX_TARGET_AMOUNT = BOARD_MAX_VALUE * ROW_MULTIPLIERS[ROW_MULTIPLIERS.length - 1];

    static final String COMPOUND_KEY_GAS_GAUGE = "CCBGasGauge";
    private static final String COMPOUND_KEY_GAS_RESTOCKER = "GasRestocker";
    private static final String COMPOUND_KEY_TASK_EDITOR_ID = "TaskEditorId";

    private boolean gasRestocker;
    private int virtualStock = -1;
    private UUID configurationId = UUID.randomUUID();

    public GasFactoryGaugeBehaviour(FactoryPanelBlockEntity blockEntity, PanelSlot slot) {
        super(blockEntity, slot);
    }

    private static int toGasAmount(ValueSettings settings) {
        int row = Mth.clamp(settings.row(), 0, ROW_MULTIPLIERS.length - 1);
        int settingValue = Mth.clamp(settings.value(), 0, BOARD_MAX_VALUE);
        return Math.min(settingValue * ROW_MULTIPLIERS[row], MAX_TARGET_AMOUNT);
    }

    private static @Nullable PackagerBlockEntity gasRestockTarget(@Nullable BlockEntity target) {
        if (target instanceof GasPackagerBlockEntity packager) {
            return packager;
        }

        if (target instanceof GasUnpackagerBlockEntity unpackager) {
            return unpackager;
        }

        return null;
    }

    @Override
    public void tick() {
        GasPackagingAdvancements.withGauge(blockEntity.getBehaviour(CCBAdvancementBehaviour.TYPE), super::tick);
    }

    @Override
    public void onShortInteract(Player player, InteractionHand hand, Direction side, BlockHitResult hitResult) {
        if (!mayInteract(player)) {
            player.displayClientMessage(CCBLang.translate("gui.gas_factory_gauge.protected").style(ChatFormatting.RED).component(), true);
            return;
        }

        Level level = getWorld();
        ItemStack heldStack = player.getItemInHand(hand);
        if (!getFilter().isEmpty() || heldStack.isEmpty()) {
            super.onShortInteract(player, hand, side, hitResult);
            return;
        }

        if (level.isClientSide() || !selectGas(player, heldStack)) {
            return;
        }

        resetTimerSlightly();
    }

    @Override
    public boolean mayInteract(Player player) {
        return isActive() && Create.LOGISTICS.mayInteract(network, player);
    }

    @Override
    public void read(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        CompoundTag panelTag = compoundTag.getCompound(slot.getSerializedName());
        gasRestocker = panelTag.getBoolean(COMPOUND_KEY_GAS_RESTOCKER);
        super.read(compoundTag, provider, clientPacket);
        if (clientPacket && isActive() && panelTag.hasUUID(COMPOUND_KEY_TASK_EDITOR_ID)) {
            configurationId = panelTag.getUUID(COMPOUND_KEY_TASK_EDITOR_ID);
        }
        activeCraftingArrangement = List.of();
        upTo = true;
        count = Mth.clamp(count, 0, MAX_TARGET_AMOUNT);
        ItemStack gasFilter = getFilter();
        if (gasFilter.isEmpty() || VirtualGasItems.isVirtualItem(gasFilter)) {
            return;
        }

        super.setFilter(ItemStack.EMPTY);
    }

    @Override
    public void write(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.write(compoundTag, provider, clientPacket);
        if (!isActive()) {
            return;
        }

        CompoundTag panelTag = compoundTag.getCompound(slot.getSerializedName());
        panelTag.putBoolean(COMPOUND_KEY_GAS_GAUGE, true);
        panelTag.putBoolean(COMPOUND_KEY_GAS_RESTOCKER, gasRestocker);
        if (!clientPacket) {
            return;
        }

        panelTag.putUUID(COMPOUND_KEY_TASK_EDITOR_ID, configurationId);
    }

    @Override
    public MutableComponent formatValue(ValueSettings value) {
        if (value.value() == 0) {
            return CCBLang.translateDirect("gui.gas_factory_gauge.inactive");
        }

        return CCBLang.text(GasUnitFormat.formatPrecise(toGasAmount(value))).component();
    }

    @Override
    public boolean setFilter(ItemStack stack) {
        if (stack.isEmpty()) {
            return super.setFilter(ItemStack.EMPTY);
        }

        return VirtualGasItems.isVirtualItem(stack) && super.setFilter(stack.copyWithCount(1));
    }

    @Override
    public void setValueSettings(Player player, ValueSettings settings, boolean ctrlDown) {
        if (!mayInteract(player)) {
            return;
        }

        int targetAmount = toGasAmount(settings);
        if (count == targetAmount && upTo) {
            return;
        }

        count = targetAmount;
        upTo = true;
        panelBE().redraw = true;
        blockEntity.setChanged();
        blockEntity.sendData();
        playFeedbackSound(this);
        resetTimerSlightly();
        notifyLinkedRedstoneOutputs();
    }

    @Override
    public ValueSettingsBoard createBoard(Player player, BlockHitResult hitResult) {
        List<Component> rowLabels = List.of(CCBLang.text("×1GU").component(), CCBLang.text("×10GU").component(), CCBLang.text("×100GU").component(), CCBLang.text("×1kGU").component(), CCBLang.text("×10kGU").component());
        return new ValueSettingsBoard(CCBLang.translateDirect("gui.gas_factory_gauge.target_amount"), BOARD_MAX_VALUE, 10, rowLabels, new ValueSettingsFormatter(this::formatValue));
    }

    @Override
    public ValueSettings getValueSettings() {
        int targetAmount = Mth.clamp(count, 0, MAX_TARGET_AMOUNT);
        if (targetAmount == 0) {
            return new ValueSettings(0, 0);
        }

        for (int row = 0; row < ROW_MULTIPLIERS.length; row++) {
            int multiplier = ROW_MULTIPLIERS[row];
            if (targetAmount > multiplier * BOARD_MAX_VALUE) {
                continue;
            }

            int displayedValue = Math.max(1, (targetAmount + multiplier / 2) / multiplier);
            return new ValueSettings(row, Mth.clamp(displayedValue, 1, BOARD_MAX_VALUE));
        }

        return new ValueSettings(ROW_MULTIPLIERS.length - 1, BOARD_MAX_VALUE);
    }

    @Override
    public int getLevelInStorage() {
        if (virtualStock >= 0 && blockEntity.isVirtual()) {
            return virtualStock;
        }

        return super.getLevelInStorage();
    }

    @Override
    public int getPromised() {
        if (virtualStock >= 0 && blockEntity.isVirtual()) {
            return restockerPromises.getTotalPromisedAndRemoveExpired(getFilter(), -1);
        }

        return super.getPromised();
    }

    @Override
    public MutableComponent getAmountTip() {
        return CCBLang.translateDirect("gui.gas_factory_gauge.hold_to_set_amount");
    }

    @Override
    public MutableComponent getCountLabelForValueBox() {
        if (getFilter().isEmpty()) {
            return Component.empty();
        }

        if (waitingForNetwork) {
            return CCBLang.text("?").component();
        }

        String storedText = GasRequestFormat.formatPanelAmount(getLevelInStorage());
        if (count == 0) {
            return CCBLang.text(storedText).color(0xF1EFE8).component();
        }

        int color;
        if (satisfied) {
            color = 0xD7FFA8;
        }
        else if (promisedSatisfied) {
            color = 0xFFCD75;
        }
        else {
            color = 0xFFBFA8;
        }
        LangBuilder label = CCBLang.text(storedText).color(color);
        if (getPromised() != 0) {
            label.add(CCBLang.text("⏶"));
        }

        return label.add(CCBLang.text("/").style(ChatFormatting.WHITE)).add(CCBLang.text(GasRequestFormat.formatPanelAmount(count)).color(0xF1EFE8)).component();
    }

    @Override
    public void displayScreen(Player player) {
        ClientScreenBridge.openGasFactoryGaugeScreen(getPanelPosition(), player);
    }

    @Override
    public ItemRequirement getRequiredItems() {
        if (!isActive()) {
            return ItemRequirement.NONE;
        }

        return new ItemRequirement(ItemUseType.CONSUME, CCBItems.GAS_FACTORY_GAUGE.asStack());
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return GasFactoryGaugeSetGasMenu.create(containerId, playerInventory, this);
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (!isActive() || getWorld().isClientSide()) {
            return;
        }

        BlockPos behind = getPos().relative(FactoryPanelBlock.connectedDirection(blockEntity.getBlockState()).getOpposite());
        if (!getWorld().isLoaded(behind)) {
            return;
        }

        boolean attached = gasRestockTarget(getWorld().getBlockEntity(behind)) != null;
        if (gasRestocker == attached) {
            return;
        }

        gasRestocker = attached;
        panelBE().redraw = true;
        blockEntity.notifyUpdate();
    }

    @Override
    public void writeSafe(CompoundTag tag, Provider provider) {
        super.writeSafe(tag, provider);
        if (!isActive()) {
            return;
        }

        tag.getCompound(slot.getSerializedName()).putBoolean(COMPOUND_KEY_GAS_GAUGE, true);
    }

    @Override
    public boolean isMissingAddress() {
        return (!targetedBy.isEmpty() || isGasRestocker()) && count != 0 && recipeAddress.isBlank();
    }

    public void performGasRestock() {
        ItemStack gasToken = getFilter();
        if (!VirtualGasItems.isVirtualItem(gasToken)) {
            return;
        }

        PackagerBlockEntity packager = getGasPackager();
        IdentifiedInventory excludedInventory;
        if (packager instanceof GasUnpackagerBlockEntity unpackager) {
            excludedInventory = unpackager.getIdentifiedGasInventory();
        }
        else if (packager instanceof GasPackagerBlockEntity gasPackager) {
            excludedInventory = gasPackager.getIdentifiedGasInventory();
        }
        else {
            return;
        }

        if (excludedInventory == null) {
            return;
        }

        Result restockResult = GasFactoryGaugeRestockController.request(network, gasToken, excludedInventory, count, getPromised(), getLevelInStorage(), recipeAddress);
        if (restockResult.status() != Status.NONE) {
            sendGasStatus(restockResult.status() == Status.SUCCESS);
        }
        if (restockResult.promisedGas() == null) {
            return;
        }

        restockerPromises.add(new RequestPromise(restockResult.promisedGas()));
    }

    public void setVirtualStock(int amount) {
        if (blockEntity.isVirtual()) {
            virtualStock = amount;
        }
    }

    public boolean isGasRestocker() {
        if (blockEntity.isVirtual()) {
            return panelBE().restocker;
        }

        return gasRestocker;
    }

    public @Nullable PackagerBlockEntity getGasPackager() {
        Level level = getWorld();
        BlockPos behind = getPos().relative(FactoryPanelBlock.connectedDirection(blockEntity.getBlockState()).getOpposite());
        if (level == null || !level.isLoaded(behind)) {
            return null;
        }

        return gasRestockTarget(level.getBlockEntity(behind));
    }

    UUID getConfigurationId() {
        return configurationId;
    }

    boolean selectGas(Player player, ItemStack source) {
        List<ItemStack> tokens = VirtualGasItems.createVirtualItems(source);
        if (tokens.size() == 1) {
            return setFilter(tokens.getFirst());
        }

        if (tokens.isEmpty()) {
            player.displayClientMessage(CCBLang.translateDirect("gui.warnings.empty_gas_source", source.getHoverName()).withStyle(ChatFormatting.RED), true);
        }
        else {
            player.displayClientMessage(CCBLang.translateDirect("gui.warnings.requires_single_gas").withStyle(ChatFormatting.RED), true);
        }
        AllSoundEvents.DENY.playOnServer(player.level(), player.blockPosition(), 1, 1);
        return false;
    }

    private void notifyLinkedRedstoneOutputs() {
        if (getWorld().isClientSide()) {
            return;
        }

        for (FactoryPanelConnection connection : targetedByLinks.values()) {
            if (!getWorld().isLoaded(connection.from.pos())) {
                continue;
            }

            FactoryPanelSupportBehaviour link = linkAt(getWorld(), connection);
            if (link == null || link.isOutput()) {
                continue;
            }

            link.notifyLink();
        }
    }

    private void sendGasStatus(boolean success) {
        if (!(getWorld() instanceof ServerLevel serverLevel)) {
            return;
        }

        FactoryPanelEffectPacket effectPacket = new FactoryPanelEffectPacket(getPanelPosition(), getPanelPosition(), success);
        CatnipServices.NETWORK.sendToClientsAround(serverLevel, getPos(), 64, effectPacket);
    }
}
