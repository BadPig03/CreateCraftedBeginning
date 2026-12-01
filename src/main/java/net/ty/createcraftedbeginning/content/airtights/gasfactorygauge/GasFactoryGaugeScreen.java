package net.ty.createcraftedbeginning.content.airtights.gasfactorygauge;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.datafixers.util.Pair;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.logistics.AddressEditBox;
import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelConfigurationPacket;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelConnection;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelConnectionHandler;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelPosition;
import com.simibubi.create.content.trains.station.NoShadowFontWrapper;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import com.simibubi.create.foundation.gui.widget.IconButton;
import com.simibubi.create.foundation.gui.widget.ScrollInput;
import com.simibubi.create.foundation.utility.CreateLang;
import net.createmod.catnip.gui.AbstractSimiScreen;
import net.createmod.catnip.gui.element.GuiGameElement;
import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.ty.createcraftedbeginning.client.gui.CCBGUITextures;
import net.ty.createcraftedbeginning.client.gui.CCBIcons;
import net.ty.createcraftedbeginning.client.stockkeeper.GasRequestSteps;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonStyles;
import net.ty.createcraftedbeginning.content.airtights.gasfilter.VirtualGasItems;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.GasRequestAmounts;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.GasRequestFormat;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.gas.visual.GasUnitFormat;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@OnlyIn(Dist.CLIENT)
public class GasFactoryGaugeScreen extends AbstractSimiScreen {
    private final boolean restocker;
    private final GasFactoryGaugeBehaviour behaviour;
    private final FactoryPanelPosition position;
    private final UUID configurationId;

    private AddressEditBox addressBox;
    private ScrollInput promiseExpiration;
    private boolean sendReset;
    private boolean sendRedstoneReset;

    private final BigItemStack outputConfig;
    private final List<InputDraft> inputConfig = new ArrayList<>();

    public GasFactoryGaugeScreen(GasFactoryGaugeBehaviour behaviour) {
        this.behaviour = behaviour;
        position = behaviour.getPanelPosition();
        configurationId = behaviour.getConfigurationId();
        minecraft = Minecraft.getInstance();
        restocker = behaviour.panelBE().restocker;
        outputConfig = new BigItemStack(behaviour.getFilter().copy(), behaviour.recipeOutput);
        refreshInputs();
    }

    private static void addGasScrollTooltips(List<Component> tooltips) {
        addScrollTooltip(tooltips, "gui.gas_virtual_item.scroll", GasUnitFormat.format(GasRequestSteps.getScrollStep()));
        addScrollTooltip(tooltips, "gui.gas_virtual_item.shift_to_scroll", GasUnitFormat.format(GasRequestSteps.getShiftStep()));
        addScrollTooltip(tooltips, "gui.gas_virtual_item.alt_to_scroll", GasUnitFormat.format(GasRequestSteps.getAltStep()));
        addScrollTooltip(tooltips, "gui.gas_virtual_item.ctrl_to_scroll", GasUnitFormat.format(GasRequestSteps.getCtrlStep()));
    }

    private static void addScrollTooltip(List<Component> tooltips, String key, Object amount) {
        tooltips.add(CCBLang.translate(key, amount).style(ChatFormatting.DARK_GRAY).style(ChatFormatting.ITALIC).component());
    }

    private static void addActionTooltip(List<Component> tooltips, String key) {
        tooltips.add(CCBLang.translate(key).style(ChatFormatting.DARK_GRAY).style(ChatFormatting.ITALIC).component());
    }

    private static void adjustAmount(BigItemStack entry, double scrollY) {
        if (scrollY == 0) {
            return;
        }

        boolean isVirtualItem = VirtualGasItems.isVirtualItem(entry.stack);
        boolean controlDown = hasControlDown();
        boolean shiftDown = hasShiftDown();
        int step;
        if (isVirtualItem) {
            step = GasRequestSteps.getStep(hasAltDown(), controlDown, shiftDown);
        }
        else {
            step = shiftDown ? 10 : 1;
        }
        int maxAmount = isVirtualItem ? GasFactoryGaugeBehaviour.MAX_TARGET_AMOUNT : 64;
        entry.count = GasRequestAmounts.scroll(entry.count, step, scrollY, controlDown, maxAmount);
    }

    private static String format(BigItemStack entry, boolean prefix) {
        String amount = VirtualGasItems.isVirtualItem(entry.stack) ? GasRequestFormat.format(entry.count, false) : Integer.toString(entry.count);
        if (!prefix) {
            return amount;
        }

        return 'x' + amount;
    }

