package net.ty.createcraftedbeginning.content.airtights.airtightfractionationtower;

import net.createmod.catnip.lang.LangBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.gas.visual.OverpressureTooltips;
import net.ty.createcraftedbeginning.platform.client.GoggleStorageContents;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip.Section;
import net.ty.createcraftedbeginning.recipe.temperature.TemperatureCondition;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AirtightFractionationTowerTooltipBuilder {
    private static final int PROGRESS_BAR_SEGMENTS = 20;

    private final AirtightFractionationTowerBlockEntity tower;

    AirtightFractionationTowerTooltipBuilder(AirtightFractionationTowerBlockEntity tower) {
        this.tower = tower;
    }

    private static void addProgressInfo(AirtightFractionationTowerCrafting crafting, List<Component> tooltip) {
        int duration = crafting.getDuration();
        if (duration <= 0) {
            return;
        }

        int progress = Mth.clamp(crafting.getProgress(), 0, duration);
        double filled = (double) progress * PROGRESS_BAR_SEGMENTS / duration;
        int completedSegments = Mth.floor(filled);
        int occupiedSegments = Mth.ceil(filled);
        MutableComponent bar = Component.empty();
        for (int segment = 1; segment <= PROGRESS_BAR_SEGMENTS; segment++) {
            ChatFormatting color;
            if (segment > occupiedSegments) {
                color = ChatFormatting.DARK_RED;
            }
            else if (segment > completedSegments) {
                color = ChatFormatting.YELLOW;
            }
            else {
                color = ChatFormatting.DARK_GREEN;
            }
            bar.append(Component.literal("|").withStyle(color));
        }
        int percentage = (int) ((long) progress * 100 / duration);
        bar.append(CCBLang.text(' ' + String.valueOf(percentage) + '%').style(ChatFormatting.GRAY).component());
        CCBLang.translate("gui.airtight_fractionation_tower.progress").style(ChatFormatting.GRAY).forGoggles(tooltip);
        CCBLang.builder().add(bar).forGoggles(tooltip, 1);
    }

    boolean addToGoggleTooltip(List<Component> tooltip) {
        BlockPos origin = tower.getOrigin();
        if (origin == null || tower.isRemoved()) {
            return false;
        }

        int layer = tower.getBlockPos().getY() - origin.getY() + 1;
        LangBuilder heading = CCBLang.builder();
        if (GoggleTooltip.isVisible(tooltip, Section.BLOCK_NAME)) {
            heading.translate("gui.airtight_fractionation_tower");
        }
        heading.add(CCBLang.translate("gui.airtight_fractionation_tower.layer", layer).style(ChatFormatting.GRAY)).forGoggles(tooltip);
        if (addStoredInfo(tooltip)) {
            tooltip.add(CommonComponents.EMPTY);
        }

        AirtightFractionationTowerBlockEntity controller = tower.findTowerController();
        if (controller == null) {
            return true;
        }

        addProgressInfo(controller.getCrafting(), tooltip);
        AirtightFractionationTowerStructureManager structureManager = controller.getStructureManager();
        TemperatureCondition condition = TemperatureCondition.getConditionByTemperature(structureManager.getTemperature());
        String modeKey = switch (structureManager.getProcessingMode()) {
            case NONE -> "none";
            case FRACTIONATION -> "fractionation";
            case CONDENSATION -> "condensation";
        };
        CCBLang.translate("gui.airtight_fractionation_tower.mode").style(ChatFormatting.GRAY).forGoggles(tooltip);
        CCBLang.translate("gui.airtight_fractionation_tower.mode." + modeKey).color(condition.getColor()).forGoggles(tooltip, 1);
        CCBLang.translate("gui.airtight_fractionation_tower.temperature_state").style(ChatFormatting.GRAY).forGoggles(tooltip);
        CCBLang.translate(condition.getTranslationKey()).color(condition.getColor()).forGoggles(tooltip, 1);
        OverpressureTooltips.addStatus(tooltip, controller.getOverpressureReadout());
        return true;
    }

    boolean addToTooltip(List<Component> tooltip) {
        AirtightFractionationTowerBlockEntity controller = tower.findTowerController();
        if (controller == null) {
            return false;
        }

        String issueKey = switch (controller.getCrafting().getProcessingIssue()) {
            case HEIGHT -> "gui.airtight_fractionation_tower.failure.height";
            case TEMPERATURE -> "gui.airtight_fractionation_tower.failure.temperature";
            case OUTPUT -> "gui.airtight_fractionation_tower.failure.output";
            case NONE -> "";
        };
        if (issueKey.isEmpty()) {
            return false;
        }

        CCBLang.translate("gui.warning").style(ChatFormatting.GOLD).forGoggles(tooltip);
        CCBLang.addToGoggles(tooltip, issueKey);
        return true;
    }

    private boolean addStoredInfo(List<Component> tooltip) {
        return GoggleStorageContents.append(tooltip, "gui.airtight_fractionation_tower", tower.getItemCapability(), tower.getFluidCapability(), tower.findGasPortHandler(), tower.getGasStorageReadout());
    }
}
