package net.ty.createcraftedbeginning.content.airtights.airtightmeters;

import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.gas.visual.GasUnitFormat;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip.Section;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AirtightFlowmeterDisplay {
    private final AirtightFlowmeterBlockEntity flowmeter;

    AirtightFlowmeterDisplay(AirtightFlowmeterBlockEntity flowmeter) {
        this.flowmeter = flowmeter;
    }

    void appendReadings(List<Component> tooltip) {
        if (!GoggleTooltip.isVisible(tooltip, Section.PIPE_TELEMETRY)) {
            return;
        }

        CCBLang.translate("gui.gas_pipe.flow_rate").style(ChatFormatting.GRAY).forGoggles(tooltip, 1);
        CCBLang.text(GasUnitFormat.formatRate(flowmeter.getAverageFlowRate())).style(ChatFormatting.GOLD).forGoggles(tooltip, 2);
    }
}
