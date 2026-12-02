package net.ty.createcraftedbeginning.content.airtights.airtightbasin;

import com.simibubi.create.foundation.utility.CreateLang;
import net.createmod.catnip.lang.LangBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.handler.GasStorageHandler;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.gas.visual.GasStorageReadout;
import net.ty.createcraftedbeginning.gas.visual.GasUnitFormat;
import net.ty.createcraftedbeginning.gas.visual.GasUnitsTooltips;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip.Section;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip;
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
            appendFluids(contents, fluids);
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

            CreateLang.text("").add(Component.translatable(item.getDescriptionId()).withStyle(ChatFormatting.GRAY)).add(CreateLang.text(" x" + item.getCount()).style(ChatFormatting.GREEN)).forGoggles(contents, 1);
        }
    }

    private static void appendFluids(List<Component> contents, IFluidHandler fluids) {
        LangBuilder unit = CreateLang.translate("generic.unit.millibuckets");
        int tanks = fluids.getTanks();
        for (int tank = 0; tank < tanks; tank++) {
            FluidStack fluid = fluids.getFluidInTank(tank);
            if (fluid.isEmpty()) {
                continue;
            }

            CreateLang.text("").add(CreateLang.fluidName(fluid).space().style(ChatFormatting.GRAY).add(CreateLang.number(fluid.getAmount()).add(unit).style(ChatFormatting.BLUE))).forGoggles(contents, 1);
        }
    }

    private static void appendGases(List<Component> contents, GasStorageHandler gases, GasStorageReadout readout) {
        int tanks = gases.getTanks();
        for (int tank = 0; tank < tanks; tank++) {
            GasStack gas = gases.getGasInTank(tank);
            if (gas.isEmpty()) {
                continue;
            }

            CCBLang.gasName(gas).space().style(ChatFormatting.GRAY).add(GasUnitFormat.amount(gas.getAmount()).style(ChatFormatting.AQUA)).forGoggles(contents, 1);
            GasUnitsTooltips.addPressureReading(contents, gases, tank, 2, readout);
        }
    }
}
