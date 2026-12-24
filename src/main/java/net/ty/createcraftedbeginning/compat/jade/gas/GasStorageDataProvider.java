package net.ty.createcraftedbeginning.compat.jade.gas;

import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.GasUnits;
import net.ty.createcraftedbeginning.api.gas.handler.GasHandler;
import net.ty.createcraftedbeginning.api.gas.handler.GasStorageHandler;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment.PressureModel;
import net.ty.createcraftedbeginning.compat.jade.JadePlugin;
import net.ty.createcraftedbeginning.compat.jade.JadePlugin.GasStorageBarMode;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AirtightPipeContentsPacket.Readout;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AirtightPipeTooltip.ContentsRow;
import net.ty.createcraftedbeginning.foundation.BoundedMath;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.gas.visual.GasStorageReadout;
import net.ty.createcraftedbeginning.gas.visual.GasUnitFormat;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.theme.IThemeHelper;
import snownee.jade.api.ui.BoxStyle;
import snownee.jade.api.ui.IElement;
import snownee.jade.api.ui.IElementHelper;
import snownee.jade.api.ui.ProgressStyle;
import snownee.jade.api.view.ClientViewGroup;
import snownee.jade.api.view.ViewGroup;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasStorageDataProvider {
    public static final String COMPOUND_KEY_STORAGE = "JadeGasStorage";
    public static final String COMPOUND_KEY_STORAGE_UID = "JadeGasStorageUid";

    private static final String COMPOUND_KEY_HIDDEN_TANK_COUNT = "+";
    private static final int MAX_ROWS = 5;
    private static final ResourceLocation ICON = CCBAPI.asResource("icon");

    private GasStorageDataProvider() {
    }

    public static void readData(CompoundTag data, Set<GasHandler> gasHandlers, ResourceLocation location, boolean creative, boolean includePressure) {
        List<ViewGroup<CompoundTag>> groups = new ArrayList<>();
        for (GasHandler gasHandler : gasHandlers) {
            int tanks = gasHandler.getTanks();
            if (tanks <= 0) {
                continue;
            }

            groups.add(fromGasHandler(gasHandler, tanks, creative, includePressure));
        }
        ViewGroup.saveList(data, COMPOUND_KEY_STORAGE, groups, Function.identity());
        data.putString(COMPOUND_KEY_STORAGE_UID, location.toString());
    }

    public static void appendData(ITooltip tooltip, CompoundTag data, IPluginConfig config, boolean showDetails, boolean includePressure, boolean showEmpty) {
        List<ViewGroup<CompoundTag>> groups;
        try {
            groups = ViewGroup.readList(data, COMPOUND_KEY_STORAGE, Function.identity());
        }
        catch (Exception exception) {
            CCBAPI.LOGGER.error("Failed to read Jade gas storage tooltip data.", exception);
            return;
        }

        if (groups == null || groups.isEmpty()) {
            return;
        }

        GasStorageBarMode barMode = config.getEnum(JadePlugin.GAS_STORAGE_BAR_MODE);
        List<ClientViewGroup<GasStorageView>> clientGroups = new ArrayList<>();
        for (ViewGroup<CompoundTag> group : groups) {
            List<GasStorageView> views = group.views.stream().map(tag -> GasStorageView.readDefault(tag, barMode, includePressure, showEmpty)).filter(Objects::nonNull).toList();
            if (views.isEmpty()) {
                continue;
            }

            ClientViewGroup<GasStorageView> clientGroup = new ClientViewGroup<>(views);
            clientGroup.extraData = group.getExtraData().copy();
            clientGroups.add(clientGroup);
        }
        if (clientGroups.isEmpty()) {
            return;
        }

        IElementHelper elementHelper = IElementHelper.get();
        boolean renderGroup = clientGroups.size() > 1 || clientGroups.getFirst().shouldRenderGroup();
        ClientViewGroup.tooltip(tooltip, clientGroups, renderGroup, (groupTooltip, group) -> {
            if (renderGroup && group.shouldRenderGroup()) {
                group.renderHeader(groupTooltip);
            }
            for (GasStorageView view : group.views) {
                appendView(groupTooltip, view, showDetails, elementHelper);
            }
            int hiddenTankCount = 0;
            CompoundTag extraData = group.extraData;
            if (extraData != null) {
                hiddenTankCount = extraData.getInt(COMPOUND_KEY_HIDDEN_TANK_COUNT);
            }
            if (hiddenTankCount <= 0) {
                return;
            }

            String key = hiddenTankCount == 1 ? "jade.gas.hidden_tank" : "jade.gas.hidden_tanks";
            groupTooltip.add(Component.translatable(key, hiddenTankCount).withStyle(ChatFormatting.GRAY));
        });
    }

    public static void appendPipe(ITooltip tooltip, List<ContentsRow> rows, IPluginConfig config, boolean showDetails) {
        if (rows.isEmpty()) {
            return;
        }

        IElementHelper elements = IElementHelper.get();
        GasStorageBarMode barMode = config.getEnum(JadePlugin.GAS_STORAGE_BAR_MODE);
        long capacity = GasPressure.amount(GasUnits.LITERS_PER_PIPE / rows.size(), GasPressureLimits.SAFE_PRESSURE_PA);
        for (ContentsRow row : rows) {
            Readout gas = row.readout();
            boolean empty = gas.isEmpty();
            float ratio = empty ? 0 : GasStorageView.ratio(gas.amountGu(), capacity, barMode);
            Component text = gas.gasName().copy();
            if (!empty) {
                text = amountText(IThemeHelper.get().info(text), gas.amountGu(), capacity, showDetails, gas.belowOneGu());
            }
            Component label = row.label();
            if (label != null) {
                text = label.copy().withStyle(ChatFormatting.WHITE).append(text);
            }
            appendBar(tooltip, elements, new GasStorageElement(gas.tint()), ratio, text);
        }
    }

    public static void appendCargo(ITooltip tooltip, List<GasStack> cargo, boolean showDetails) {
        IElementHelper elements = IElementHelper.get();
        for (GasStack gas : cargo) {
            appendView(tooltip, GasStorageView.cargo(gas), showDetails, elements);
        }
    }

    private static ViewGroup<CompoundTag> fromGasHandler(GasHandler handler, int tanks, boolean creative, boolean includePressure) {
        GasStorageHandler storage = handler instanceof GasStorageHandler gasStorage ? gasStorage : null;
        List<CompoundTag> rows = new ArrayList<>(MAX_ROWS);
        EmptyTanks finite = new EmptyTanks();
        EmptyTanks unmeasured = new EmptyTanks();
        int occupied = 0;
        for (int tank = 0; tank < tanks; tank++) {
            GasStack gas = handler.getGasInTank(tank);
            boolean empty = gas.isEmpty();
            if (!empty) {
                occupied++;
                if (occupied > MAX_ROWS) {
                    continue;
                }
            }

            boolean infinite = creative || storage != null && storage.getTankPressureModel(tank) == PressureModel.FIXED;
            long capacity = storage != null && !infinite ? GasStorageReadout.ratedCapacity(storage, tank) : 0;
            long pressurePa = includePressure && storage != null ? Math.max(GasPressure.VACUUM_PA, storage.getTankPressurePa(tank)) : GasStorageView.NO_PRESSURE_READING;
            if (empty) {
                EmptyTanks summary = capacity > 0 ? finite : unmeasured;
                summary.add(capacity, pressurePa, infinite);
                continue;
            }

            GasStorageEntry entry = GasStorageEntry.of(gas.getGasType(), gas.getAmount(), gas.getComponentsPatch());
            rows.add(GasStorageView.writeObserved(entry, capacity, infinite, pressurePa, 0));
        }

        int reserved = (finite.count > 0 ? 1 : 0) + (unmeasured.count > 0 ? 1 : 0);
        while (rows.size() + reserved > MAX_ROWS) {
            rows.removeLast();
        }
        int visible = rows.size();
        finite.appendTo(rows);
        unmeasured.appendTo(rows);
        ViewGroup<CompoundTag> group = new ViewGroup<>(rows);
        if (occupied > visible) {
            group.getExtraData().putInt(COMPOUND_KEY_HIDDEN_TANK_COUNT, occupied - visible);
        }
        return group;
    }

    private static void appendBar(ITooltip tooltip, IElementHelper elements, IElement overlay, float ratio, Component text) {
        tooltip.add(elements.sprite(ICON, 16, 16));
        ProgressStyle style = elements.progressStyle().overlay(overlay);
        tooltip.append(elements.progress(ratio, text, style, BoxStyle.getNestedBox(), true));
    }

    private static void appendView(ITooltip tooltip, GasStorageView view, boolean showDetails, IElementHelper elementHelper) {
        appendBar(tooltip, elementHelper, view.overlay, view.ratio, getText(view, showDetails));
        if (showDetails) {
            for (Component line : view.gasTooltip) {
                tooltip.add(line);
            }
        }
        if (view.pressurePa < GasPressure.VACUUM_PA) {
            return;
        }

        Component pressureValue = Component.literal(GasPressure.formatAtm(view.pressurePa));
        if (GasPressureLimits.isOverpressure(view.pressurePa)) {
            pressureValue = pressureValue.copy().withStyle(ChatFormatting.RED);
        }
        tooltip.add(Component.translatable("jade.gas.pressure", pressureValue));
    }

    private static Component getText(GasStorageView view, boolean showDetails) {
        if (view.overrideText != null) {
            return view.overrideText;
        }

        Component gasName = IThemeHelper.get().info(view.gasName);
        if (view.creative) {
            return Component.translatable("jade.gas.creative", gasName).withStyle(ChatFormatting.WHITE);
        }

        return amountText(gasName, view.amount, view.capacity, showDetails, false);
    }

    private static Component amountText(Component gasName, long amount, long ratedCapacity, boolean showDetails, boolean belowOneGu) {
        ChatFormatting amountColor = GasStorageReadout.exceedsRatedCapacity(amount, ratedCapacity) ? ChatFormatting.RED : ChatFormatting.WHITE;
        String value = belowOneGu ? "<1 " + CCBLang.translateDirect("gui.unit.gas_units").getString() : GasUnitFormat.formatPrecise(amount);
        Component currentAmount = Component.literal(value).withStyle(amountColor);
        if (showDetails && ratedCapacity > 0) {
            Component capacity = Component.literal(GasUnitFormat.formatPrecise(ratedCapacity)).withStyle(ChatFormatting.GRAY);
            return Component.translatable("jade.gas.detailed", gasName, currentAmount, capacity);
        }

        return Component.translatable("jade.gas", gasName, currentAmount);
    }

    private static final class EmptyTanks {
        private int count;
        private long totalCapacity;
        private long pressurePa = GasStorageView.NO_PRESSURE_READING;
        private boolean creative;

        private void add(long capacity, long pressure, boolean infinite) {
            if (count == 0) {
                pressurePa = pressure;
                creative = infinite;
            }
            else if (pressurePa != pressure) {
                pressurePa = GasStorageView.NO_PRESSURE_READING;
            }
            count++;
            totalCapacity = BoundedMath.saturatedAdd(totalCapacity, Math.max(0, capacity));
        }

        private void appendTo(List<CompoundTag> rows) {
            if (count == 0) {
                return;
            }

            rows.add(GasStorageView.writeObserved(GasStorageEntry.empty(), totalCapacity, creative, pressurePa, count));
        }
    }
}
