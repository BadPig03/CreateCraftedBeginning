package net.ty.createcraftedbeginning.platform.client;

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
import net.ty.createcraftedbeginning.gas.visual.GasUnitsTooltips;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip.Section;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GoggleStorageContents {
    private GoggleStorageContents() {
    }

    public static boolean append(List<Component> tooltip, String key, @Nullable IItemHandler items, @Nullable IFluidHandler fluids, @Nullable GasStorageHandler gases, GasStorageReadout readout) {
        CCBLang.translate(key + ".contents").style(ChatFormatting.GRAY).forGoggles(tooltip);

        int maxItemDisplay = ClientContextBridge.getMaxItemStackDisplay();
        int itemCount = addItemInfo(tooltip, key, items, maxItemDisplay);
        if (itemCount > maxItemDisplay) {
            CCBLang.translate(key + ".more", itemCount - maxItemDisplay).style(ChatFormatting.DARK_GRAY).forGoggles(tooltip, 2);
        }

        int fluidCount = addFluidInfo(tooltip, key, fluids);
        int gasCount = appendGasInfo(tooltip, key, gases, readout);
        if (itemCount + fluidCount + gasCount == 0) {
            tooltip.removeLast();
            return false;
        }

        return true;
    }

    private static int appendGasInfo(List<Component> tooltip, String key, @Nullable GasStorageHandler gases, GasStorageReadout readout) {
        if (gases == null || !GoggleTooltip.isVisible(tooltip, Section.GAS_STORAGE)) {
            return 0;
        }

        int gasCount = 0;
        int tanks = gases.getTanks();
        for (int tank = 0; tank < tanks; tank++) {
            GasStack gasStack = gases.getGasInTank(tank);
            if (gasStack.isEmpty()) {
                continue;
            }

            if (gasCount == 0) {
                CCBLang.translate(key + ".gases").style(ChatFormatting.GRAY).forGoggles(tooltip, 1);
            }
            GoggleTooltip.markStorageValue(tooltip, Section.GAS_STORAGE);
            GoggleCargoLines.appendStoredGas(tooltip, gases, tank, gasStack, 2);
            GasUnitsTooltips.addPressureReading(tooltip, gases, tank, 3, readout);
            gasCount++;
        }
        return gasCount;
    }

    private static int addItemInfo(List<Component> tooltip, String key, @Nullable IItemHandler items, int maxItemDisplay) {
        if (items == null || !GoggleTooltip.isVisible(tooltip, Section.ITEM_STORAGE)) {
            return 0;
        }

        int itemCount = 0;
        int slots = items.getSlots();
        for (int slot = 0; slot < slots; slot++) {
            ItemStack itemStack = items.getStackInSlot(slot);
            if (itemStack.isEmpty()) {
                continue;
            }

            if (itemCount == 0) {
                CCBLang.translate(key + ".items").style(ChatFormatting.GRAY).forGoggles(tooltip, 1);
            }
            if (itemCount < maxItemDisplay) {
                CCBLang.itemName(itemStack).style(ChatFormatting.GRAY).add(CCBLang.text(" x" + itemStack.getCount()).style(ChatFormatting.GREEN)).forGoggles(tooltip, 2);
            }
            itemCount++;
        }
        return itemCount;
    }

    private static int addFluidInfo(List<Component> tooltip, String key, @Nullable IFluidHandler fluids) {
        if (fluids == null || !GoggleTooltip.isVisible(tooltip, Section.FLUID_STORAGE)) {
            return 0;
        }

        LangBuilder unit = CCBLang.translate("gui.unit.milli_buckets");
        int fluidCount = 0;
        int tanks = fluids.getTanks();
        for (int tank = 0; tank < tanks; tank++) {
            FluidStack fluidStack = fluids.getFluidInTank(tank);
            if (fluidStack.isEmpty()) {
                continue;
            }

            if (fluidCount == 0) {
                CCBLang.translate(key + ".fluids").style(ChatFormatting.GRAY).forGoggles(tooltip, 1);
            }
            GoggleTooltip.markStorageValue(tooltip, Section.FLUID_STORAGE);
            CCBLang.fluidName(fluidStack).space().style(ChatFormatting.GRAY).add(CCBLang.number(fluidStack.getAmount()).space().add(unit).style(ChatFormatting.BLUE)).forGoggles(tooltip, 2);
            fluidCount++;
        }
        return fluidCount;
    }
}
