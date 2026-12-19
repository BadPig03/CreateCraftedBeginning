package net.ty.createcraftedbeginning.mixin.client.create;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.stockTicker.CraftableBigItemStack;
import com.simibubi.create.content.logistics.stockTicker.StockKeeperRequestMenu;
import com.simibubi.create.content.logistics.stockTicker.StockKeeperRequestScreen;
import com.simibubi.create.content.logistics.stockTicker.StockTickerBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;
import com.simibubi.create.foundation.gui.menu.AbstractSimiContainerScreen;
import net.createmod.catnip.data.Couple;
import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.ty.createcraftedbeginning.client.stockkeeper.GasRequestSteps;
import net.ty.createcraftedbeginning.client.stockkeeper.GasRequestTooltips;
import net.ty.createcraftedbeginning.client.stockkeeper.StockKeeperCrafting;
import net.ty.createcraftedbeginning.client.stockkeeper.StockKeeperRequestRendering;
import net.ty.createcraftedbeginning.content.airtights.gasfilter.VirtualGasItems;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.GasCraftableBigItemStack;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.GasOrderChanges;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.GasOrderChanges.Change;
import net.ty.createcraftedbeginning.content.breezes.breezecooler.BreezeCoolerBlockEntity;
import net.ty.createcraftedbeginning.content.magmacubeburner.MagmaCubeBurnerBlockEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.lang.ref.WeakReference;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = StockKeeperRequestScreen.class, remap = false)
public abstract class StockKeeperRequestScreenMixin extends AbstractSimiContainerScreen<StockKeeperRequestMenu> {
    @Unique
    private WeakReference<BreezeCoolerBlockEntity> ccb$breeze = new WeakReference<>(null);
    @Unique
    private WeakReference<MagmaCubeBurnerBlockEntity> ccb$magma = new WeakReference<>(null);
    @Shadow
    private StockTickerBlockEntity blockEntity;
    @Shadow
    private WeakReference<BlazeBurnerBlockEntity> blaze;
    @Shadow
    private int windowHeight;
    @Shadow
    private List<BigItemStack> itemsToOrder;
    @Shadow
    private List<List<BigItemStack>> displayedItems;
    @Shadow
    private boolean canRequestCraftingPackage;

    private StockKeeperRequestScreenMixin(StockKeeperRequestMenu container, Inventory inv, Component title) {
        super(container, inv, title);
    }

    @Shadow
    @Nullable
    protected abstract BigItemStack getOrderForItem(ItemStack stack);

    @Shadow
    protected abstract Couple<Integer> getHoveredSlot(int mouseX, int mouseY);

    @Shadow
    protected abstract int getMaxScroll();

    @Unique
    private void ccb$changeDirectGasOrder(BigItemStack entry, boolean orderClicked, boolean remove, int transfer, boolean exactStep) {
        if (transfer <= 0) {
            return;
        }

        int available = blockEntity.getLastClientsideStockSnapshotAsSummary().getCountOf(entry.stack);
        BigItemStack order = orderClicked ? entry : getOrderForItem(entry.stack);
        Change change = GasOrderChanges.apply(itemsToOrder, order, entry.stack, available, remove, transfer, exactStep);
        switch (change) {
            case ADDED -> {
                playUiSound(SoundEvents.WOOL_STEP, 0.75f, 1.2f);
                playUiSound(SoundEvents.BAMBOO_WOOD_STEP, 0.75f, 0.8f);
            }
            case REMOVED -> {
                playUiSound(SoundEvents.WOOL_STEP, 0.75f, 1.8f);
                playUiSound(SoundEvents.BAMBOO_WOOD_STEP, 0.75f, 1.8f);
            }
            case UPDATED -> playUiSound(AllSoundEvents.SCROLL_VALUE.getMainEvent(), 0.25f, 1.2f);
        }
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void ccb$init(StockKeeperRequestMenu container, Inventory inv, Component title, CallbackInfo callback) {
        if (blockEntity == null) {
            return;
        }

        Level level = blockEntity.getLevel();
        if (level == null) {
            return;
        }

        BlockPos tickerPos = blockEntity.getBlockPos();
        for (Direction side : Iterate.horizontalDirections) {
            BlockPos pos = tickerPos.relative(side);
            if (!level.isLoaded(pos)) {
                continue;
            }

            BlockEntity keeper = level.getBlockEntity(pos);
            if (keeper instanceof MagmaCubeBurnerBlockEntity magma) {
                ccb$magma = new WeakReference<>(magma);
                return;
            }

            if (!(keeper instanceof BreezeCoolerBlockEntity breeze)) {
                continue;
            }

            ccb$breeze = new WeakReference<>(breeze);
            return;
        }
    }

    @Inject(method = "renderBg", at = @At("TAIL"))
    private void ccb$renderBg(GuiGraphics graphics, float partialTicks, int mouseX, int mouseY, CallbackInfo callback) {
        if (minecraft == null || minecraft.level == null) {
            return;
        }

        BlazeBurnerBlockEntity burner = blaze.get();
        boolean hasBlaze = burner != null && !burner.isRemoved();
        MagmaCubeBurnerBlockEntity magma = ccb$magma.get();
        if (magma != null && !magma.isRemoved()) {
            StockKeeperRequestRendering.renderMagma(graphics, minecraft.level, magma, hasBlaze, getGuiLeft(), getGuiTop(), windowHeight);
            return;
        }

        BreezeCoolerBlockEntity breeze = ccb$breeze.get();
        if (breeze == null || breeze.isRemoved()) {
            return;
        }

        StockKeeperRequestRendering.renderBreeze(graphics, minecraft.level, breeze, hasBlaze, getGuiLeft(), getGuiTop(), windowHeight);
    }

    @WrapOperation(method = "containerTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;closeContainer()V"))
    private void ccb$containerTick(Player player, Operation<Void> original) {
        BreezeCoolerBlockEntity breeze = ccb$breeze.get();
        MagmaCubeBurnerBlockEntity magma = ccb$magma.get();
        if (breeze != null && !breeze.isRemoved() || magma != null && !magma.isRemoved()) {
            return;
        }

        original.call(player);
    }