    private static String formatPrecise(BigItemStack entry) {
        String amount = VirtualGasItems.isVirtualItem(entry.stack) ? GasRequestFormat.formatPrecise(entry.count) : Integer.toString(entry.count);
        return 'x' + amount;
    }

    @Override
    protected void init() {
        if (minecraft == null) {
            return;
        }

        CCBGUITextures background = restocker ? CCBGUITextures.GAS_FACTORY_GAUGE_RESTOCK : CCBGUITextures.GAS_FACTORY_GAUGE_RECIPE;
        int sizeX = background.getWidth();
        int sizeY = background.getHeight() - 16;
        setWindowSize(sizeX, sizeY);
        super.init();
        clearWidgets();

        int x = guiLeft;
        int y = guiTop;
        if (addressBox == null) {
            addressBox = new AddressEditBox(this, new NoShadowFontWrapper(font), x + 36, y + windowHeight - 51 + 16, 108, 10, false, behaviour.getFrogAddress());
            addressBox.setValue(behaviour.recipeAddress);
            addressBox.setTextColor(0x555555);
        }
        addressBox.setX(x + 36);
        addressBox.setY(y + windowHeight - 51 + 16);
        addRenderableWidget(addressBox);

        IconButton confirmButton = new IconButton(x + sizeX - 33, y + sizeY - 25 + 16, CCBIcons.I_CONFIRM);
        confirmButton.withCallback(() -> minecraft.setScreen(null));
        confirmButton.setToolTip(CCBLang.translateDirect("gui.gas_factory_gauge.save_and_close"));
        addRenderableWidget(confirmButton);

        IconButton deleteButton = new IconButton(x + sizeX - 55, y + sizeY - 25 + 16, CCBIcons.I_TRASH);
        deleteButton.withCallback(() -> {
            sendReset = true;
            minecraft.setScreen(null);
        });
        deleteButton.setToolTip(CCBLang.translateDirect("gui.gas_factory_gauge.reset"));
        addRenderableWidget(deleteButton);

        int expirationState = promiseExpiration == null ? behaviour.promiseClearingInterval : promiseExpiration.getState();
        promiseExpiration = new ScrollInput(x + 97, y + windowHeight - 24 + 16, 28, 16).withRange(-1, 31).titled(CCBLang.translateDirect("gui.gas_factory_gauge.promises_expire_title")).setState(expirationState);
        addRenderableWidget(promiseExpiration);
        if (restocker) {
            return;
        }

        IconButton newInputButton = new IconButton(x + 31, y + 35, CCBIcons.I_ADD);
        newInputButton.withCallback(() -> {
            FactoryPanelConnectionHandler.startConnection(behaviour);
            minecraft.setScreen(null);
        });
        newInputButton.setToolTip(CCBLang.translateDirect("gui.gas_factory_gauge.connect_input"));
        addRenderableWidget(newInputButton);

        IconButton relocateButton = new IconButton(x + 31, y + 59, CCBIcons.I_MOVE_GAUGE);
        relocateButton.withCallback(() -> {
            FactoryPanelConnectionHandler.startRelocating(behaviour);
            minecraft.setScreen(null);
        });
        relocateButton.setToolTip(CCBLang.translateDirect("gui.gas_factory_gauge.relocate"));
        addRenderableWidget(relocateButton);
    }

    @Override
    public void tick() {
        super.tick();
        refreshInputs();
        addressBox.tick();
        if (promiseExpiration.getState() == -1) {
            promiseExpiration.titled(CCBLang.translateDirect("gui.gas_factory_gauge.promises_do_not_expire"));
            return;
        }

        promiseExpiration.titled(CCBLang.translateDirect("gui.gas_factory_gauge.promises_expire_title"));
    }

