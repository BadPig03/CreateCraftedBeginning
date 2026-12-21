package net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber;

import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip;
import net.ty.createcraftedbeginning.recipe.temperature.TemperatureCondition;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PhotothermalChamberTooltip {
    private PhotothermalChamberTooltip() {
    }

    static void addToGoggleTooltip(List<Component> tooltip, double incidentFluxLm, int outputHeatLevel, boolean unavailable) {
        GoggleTooltip.addBlockHeader(tooltip, "gui.photothermal_chamber.header");
        if (unavailable) {
            CCBLang.translate("gui.optical_power.state_unavailable").style(ChatFormatting.GRAY).forGoggles(tooltip);
            return;
        }

        CCBLang.translate("gui.photothermal_chamber.input").style(ChatFormatting.GRAY).forGoggles(tooltip);
        CCBLang.number(incidentFluxLm).space().translate("gui.unit.luminous_flux").style(ChatFormatting.AQUA).forGoggles(tooltip, 1);
        CCBLang.translate("gui.photothermal_chamber.heat").style(ChatFormatting.GRAY).forGoggles(tooltip);
        String heatStatus = switch (outputHeatLevel) {
            case PhotothermalHeatState.HEATED -> "gui.photothermal_chamber.heated";
            case PhotothermalHeatState.SUPERHEATED -> "gui.photothermal_chamber.superheated";
            default -> "gui.photothermal_chamber.inactive";
        };
        TemperatureCondition condition = switch (outputHeatLevel) {
            case PhotothermalHeatState.HEATED -> TemperatureCondition.HEATED;
            case PhotothermalHeatState.SUPERHEATED -> TemperatureCondition.SUPERHEATED;
            default -> TemperatureCondition.NONE;
        };
        int heatColor = condition.getColor();
        CCBLang.translate(heatStatus).color(heatColor).forGoggles(tooltip, 1);
    }
}
