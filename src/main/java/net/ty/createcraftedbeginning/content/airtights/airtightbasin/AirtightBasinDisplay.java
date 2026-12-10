package net.ty.createcraftedbeginning.content.airtights.airtightbasin;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.handler.GasStorageHandler;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.gas.visual.GasStorageReadout;
import net.ty.createcraftedbeginning.gas.visual.GasUnitsTooltips;
import net.ty.createcraftedbeginning.platform.client.GoggleCargoLines;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip.Section;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AirtightBasinDisplay {
    private AirtightBasinDisplay() {
    }

    static void append(List<Component> tooltip, @Nullable IItemHandler items, @Nullable IFluidHandler fluids, GasStorageHandler gases, GasStorageReadout readout) {
        List<Component> contents = new ArrayList<>();
        if (items != null && GoggleTooltip.isVisible(tooltip, Section.ITEM_STORAGE)) {
            appendItems(contents, items);
        }
        if (fluids != null && GoggleTooltip.isVisible(tooltip, Section.FLUID_STORAGE)) {
            GoggleCargoLines.appendFluids(contents, fluids);
        }
        if (GoggleTooltip.isVisible(tooltip, Section.GAS_STORAGE)) {
            appendGases(contents, gases, readout);
        }
        if (contents.isEmpty()) {
            return;
        }

        CCBLang.translate("gui.airtight_basin.contents").forGoggles(tooltip);
        tooltip.addAll(contents);
    }

    private static void appendItems(List<Component> contents, IItemHandler items) {
        int slots = items.getSlots();
        for (int slot = 0; slot < slots; slot++) {
            ItemStack item = items.getStackInSlot(slot);
            if (item.isEmpty()) {
                continue;
            }

            GoggleCargoLines.appendItem(contents, Component.translatable(item.getDescriptionId()), item.getCount());
        }
    }

    private static void appendGases(List<Component> contents, GasStorageHandler gases, GasStorageReadout readout) {
        int tanks = gases.getTanks();
        for (int tank = 0; tank < tanks; tank++) {
            GasStack gas = gases.getGasInTank(tank);
            if (gas.isEmpty()) {
                continue;
            }

            GoggleCargoLines.appendGas(contents, gas);
            GasUnitsTooltips.addPressureReading(contents, gases, tank, 2, readout);
        }
    }
}