    @Override
    protected void renderWindow(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        int x = guiLeft;
        int y = guiTop;

        CCBGUITextures background = restocker ? CCBGUITextures.GAS_FACTORY_GAUGE_RESTOCK : CCBGUITextures.GAS_FACTORY_GAUGE_RECIPE;
        background.render(graphics, x, y);

        renderOutputs(graphics, mouseX, mouseY, renderInputs(graphics, mouseX, mouseY), x, y);

        PoseStack poseStack = graphics.pose();
        poseStack.pushPose();
        poseStack.translate(0, 0, 10);

        if (addressBox.isHovered() && !addressBox.isFocused()) {
            renderAddressBoxTooltip(graphics, mouseX, mouseY);
        }
        Component title = CCBLang.translateDirect(restocker ? "gui.gas_factory_gauge.title_as_restocker" : "gui.gas_factory_gauge.title_as_recipe");
        graphics.drawString(font, title, x + 97 - font.width(title) / 2, y + 4, 0x3D3C48, false);

        poseStack.pushPose();
        poseStack.translate(0, restocker ? -16 : 60, 0);
        GuiGameElement.of(new ItemStack(CCBBlocks.GAS_FACTORY_GAUGE_BLOCK)).scale(4).at(0, 0, -200).render(graphics, x + 195, y + 55);
        if (!behaviour.getFilter().isEmpty()) {
            GuiGameElement.of(behaviour.getFilter()).scale(1.625).at(0, 0, 100).render(graphics, x + 214, y + 68);
        }
        poseStack.popPose();

        if (!behaviour.targetedByLinks.isEmpty()) {
            renderLinks(graphics, mouseX, mouseY, x, y);
        }
        renderPromises(graphics, mouseX, mouseY, x, y);
        poseStack.popPose();
    }

