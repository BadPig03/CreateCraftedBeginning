package net.ty.createcraftedbeginning.content.airtights.gascanister;

import net.createmod.catnip.gui.element.GuiGameElement;
import net.createmod.catnip.theme.Color;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw.Layer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.config.CCBClient.Overlays;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.content.airtights.gascanister.GasCanisterOverlayPacket.Source;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerClients;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerClients.DisplayedGasState;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerClients.OverlayReadings;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.gas.visual.GasUnitFormat;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;
import net.ty.createcraftedbeginning.registry.CCBItems;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Optional;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@OnlyIn(Dist.CLIENT)
public enum GasCanisterOverlay implements Layer {
    INSTANCE;

    public static final ResourceLocation RESOURCE = CCBAPI.asResource("gas_canister_overlay");
    private static final int ICON_SIZE = 16;
    private static final int ICON_GAP = 2;
    private static final int HOTBAR_EDGE = 92;
    private static final int OFFHAND_WIDTH = 29;
    private static final int SCREEN_MARGIN = 2;

    @Override
    public void render(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
        Minecraft client = Minecraft.getInstance();
        Overlays overlays = CCBConfig.client().overlays;
        if (client.options.hideGui || !overlays.showCurrentGasInfo.get()) {
            return;
        }

        LocalPlayer player = client.player;
        if (player == null || player.isCreative() || player.isSpectator()) {
            return;
        }

        OverlayReadings readings = CanisterContainerClients.getSyncedOverlayReadings();
        DisplayedGasState primary = readings.primary();
        if (!primary.synced() || primary.maxAmount() < 0) {
            return;
        }

        ItemStack mainHand = player.getMainHandItem();
        ItemStack offhand = player.getOffhandItem();
        boolean holdingCannon = mainHand.is(CCBItems.AIRTIGHT_CANNON) || offhand.is(CCBItems.AIRTIGHT_CANNON);
        boolean hasGasEquipment = mainHand.is(CCBItems.AIRTIGHT_HANDHELD_DRILL) || mainHand.is(CCBItems.AIRTIGHT_EXTEND_ARM) || offhand.is(CCBItems.AIRTIGHT_EXTEND_ARM) || player.getItemBySlot(EquipmentSlot.HEAD).is(CCBItems.AIRTIGHT_HELMET) || player.getItemBySlot(EquipmentSlot.CHEST).is(CCBItems.AIRTIGHT_CHESTPLATE) || player.getItemBySlot(EquipmentSlot.LEGS).is(CCBItems.AIRTIGHT_LEGGINGS) || player.getItemBySlot(EquipmentSlot.FEET).is(CCBItems.AIRTIGHT_BOOTS);
        if (!holdingCannon && !hasGasEquipment) {
            return;
        }

        DisplayedGasState equipmentSource = readings.equipment();
        boolean showEquipment = hasGasEquipment && equipmentSource.isBarVisible();
        if (!holdingCannon && !showEquipment) {
            return;
        }

        Font font = client.font;
        int screenWidth = guiGraphics.guiWidth();
        int maxTitleWidth = screenWidth - 2 * SCREEN_MARGIN - ICON_SIZE - ICON_GAP;
        boolean showAmmo = holdingCannon && (!showEquipment || equipmentSource != primary);
        SupplyReading ammo = null;
        SupplyReading equipment = null;
        if (showAmmo) {
            ammo = new SupplyReading(font, primary, maxTitleWidth);
        }
        if (showEquipment) {
            equipment = new SupplyReading(font, equipmentSource, maxTitleWidth);
        }

        int center = screenWidth / 2;
        int leftEdge = center - HOTBAR_EDGE;
        int rightEdge = center + HOTBAR_EDGE;
        if (!offhand.isEmpty()) {
            if (player.getMainArm() == HumanoidArm.RIGHT) {
                leftEdge -= OFFHAND_WIDTH;
            }
            else {
                rightEdge += OFFHAND_WIDTH;
            }
        }

        if (ammo != null && ammo.width() > leftEdge - SCREEN_MARGIN || equipment != null && equipment.width() > screenWidth - rightEdge - SCREEN_MARGIN) {
            if (ammo != null) {
                ammo.hideCapacity(font);
            }
            if (equipment != null) {
                equipment.hideCapacity(font);
            }
        }

        int ammoEdge = ammo == null ? leftEdge : Math.max(leftEdge, SCREEN_MARGIN + ammo.width());
        int equipmentEdge = equipment == null ? rightEdge : Math.min(rightEdge, screenWidth - SCREEN_MARGIN - equipment.width());
        int y = guiGraphics.guiHeight() - 19 + overlays.gasInfoYOffset.get();
        if (ammo != null && ammoEdge > leftEdge || equipment != null && equipmentEdge < rightEdge) {
            y -= 64;
        }

        int xOffset = overlays.gasInfoXOffset.get();
        if (ammo != null) {
            int ammoY = y;
            if (equipment != null && ammoEdge + ICON_GAP > equipmentEdge) {
                ammoY -= 2 * font.lineHeight + ICON_GAP;
            }
            ammo.draw(guiGraphics, font, ammoEdge - ICON_SIZE + xOffset, ammoY, true);
        }
        if (equipment == null) {
            return;
        }

        equipment.draw(guiGraphics, font, equipmentEdge + xOffset, y, false);
    }

