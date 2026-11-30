package net.ty.createcraftedbeginning.content.airtights.airtightregulatorpump;

import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.gas.visual.GasPipeReadout.RegulatorConfiguration;
import net.ty.createcraftedbeginning.gas.visual.GasPipeTooltips;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip.Section;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AirtightRegulatorPumpDisplay {
    private final AirtightRegulatorPumpBlockEntity regulatorPump;

    AirtightRegulatorPumpDisplay(AirtightRegulatorPumpBlockEntity regulatorPump) {
        this.regulatorPump = regulatorPump;
    }

    void appendReadings(List<Component> tooltip) {
        if (!GoggleTooltip.isVisible(tooltip, Section.PIPE_TELEMETRY)) {
            return;
        }

        RegulatorConfiguration readout = regulatorPump.getGasPipeReadout();
        GasPipeTooltips.addOutletSetPressure(tooltip, readout.outletSetPressurePa());
        CCBLang.translate("gui.airtight_regulator_pump.max_pressure_rise").style(ChatFormatting.GRAY).forGoggles(tooltip, 1);
        CCBLang.text(GasPressure.formatAtm(readout.maxPressureRisePa())).style(ChatFormatting.GOLD).forGoggles(tooltip, 2);
    }
}
