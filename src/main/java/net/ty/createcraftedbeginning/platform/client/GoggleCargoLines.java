package net.ty.createcraftedbeginning.platform.client;

import com.simibubi.create.foundation.utility.CreateLang;
import net.createmod.catnip.lang.LangBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.gas.visual.GasUnitFormat;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GoggleCargoLines {
    private GoggleCargoLines() {
    }

    public static void appendItem(List<Component> contents, Component name, int count) {
        CreateLang.text("").add(name.copy().withStyle(ChatFormatting.GRAY)).add(CreateLang.text(" x" + count).style(ChatFormatting.GREEN)).forGoggles(contents, 1);
    }

    public static void appendFluids(List<Component> contents, IFluidHandler fluids) {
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

    public static void appendGas(List<Component> contents, GasStack gas) {
        CCBLang.gasName(gas).space().style(ChatFormatting.GRAY).add(GasUnitFormat.amount(gas.getAmount()).style(ChatFormatting.AQUA)).forGoggles(contents, 1);
    }
}
