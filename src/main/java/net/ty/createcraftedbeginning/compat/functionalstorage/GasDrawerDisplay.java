package net.ty.createcraftedbeginning.compat.functionalstorage;

import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.handler.GasStorageHandler;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.gas.visual.GasStorageReadout;
import net.ty.createcraftedbeginning.gas.visual.GasUnitsTooltips;
import net.ty.createcraftedbeginning.platform.client.GoggleCargoLines;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip.Section;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasDrawerDisplay {
    private GasDrawerDisplay() {
    }

    static boolean addToGoggleTooltip(List<Component> tooltip, GasStorageHandler handler, boolean creative, GasStorageReadout readout) {
        if (!GoggleTooltip.isVisible(tooltip, Section.GAS_STORAGE)) {
            return false;
        }

        int tanks = handler.getTanks();
        if (tanks == 1) {
            GasUnitsTooltips.addContainer(tooltip, handler, creative, readout);
            return true;
        }

        CCBLang.translate("gui.gas_container").forGoggles(tooltip);
        for (int tank = 0; tank < tanks; tank++) {
            GasStack gas = handler.getGasInTank(tank);
            if (gas.isEmpty()) {
                CCBLang.translate("gui.gas_container.empty").style(ChatFormatting.GRAY).forGoggles(tooltip, 1);
            }
            else if (creative) {
                CCBLang.gasName(gas).space().style(ChatFormatting.GRAY).add(CCBLang.translate("gui.gas_container.infinity").style(ChatFormatting.AQUA)).forGoggles(tooltip, 1);
            }
            else {
                GoggleCargoLines.appendStoredGas(tooltip, handler, tank, gas, 1);
            }
            GasUnitsTooltips.addPressureReading(tooltip, handler, tank, 2, readout);
        }
        return true;
    }
}