    @SuppressWarnings("ConstantValue")
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }

        GuiEventListener focusedListener = getFocused();
        if (focusedListener != null && !focusedListener.isMouseOver(mouseX, mouseY)) {
            setFocused(null);
        }

        int x = guiLeft;
        int y = guiTop;
        if (!restocker) {
            for (int connectionIndex = 0; connectionIndex < inputConfig.size(); connectionIndex++) {
                if (!getInputArea(connectionIndex).contains(Mth.floor(mouseX), Mth.floor(mouseY))) {
                    continue;
                }

                sendIt(inputConfig.get(connectionIndex).source, false);
                playButtonSound();
                return true;
            }
        }

        int itemX = x + 68;
        int itemY = y + windowHeight - 8;
        if (behaviour.getPromised() > 0 && mouseX >= itemX && mouseX < itemX + 16 && mouseY >= itemY && mouseY < itemY + 16) {
            sendIt(null, true);
            playButtonSound();
            return true;
        }

        itemX = x + 9;
        if (!behaviour.targetedByLinks.isEmpty() && mouseX >= itemX && mouseX < itemX + 16 && mouseY >= itemY && mouseY < itemY + 16) {
            sendRedstoneReset = true;
            sendIt(null, false);
            sendRedstoneReset = false;
            playButtonSound();
            return true;
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int x = guiLeft;
        int y = guiTop;
        if (addressBox.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
            return true;
        }

        if (restocker) {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }

        for (int inputIndex = 0; inputIndex < inputConfig.size(); inputIndex++) {
            if (!getInputArea(inputIndex).contains(Mth.floor(mouseX), Mth.floor(mouseY))) {
                continue;
            }

            inputConfig.get(inputIndex).scroll(scrollY);
            return true;
        }

        int outputX = x + 160;
        int outputY = y + 48;
        if (mouseX < outputX || mouseX >= outputX + 16 || mouseY < outputY || mouseY >= outputY + 16) {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }

        adjustAmount(outputConfig, scrollY);
        return true;
    }

    @Override
    public void removed() {
        sendIt(null, false);
        super.removed();
    }

    public Rect2i getGuiBounds() {
        CCBGUITextures background = restocker ? CCBGUITextures.GAS_FACTORY_GAUGE_RESTOCK : CCBGUITextures.GAS_FACTORY_GAUGE_RECIPE;
        return new Rect2i(guiLeft, guiTop, background.getWidth(), background.getHeight());
    }

    public List<Rect2i> getExtraAreas() {
        return List.of(new Rect2i(guiLeft + 200, guiTop + (restocker ? 30 : 105), 80, 80));
    }

    public Optional<Pair<ItemStack, Rect2i>> getHoveredIngredient(int mouseX, int mouseY) {
        Rect2i outputArea = restocker ? getInputArea(inputConfig.size()) : new Rect2i(guiLeft + 160, guiTop + 48, 16, 16);
        ItemStack output = restocker ? behaviour.getFilter() : outputConfig.stack;
        if (!output.isEmpty() && outputArea.contains(mouseX, mouseY)) {
            return Optional.of(Pair.of(output, outputArea));
        }

        for (int index = inputConfig.size() - 1; index >= 0; index--) {
            ItemStack stack = inputConfig.get(index).entry.stack;
            Rect2i area = getInputArea(index);
            if (stack.isEmpty() || !area.contains(mouseX, mouseY)) {
                continue;
            }

            return Optional.of(Pair.of(stack, area));
        }

        return Optional.empty();
    }

    private void refreshInputs() {
        if (minecraft == null) {
            return;
        }

        ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }

        Map<FactoryPanelPosition, FactoryPanelConnection> connections = behaviour.targetedBy;
        inputConfig.removeIf(input -> !connections.containsKey(input.source));
        if (inputConfig.size() != connections.size()) {
            for (FactoryPanelPosition source : connections.keySet()) {
                if (inputConfig.stream().anyMatch(input -> input.source.equals(source))) {
                    continue;
                }

                inputConfig.add(new InputDraft(source));
            }
        }

        for (InputDraft input : inputConfig) {
            input.refresh(level, connections.get(input.source).amount);
        }
    }

    private void renderPromises(GuiGraphics graphics, int mouseX, int mouseY, int x, int y) {
        int expirationState = promiseExpiration.getState();
        String expirationLabel = switch (expirationState) {
            case -1 -> " /";
            case 0 -> "30s";
            default -> String.valueOf(expirationState) + 'm';
        };
        MutableComponent expirationText = CCBLang.text(expirationLabel).component();
        graphics.drawString(font, expirationText, promiseExpiration.getX() + 3, promiseExpiration.getY() + 4, 0xFFEEEEEE, true);

        ItemStack balloon = BalloonStyles.createDefaultBalloon();
        int itemX = x + 68;
        int itemY = y + windowHeight - 8;
        int promisedAmount = behaviour.getPromised();
        graphics.renderItem(balloon, itemX, itemY);
        graphics.renderItemDecorations(font, balloon, itemX, itemY, GasRequestFormat.format(promisedAmount, false));
        if (mouseX < itemX || mouseX >= itemX + 16 || mouseY < itemY || mouseY >= itemY + 16) {
            return;
        }

        List<Component> tooltips = new ArrayList<>();
        if (promisedAmount == 0) {
            tooltips.add(CCBLang.translate("gui.gas_factory_gauge.no_open_promises").color(ScrollInput.HEADER_RGB).component());
            tooltips.add(CCBLang.translate(restocker ? "gui.gas_factory_gauge.restocker_promises_tip" : "gui.gas_factory_gauge.recipe_promises_tip").style(ChatFormatting.GRAY).component());
            tooltips.add(CCBLang.translate(restocker ? "gui.gas_factory_gauge.restocker_promises_tip_1" : "gui.gas_factory_gauge.recipe_promises_tip_1").style(ChatFormatting.GRAY).component());
            tooltips.add(CCBLang.translate("gui.gas_factory_gauge.promise_prevents_oversending").style(ChatFormatting.GRAY).component());
        }
        else {
            tooltips.add(CCBLang.translate("gui.gas_factory_gauge.promised_items").color(ScrollInput.HEADER_RGB).component());
            ItemStack gasToken = behaviour.getFilter();
            BigItemStack promisedGas = new BigItemStack(gasToken, promisedAmount);
            tooltips.add(CCBLang.text(gasToken.getHoverName().getString() + ' ' + formatPrecise(promisedGas)).component());
            addActionTooltip(tooltips, "gui.gas_factory_gauge.left_click_reset");
        }
        graphics.renderComponentTooltip(font, tooltips, mouseX, mouseY);
    }

    private void renderLinks(GuiGraphics graphics, int mouseX, int mouseY, int x, int y) {
        int itemX = x + 9;
        int itemY = y + windowHeight - 8;
        AllGuiTextures.FROGPORT_SLOT.render(graphics, itemX - 1, itemY - 1);
        graphics.renderItem(new ItemStack(AllBlocks.REDSTONE_LINK), itemX, itemY);
        if (mouseX < itemX || mouseX >= itemX + 16 || mouseY < itemY || mouseY >= itemY + 16) {
            return;
        }

        List<Component> tooltips = new ArrayList<>();
        tooltips.add(CCBLang.translate("gui.gas_factory_gauge.has_link_connections").color(ScrollInput.HEADER_RGB).component());
        addActionTooltip(tooltips, "gui.gas_factory_gauge.left_click_disconnect");
        graphics.renderComponentTooltip(font, tooltips, mouseX, mouseY);
    }

    private void renderOutputs(GuiGraphics graphics, int mouseX, int mouseY, int inputSlot, int x, int y) {
        if (restocker) {
            renderInputItem(graphics, inputSlot, new BigItemStack(behaviour.getFilter(), 1), mouseX, mouseY);
            return;
        }

        int outputX = x + 160;
        int outputY = y + 48;
        graphics.renderItem(outputConfig.stack, outputX, outputY);
        graphics.renderItemDecorations(font, behaviour.getFilter(), outputX, outputY, format(outputConfig, false));
        if (mouseX <= outputX || mouseX > outputX + 18 || mouseY <= outputY || mouseY > outputY + 18) {
            return;
        }

        List<Component> tooltips = new ArrayList<>();
        tooltips.add(CCBLang.translate("gui.gas_factory_gauge.expected_output", CCBLang.itemName(outputConfig.stack).add(CCBLang.text(' ' + formatPrecise(outputConfig)))).color(ScrollInput.HEADER_RGB).component());
        tooltips.add(CCBLang.translate("gui.gas_factory_gauge.expected_output_tip").style(ChatFormatting.GRAY).component());
        tooltips.add(CCBLang.translate("gui.gas_factory_gauge.expected_output_tip_1").style(ChatFormatting.GRAY).component());
        addGasScrollTooltips(tooltips);
        graphics.renderComponentTooltip(font, tooltips, mouseX, mouseY);
    }

    private int renderInputs(GuiGraphics graphics, int mouseX, int mouseY) {
        int inputSlot = 0;
        for (InputDraft input : inputConfig) {
            renderInputItem(graphics, inputSlot++, input.entry, mouseX, mouseY);
        }
        if (!inputConfig.isEmpty()) {
            return inputSlot;
        }

        int inputX = guiLeft + (restocker ? 88 : 68 + inputSlot % 3 * 20);
        int inputY = guiTop + (restocker ? 12 : 28) + inputSlot / 3 * 20;
        if (restocker || mouseY <= inputY || mouseY >= inputY + 60 || mouseX <= inputX || mouseX >= inputX + 60) {
            return inputSlot;
        }

        List<Component> tooltips = new ArrayList<>();
        tooltips.add(CCBLang.translate("gui.gas_factory_gauge.unconfigured_input").color(ScrollInput.HEADER_RGB).component());
        tooltips.add(CCBLang.translate("gui.gas_factory_gauge.unconfigured_input_tip").style(ChatFormatting.GRAY).component());
        tooltips.add(CCBLang.translate("gui.gas_factory_gauge.unconfigured_input_tip_1").style(ChatFormatting.GRAY).component());
        graphics.renderComponentTooltip(font, tooltips, mouseX, mouseY);
        return inputSlot;
    }

    private void renderInputItem(GuiGraphics graphics, int slotIndex, BigItemStack inputEntry, int mouseX, int mouseY) {
        Rect2i area = getInputArea(slotIndex);
        int inputX = area.getX();
        int inputY = area.getY();
        graphics.renderItem(inputEntry.stack, inputX, inputY);
        if (!restocker && !inputEntry.stack.isEmpty()) {
            graphics.renderItemDecorations(font, inputEntry.stack, inputX, inputY, format(inputEntry, false));
        }
        if (mouseX < inputX - 2 || mouseX >= inputX - 2 + 20 || mouseY < inputY - 2 || mouseY >= inputY - 2 + 20) {
            return;
        }

        List<Component> tooltips = new ArrayList<>();
        if (inputEntry.stack.isEmpty()) {
            tooltips.add(CCBLang.translate("gui.gas_factory_gauge.empty_panel").color(ScrollInput.HEADER_RGB).component());
            addActionTooltip(tooltips, "gui.gas_factory_gauge.left_click_disconnect");
            graphics.renderComponentTooltip(font, tooltips, mouseX, mouseY);
            return;
        }

        if (restocker) {
            tooltips.add(CCBLang.translate("gui.gas_factory_gauge.sending_item", CCBLang.itemName(inputEntry.stack)).color(ScrollInput.HEADER_RGB).component());
            tooltips.add(CCBLang.translate("gui.gas_factory_gauge.sending_item_tip").style(ChatFormatting.GRAY).component());
            tooltips.add(CCBLang.translate("gui.gas_factory_gauge.sending_item_tip_1").style(ChatFormatting.GRAY).component());
            graphics.renderComponentTooltip(font, tooltips, mouseX, mouseY);
            return;
        }

        tooltips.add(CCBLang.translate("gui.gas_factory_gauge.sending_item", CCBLang.itemName(inputEntry.stack).add(CCBLang.text(' ' + format(inputEntry, true)))).color(ScrollInput.HEADER_RGB).component());
        if (VirtualGasItems.isVirtualItem(inputEntry.stack)) {
            addGasScrollTooltips(tooltips);
        }
        else {
            tooltips.add(CreateLang.translate("gui.factory_panel.scroll_to_change_amount").style(ChatFormatting.DARK_GRAY).style(ChatFormatting.ITALIC).component());
        }
        addActionTooltip(tooltips, "gui.gas_factory_gauge.left_click_disconnect");
        graphics.renderComponentTooltip(font, tooltips, mouseX, mouseY);
    }

    private Rect2i getInputArea(int slotIndex) {
        int x = guiLeft + (restocker ? 88 : 68 + slotIndex % 3 * 20);
        int y = guiTop + (restocker ? 33 : 28) + slotIndex / 3 * 20;
        return new Rect2i(x, y, 16, 16);
    }

    private void renderAddressBoxTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        List<Component> tooltips = new ArrayList<>();
        String address = addressBox.getValue();
        if (!address.isBlank()) {
            tooltips.add(CCBLang.translate(restocker ? "gui.gas_factory_gauge.restocker_address_given" : "gui.gas_factory_gauge.recipe_address_given").color(ScrollInput.HEADER_RGB).component());
            tooltips.add(CCBLang.text('\'' + address + '\'').style(ChatFormatting.GRAY).component());
            graphics.renderComponentTooltip(font, tooltips, mouseX, mouseY);
            return;
        }

        if (restocker) {
            tooltips.add(CCBLang.translate("gui.gas_factory_gauge.restocker_address").color(ScrollInput.HEADER_RGB).component());
            tooltips.add(CCBLang.translate("gui.gas_factory_gauge.restocker_address_tip").style(ChatFormatting.GRAY).component());
            tooltips.add(CCBLang.translate("gui.gas_factory_gauge.restocker_address_tip_1").style(ChatFormatting.GRAY).component());
            addActionTooltip(tooltips, "gui.gas_factory_gauge.left_mouse_to_edit");
            graphics.renderComponentTooltip(font, tooltips, mouseX, mouseY);
            return;
        }

        tooltips.add(CCBLang.translate("gui.gas_factory_gauge.recipe_address").color(ScrollInput.HEADER_RGB).component());
        tooltips.add(CCBLang.translate("gui.gas_factory_gauge.recipe_address_tip").style(ChatFormatting.GRAY).component());
        tooltips.add(CCBLang.translate("gui.gas_factory_gauge.recipe_address_tip_1").style(ChatFormatting.GRAY).component());
        addActionTooltip(tooltips, "gui.gas_factory_gauge.left_mouse_to_edit");
        graphics.renderComponentTooltip(font, tooltips, mouseX, mouseY);
    }

    private void playButtonSound() {
        if (minecraft == null) {
            return;
        }

        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1, 0.25F));
    }

    private void sendIt(@Nullable FactoryPanelPosition removeConnection, boolean clearPromises) {
        FactoryPanelConfigurationPacket settings = new FactoryPanelConfigurationPacket(position, addressBox.getValue(), collectInputAmounts(), List.of(), outputConfig.count, promiseExpiration.getState(), removeConnection, clearPromises, sendReset, sendRedstoneReset);
        CatnipServices.NETWORK.sendToServer(new GasFactoryGaugeConfigurationPacket(configurationId, settings));
    }

    private Map<FactoryPanelPosition, Integer> collectInputAmounts() {
        Map<FactoryPanelPosition, Integer> inputAmounts = new HashMap<>();
        refreshInputs();
        for (InputDraft input : inputConfig) {
            if (!input.edited) {
                continue;
            }

            inputAmounts.put(input.source, input.entry.count);
        }
        return inputAmounts;
    }

    private static final class InputDraft {
        private final FactoryPanelPosition source;
        private final BigItemStack entry = new BigItemStack(ItemStack.EMPTY, 0);
        private boolean edited;

        private InputDraft(FactoryPanelPosition source) {
            this.source = source;
        }

        private void refresh(ClientLevel level, int amount) {
            FactoryPanelBehaviour panel = FactoryPanelBehaviour.at(level, source);
            ItemStack sample = panel == null ? ItemStack.EMPTY : panel.getFilter();
            if (!ItemStack.isSameItemSameComponents(entry.stack, sample)) {
                entry.stack = sample.copy();
                edited = false;
            }
            if (edited) {
                return;
            }

            entry.count = amount;
        }

        private void scroll(double delta) {
            if (entry.stack.isEmpty()) {
                return;
            }

            int previous = entry.count;
            adjustAmount(entry, delta);
            edited |= entry.count != previous;
        }
    }
}
