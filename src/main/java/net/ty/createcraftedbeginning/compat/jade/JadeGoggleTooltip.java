package net.ty.createcraftedbeginning.compat.jade;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.api.equipment.goggles.IHaveHoveringInformation;
import com.simibubi.create.content.equipment.goggles.GoggleOverlayRenderer;
import com.simibubi.create.content.equipment.goggles.GogglesItem;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.PlainTextContents.LiteralContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.content.airtights.airtightbasin.AirtightBasinBlockEntity;
import net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage.AmethystCaptureCageBlockEntity;
import net.ty.createcraftedbeginning.platform.client.GoggleItemStorageSource;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip.Section;
import org.jetbrains.annotations.ApiStatus.Internal;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.JadeIds;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.config.IWailaConfig;
import snownee.jade.api.ui.IBoxElement;
import snownee.jade.api.ui.IElement;
import snownee.jade.api.ui.IElement.Align;
import snownee.jade.api.ui.IElementHelper;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public final class JadeGoggleTooltip {
    private static final ResourceLocation GOGGLES = ResourceLocation.fromNamespaceAndPath("jadeaddons.create", "goggles");
    private static final ResourceLocation REQUIRES_GOGGLES = ResourceLocation.fromNamespaceAndPath("jadeaddons.create", "goggles.requires_goggles");
    private static final ResourceLocation DETAILED = ResourceLocation.fromNamespaceAndPath("jadeaddons.create", "goggles.detailed");

    private JadeGoggleTooltip() {
    }

    public static void onTooltipCollected(IBoxElement box, Accessor<?> accessor) {
        if (!(accessor instanceof BlockAccessor blockAccessor)) {
            return;
        }

        ITooltip tooltip = box.getTooltip();
        IPluginConfig config = IWailaConfig.get().getPlugin();
        if (!config.getKeys().contains(GOGGLES) || !config.get(GOGGLES)) {
            return;
        }

        boolean showDetails = accessor.showDetails();
        if (config.get(DETAILED) && !showDetails) {
            return;
        }

        boolean showGoggles = canShowGoggles(config, accessor);
        boolean addBasin = tooltip.get(GOGGLES).isEmpty();
        if (addBasin && (!showGoggles || !(blockAccessor.getBlockEntity() instanceof AirtightBasinBlockEntity))) {
            return;
        }

        Level level = accessor.getLevel();
        BlockEntity source = level.getBlockEntity(GoggleOverlayRenderer.proxiedOverlayPosition(level, blockAccessor.getPosition()));
        if (source == null || source.isRemoved() || !CCBAPI.MOD_ID.equals(BuiltInRegistries.BLOCK.getKey(source.getBlockState().getBlock()).getNamespace())) {
            return;
        }

        boolean grouped = showGoggles && source == blockAccessor.getBlockEntity() && ProcessingStorage.isGrouped(source);
        if (grouped || showGoggles && source instanceof AmethystCaptureCageBlockEntity) {
            tooltip.remove(JadeIds.UNIVERSAL_ITEM_STORAGE);
        }
        if (grouped) {
            tooltip.remove(GasStorageTooltipProvider.OVERPRESSURE_TOOLTIP);
        }
        Set<Section> hiddenSections = EnumSet.noneOf(Section.class);
        if (!tooltip.get(JadeIds.CORE_OBJECT_NAME).isEmpty()) {
            hiddenSections.add(Section.BLOCK_NAME);
        }
        if (!grouped && !tooltip.get(JadePlugin.GAS_STORAGE_BLOCK_TOOLTIP).isEmpty()) {
            hiddenSections.add(Section.GAS_STORAGE);
        }
        if (!tooltip.get(GasStorageTooltipProvider.OVERPRESSURE_TOOLTIP).isEmpty()) {
            hiddenSections.add(Section.OVERPRESSURE);
        }
        if (!tooltip.get(JadePlugin.GAS_PIPE_TELEMETRY_TOOLTIP).isEmpty()) {
            hiddenSections.add(Section.PIPE_TELEMETRY);
        }
        if (!tooltip.get(BreezeChamberProvider.INSTANCE.getUid()).isEmpty() || !tooltip.get(BreezeCoolerProvider.INSTANCE.getUid()).isEmpty() || !tooltip.get(MagmaCubeBurnerProvider.INSTANCE.getUid()).isEmpty()) {
            hiddenSections.add(Section.BREEZE_TIME);
        }
        if (!grouped && !tooltip.get(JadeIds.UNIVERSAL_FLUID_STORAGE).isEmpty()) {
            hiddenSections.add(Section.FLUID_STORAGE);
        }
        if (!tooltip.get(JadeIds.UNIVERSAL_ITEM_STORAGE).isEmpty()) {
            Section itemSection = GoggleItemStorageSource.section(source, blockAccessor.getBlockEntity());
            if (itemSection != null) {
                hiddenSections.add(itemSection);
            }
        }
        if (!grouped && hiddenSections.isEmpty()) {
            return;
        }

        GoggleTooltip lines = new GoggleTooltip(hiddenSections);
        if (source instanceof IHaveGoggleInformation goggles && showGoggles) {
            goggles.addToGoggleTooltip(lines, showDetails);
        }
        Map<Integer, List<List<IElement>>> bars = new HashMap<>();
        if (grouped) {
            bindStorage(tooltip, lines, Section.FLUID_STORAGE, JadeIds.UNIVERSAL_FLUID_STORAGE, bars);
            bindStorage(tooltip, lines, Section.GAS_STORAGE, JadePlugin.GAS_STORAGE_BLOCK_TOOLTIP, bars);
        }

        int warningStart = lines.size();
        if (source instanceof IHaveHoveringInformation hovering) {
            List<Component> warnings = new ArrayList<>();
            if (hovering.addToTooltip(warnings, showDetails)) {
                if (!lines.isEmpty()) {
                    lines.add(Component.empty());
                }
                lines.addAll(warnings);
            }
        }

        writeRows(tooltip, lines, bars, warningStart, addBasin);
    }

    private static void writeRows(ITooltip tooltip, GoggleTooltip lines, Map<Integer, List<List<IElement>>> bars, int warningStart, boolean addBasin) {
        IElementHelper elements = IElementHelper.get();
        List<List<IElement>> replacement = new ArrayList<>();
        List<List<IElement>> warningRows = new ArrayList<>();
        boolean separator = false;
        for (int index = 0; index < lines.size(); index++) {
            List<List<IElement>> rows = index < warningStart ? replacement : warningRows;
            Component line = lines.get(index);
            if (line.getString().isBlank()) {
                separator = !replacement.isEmpty();
                continue;
            }

            if (separator) {
                rows.add(List.of(elements.spacer(3, 3).tag(GOGGLES)));
                separator = false;
            }
            List<List<IElement>> storage = bars.get(index);
            if (storage != null) {
                rows.addAll(storage);
                continue;
            }

            Component displayedLine = line;
            if (line.getContents() instanceof LiteralContents(String text) && text.startsWith("    ")) {
                MutableComponent unindented = Component.literal(text.substring(4)).withStyle(line.getStyle());
                line.getSiblings().forEach(unindented::append);
                displayedLine = unindented;
            }
            rows.add(List.of(elements.text(displayedLine).tag(GOGGLES)));
        }
        if (addBasin) {
            int index = tooltip.get(JadeIds.CORE_OBJECT_NAME).isEmpty() ? 0 : 1;
            for (List<IElement> row : replacement) {
                tooltip.add(index++, row);
            }
        }
        else if (replacement.isEmpty()) {
            tooltip.remove(GOGGLES);
        }
        else {
            tooltip.replace(GOGGLES, ignored -> replacement);
        }

        if (warningRows.isEmpty()) {
            return;
        }
        int end = tooltip.size();
        if (end > 0 && tooltip.get(end - 1, Align.LEFT).stream().anyMatch(element -> JadeIds.CORE_MOD_NAME.equals(element.getTag()))) {
            end--;
        }
        for (List<IElement> row : warningRows) {
            tooltip.add(end++, row);
        }
    }

    private static void bindStorage(ITooltip tooltip, GoggleTooltip lines, Section section, ResourceLocation tag, Map<Integer, List<List<IElement>>> bars) {
        if (tooltip.get(tag).isEmpty()) {
            return;
        }

        List<Integer> values = new ArrayList<>();
        for (int index = 0; index < lines.size(); index++) {
            if (lines.getStorageValue(index) == section) {
                values.add(index);
            }
        }

        List<List<IElement>> rows = new ArrayList<>();
        int size = tooltip.size();
        for (int index = 0; index < size; index++) {
            List<IElement> row = tooltip.get(index, Align.LEFT);
            if (row.isEmpty() || !tag.equals(row.getFirst().getTag())) {
                continue;
            }

            rows.add(List.copyOf(row));
        }
        tooltip.remove(tag);

        // One fluid bar per row. Each gas starts with an icon and bar, then optional details and pressure.
        boolean gas = section == Section.GAS_STORAGE;
        List<Integer> starts = new ArrayList<>();
        for (int index = 0; index < rows.size(); index++) {
            if (!gas || rows.get(index).size() > 1) {
                starts.add(index);
            }
        }
        if (values.size() != starts.size()) {
            return;
        }

        IElementHelper elements = IElementHelper.get();
        starts.add(rows.size());
        for (int slot = 0; slot < values.size(); slot++) {
            int from = starts.get(slot);
            int end = starts.get(slot + 1);
            if (gas) {
                end--;
            }
            if (end <= from) {
                continue;
            }

            List<List<IElement>> group = new ArrayList<>();
            for (int row = from; row < end; row++) {
                List<IElement> indented = new ArrayList<>();
                indented.add(elements.spacer(8, 0).tag(tag));
                indented.addAll(rows.get(row));
                group.add(indented);
            }
            bars.put(values.get(slot), group);
        }
    }

    private static boolean canShowGoggles(IPluginConfig config, Accessor<?> accessor) {
        return !config.get(REQUIRES_GOGGLES) || GogglesItem.isWearingGoggles(accessor.getPlayer());
    }
}