    @SuppressWarnings("DataFlowIssue")
    @WrapOperation(method = "renderForeground", order = 1100, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;renderTooltip(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;II)V"))
    private void ccb$renderForeground(GuiGraphics graphics, Font font, ItemStack stack, int mouseX, int mouseY, Operation<Void> original, @Local BigItemStack entry, @Local Couple<Integer> hoveredSlot) {
        StockKeeperRequestScreen screen = (StockKeeperRequestScreen) (Object) this;
        if (!VirtualGasItems.isVirtualItem(stack) || Minecraft.getInstance().screen != screen || !ItemStack.isSameItemSameComponents(stack, entry.stack)) {
            original.call(graphics, font, stack, mouseX, mouseY);
            return;
        }

        List<Component> tooltip = GasRequestTooltips.getTooltipLines(screen, entry, hoveredSlot.getFirst() == -1);
        graphics.renderComponentTooltip(font, tooltip, mouseX, mouseY, stack);
    }

    @SuppressWarnings("MethodMayBeStatic")
    @WrapOperation(method = "renderItemEntry", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/logistics/stockTicker/StockKeeperRequestScreen;drawItemCount(Lnet/minecraft/client/gui/GuiGraphics;II)V"))
    private void ccb$renderItemEntry(StockKeeperRequestScreen screen, GuiGraphics graphics, int count, int customCount, Operation<Void> original, @Local(argsOnly = true) BigItemStack entry) {
        if (VirtualGasItems.isVirtualItem(entry.stack)) {
            StockKeeperRequestRendering.drawGasCount(graphics, customCount);
            return;
        }

        original.call(screen, graphics, count, customCount);
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void ccb$mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY, CallbackInfoReturnable<Boolean> callback) {
        Couple<Integer> hoveredSlot = getHoveredSlot((int) mouseX, (int) mouseY);
        int row = hoveredSlot.getFirst();
        int column = hoveredSlot.getSecond();
        if (row == -1 && column == -1 || row >= 0 && !hasShiftDown() && getMaxScroll() != 0) {
            return;
        }

        boolean recipeClicked = row == -2;
        if (recipeClicked) {
            return;
        }

        boolean orderClicked = row == -1;
        BigItemStack entry = orderClicked ? itemsToOrder.get(column) : displayedItems.get(row).get(column);
        if (!VirtualGasItems.isVirtualItem(entry.stack)) {
            return;
        }

        boolean control = hasControlDown();
        int step = GasRequestSteps.getStep(hasAltDown(), control, hasShiftDown()) * (orderClicked ? 1 : 10);
        int transfer = Mth.ceil(Math.abs(scrollY) * step);
        if (transfer <= 0) {
            callback.setReturnValue(true);
            return;
        }

        ccb$changeDirectGasOrder(entry, orderClicked, scrollY < 0, transfer, control);
        callback.setReturnValue(true);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void ccb$mouseClicked(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> callback) {
        if (button != 0 && button != 1) {
            return;
        }

        Couple<Integer> hoveredSlot = getHoveredSlot((int) mouseX, (int) mouseY);
        int row = hoveredSlot.getFirst();
        int column = hoveredSlot.getSecond();
        if (row == -1 && column == -1 || row == -2) {
            return;
        }

        boolean orderClicked = row == -1;
        BigItemStack entry = orderClicked ? itemsToOrder.get(column) : displayedItems.get(row).get(column);
        if (!VirtualGasItems.isVirtualItem(entry.stack)) {
            return;
        }

        boolean remove = orderClicked || button == 1;
        boolean alt = hasAltDown();
        boolean control = hasControlDown();
        boolean shift = hasShiftDown();
        if (!orderClicked && !alt && !control) {
            int step = shift ? 10000 : 1000;
            ccb$changeDirectGasOrder(entry, false, remove, step, true);
        }
        else {
            int step = GasRequestSteps.getStep(alt, control, shift) * (orderClicked ? 1 : 10);
            ccb$changeDirectGasOrder(entry, orderClicked, remove, step, control);
        }

        callback.setReturnValue(true);
    }

    @Inject(method = "requestCraftable", at = @At("HEAD"), cancellable = true)
    private void ccb$requestCraftable(CraftableBigItemStack craftable, int requestedDifference, CallbackInfo callback) {
        if (!(craftable instanceof GasCraftableBigItemStack gasCraftable)) {
            return;
        }

        StockKeeperCrafting.requestCraftable(this, gasCraftable, requestedDifference);
        callback.cancel();
    }

    @Inject(method = "updateCraftableAmounts", at = @At("HEAD"), cancellable = true)
    private void ccb$updateCraftableAmounts(CallbackInfo callback) {
        if (!StockKeeperCrafting.hasGasCraftable(this)) {
            return;
        }

        StockKeeperCrafting.updateCraftableAmounts(this);
        canRequestCraftingPackage = true;
        callback.cancel();
    }
}
