package net.ty.createcraftedbeginning.compat.jade;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.api.equipment.goggles.IHaveHoveringInformation;
import com.simibubi.create.content.equipment.goggles.GoggleOverlayRenderer;
import com.simibubi.create.content.equipment.goggles.GogglesItem;
import net.minecraft.ChatFormatting;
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
import net.ty.createcraftedbeginning.content.airtights.airtightbasin.AirtightBasinDisplay;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.platform.client.GoggleItemStorageSource;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip.Section;
import net.ty.createcraftedbeginning.recipe.temperature.TemperatureCondition;
import org.jetbrains.annotations.ApiStatus.Internal;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.JadeIds;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.config.IWailaConfig;
import snownee.jade.api.ui.IBoxElement;
import snownee.jade.api.ui.IElement;
import snownee.jade.api.ui.IElementHelper;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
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

        if (tooltip.get(GOGGLES).isEmpty()) {
            if (!(blockAccessor.getBlockEntity() instanceof AirtightBasinBlockEntity basin) || basin.isRemoved() || !canShowGoggles(config, accessor)) {
                return;
            }

            TemperatureCondition temperature = AirtightBasinDisplay.getTemperature(basin);
            Component value = CCBLang.translate(temperature.getTranslationKey()).color(temperature.getColor()).component();
            int index = tooltip.get(JadeIds.CORE_OBJECT_NAME).isEmpty() ? 0 : 1;
            tooltip.add(index, Component.translatable("jade.airtight_basin.temperature_state", value).withStyle(ChatFormatting.GRAY), GOGGLES);
            return;
        }

        Level level = accessor.getLevel();
        BlockEntity source = level.getBlockEntity(GoggleOverlayRenderer.proxiedOverlayPosition(level, blockAccessor.getPosition()));
        if (source == null || source.isRemoved() || !CCBAPI.MOD_ID.equals(BuiltInRegistries.BLOCK.getKey(source.getBlockState().getBlock()).getNamespace())) {
            return;
        }

        Set<Section> hiddenSections = EnumSet.noneOf(Section.class);
        if (!tooltip.get(JadeIds.CORE_OBJECT_NAME).isEmpty()) {
            hiddenSections.add(Section.BLOCK_NAME);
        }
        if (!tooltip.get(JadePlugin.GAS_STORAGE_BLOCK_TOOLTIP).isEmpty()) {
            hiddenSections.add(Section.GAS_STORAGE);
        }
        if (!tooltip.get(GasStorageTooltipProvider.OVERPRESSURE_TOOLTIP).isEmpty()) {
            hiddenSections.add(Section.OVERPRESSURE);
        }
        if (!tooltip.get(JadePlugin.GAS_PIPE_TELEMETRY_TOOLTIP).isEmpty()) {
            hiddenSections.add(Section.PIPE_TELEMETRY);
        }
        if (!tooltip.get(BreezeChamberProvider.INSTANCE.getUid()).isEmpty() || !tooltip.get(BreezeCoolerProvider.INSTANCE.getUid()).isEmpty()) {
            hiddenSections.add(Section.BREEZE_TIME);
        }
        if (!tooltip.get(JadeIds.UNIVERSAL_FLUID_STORAGE).isEmpty()) {
            hiddenSections.add(Section.FLUID_STORAGE);
        }
        if (!tooltip.get(JadeIds.UNIVERSAL_ITEM_STORAGE).isEmpty()) {
            Section itemSection = GoggleItemStorageSource.section(source, blockAccessor.getBlockEntity());
            if (itemSection != null) {
                hiddenSections.add(itemSection);
            }
        }
        if (hiddenSections.isEmpty()) {
            return;
        }

        List<Component> lines = new GoggleTooltip(hiddenSections);
        if (source instanceof IHaveGoggleInformation goggles && canShowGoggles(config, accessor)) {
            goggles.addToGoggleTooltip(lines, showDetails);
        }
        if (source instanceof IHaveHoveringInformation hovering) {
            List<Component> warnings = new ArrayList<>();
            if (hovering.addToTooltip(warnings, showDetails)) {
                if (!lines.isEmpty()) {
                    lines.add(Component.empty());
                }
                lines.addAll(warnings);
            }
        }

        IElementHelper elements = IElementHelper.get();
        List<List<IElement>> replacement = new ArrayList<>();
        boolean separator = false;
        for (Component line : lines) {
            if (line.getString().isBlank()) {
                separator = !replacement.isEmpty();
                continue;
            }

            if (separator) {
                replacement.add(List.of(elements.spacer(3, 3).tag(GOGGLES)));
                separator = false;
            }
            Component displayedLine = line;
            if (line.getContents() instanceof LiteralContents(String text) && text.startsWith("    ")) {
                MutableComponent unindented = Component.literal(text.substring(4)).withStyle(line.getStyle());
                line.getSiblings().forEach(unindented::append);
                displayedLine = unindented;
            }
            replacement.add(List.of(elements.text(displayedLine).tag(GOGGLES)));
        }
        if (replacement.isEmpty()) {
            tooltip.remove(GOGGLES);
            return;
        }

        tooltip.replace(GOGGLES, ignored -> replacement);
    }

    private static boolean canShowGoggles(IPluginConfig config, Accessor<?> accessor) {
        return !config.get(REQUIRES_GOGGLES) || GogglesItem.isWearingGoggles(accessor.getPlayer());
    }
}