    private static final class SupplyReading {
        private static final ItemStack CANISTER = new ItemStack(CCBItems.GAS_CANISTER.asItem());
        private static final ItemStack CREATIVE_CANISTER = new ItemStack(CCBItems.CREATIVE_GAS_CANISTER.asItem());
        private static final ItemStack PACK = new ItemStack(CCBItems.GAS_CANISTER_PACK.asItem());

        private final int packType;
        private final Component title;
        private final int titleWidth;
        private final Component amount;
        private Component displayedAmount;
        private int amountWidth;

        private SupplyReading(Font font, DisplayedGasState source, int maxTitleWidth) {
            packType = source.packType();
            GasStack gas = source.content();
            Component fullTitle = CCBLang.gasName(gas).style(ChatFormatting.GOLD).component();
            int fullWidth = font.width(fullTitle);
            if (fullWidth > maxTitleWidth) {
                MutableComponent clipped = Component.empty().withStyle(ChatFormatting.GOLD);
                font.substrByWidth(fullTitle, maxTitleWidth - font.width("…")).visit((style, text) -> {
                    clipped.append(Component.literal(text).withStyle(style));
                    return Optional.empty();
                }, Style.EMPTY);
                title = clipped.append("…");
                titleWidth = font.width(title);
            }
            else {
                title = fullTitle;
                titleWidth = fullWidth;
            }

            if (source.creative()) {
                amount = CCBLang.translateDirect("gui.gas_container.infinity").withStyle(ChatFormatting.GOLD);
                displayedAmount = amount;
            }
            else {
                long stored = gas.getAmount();
                long capacity = source.maxAmount();
                int color = Color.mixColors(CanisterDisplayColors.COLOR_RED, CanisterDisplayColors.COLOR_WHITE, Mth.clamp(2.0f * stored / capacity, 0.0f, 1.0f));
                amount = GasUnitFormat.amount(stored).color(color).component();
                displayedAmount = amount.copy().append(CCBLang.text(" / ").style(ChatFormatting.WHITE).component()).append(GasUnitFormat.amount(capacity).style(ChatFormatting.GRAY).component());
            }
            amountWidth = font.width(displayedAmount);
        }

        private void hideCapacity(Font font) {
            if (displayedAmount == amount) {
                return;
            }

            displayedAmount = amount;
            amountWidth = font.width(amount);
        }

        private int width() {
            return ICON_SIZE + ICON_GAP + Math.max(titleWidth, amountWidth);
        }

        private void draw(GuiGraphics graphics, Font font, int iconX, int y, boolean left) {
            int textX = left ? iconX - ICON_GAP : iconX + ICON_SIZE + ICON_GAP;
            int lineHeight = font.lineHeight;
            drawIcon(graphics, iconX, y + lineHeight - ICON_SIZE / 2);
            graphics.drawString(font, title, left ? textX - titleWidth : textX, y, 0xFFFFFF);
            graphics.drawString(font, displayedAmount, left ? textX - amountWidth : textX, y + lineHeight, 0xFFFFFF);
        }

        private void drawIcon(GuiGraphics graphics, int x, int y) {
            ItemStack icon;
            if (packType == Source.SINGLE_CANISTER) {
                icon = CANISTER;
            }
            else if (packType == Source.CREATIVE_CANISTER) {
                icon = CREATIVE_CANISTER;
            }
            else {
                icon = PACK.copy();
                icon.set(CCBDataComponents.GAS_CANISTER_PACK_FLAGS, packType);
                y--;
            }
            GuiGameElement.of(icon).at(x, y).render(graphics);
        }
    }
}
