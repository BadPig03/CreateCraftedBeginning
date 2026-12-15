package net.ty.createcraftedbeginning.platform.client;

import net.createmod.catnip.lang.LangBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.handler.GasStorageHandler;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.gas.visual.GasUnitFormat;
import net.ty.createcraftedbeginning.gas.visual.GasUnitsTooltips;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GoggleCargoLines {
    private GoggleCargoLines() {
    }

    public static void appendGas(List<Component> contents, GasStack gas, int indent) {
        appendGas(contents, gas, GasUnitFormat.amount(gas.getAmount()).style(ChatFormatting.AQUA), indent);
    }

    public static void appendStoredGas(List<Component> contents, GasStorageHandler handler, int tank, GasStack gas, int indent) {
        long amount = gas.getAmount();
        appendGas(contents, gas, GasUnitFormat.amount(amount).style(GasUnitsTooltips.amountColor(handler, tank, amount)), indent);
    }

    private static void appendGas(List<Component> contents, GasStack gas, LangBuilder amount, int indent) {
        CCBLang.gasName(gas).space().style(ChatFormatting.GRAY).add(amount).forGoggles(contents, indent);
    }
}
