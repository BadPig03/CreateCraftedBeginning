package net.ty.createcraftedbeginning.platform.client;

import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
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

    public static void appendGas(List<Component> contents, GasStack gas, int indent) {
        CCBLang.gasName(gas).space().style(ChatFormatting.GRAY).add(GasUnitFormat.amount(gas.getAmount()).style(ChatFormatting.AQUA)).forGoggles(contents, indent);
    }
}
