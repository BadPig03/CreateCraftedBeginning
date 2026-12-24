package net.ty.createcraftedbeginning.gas.visual;

import com.simibubi.create.foundation.utility.CreateLang;
import net.createmod.catnip.lang.LangBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip.Section;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasPipeTooltips {
    private GasPipeTooltips() {
    }

    public static boolean addReadings(List<Component> tooltip, Consumer<List<Component>> appendReadings) {
        boolean showHeading = GoggleTooltip.isVisible(tooltip, Section.PIPE_TELEMETRY);
        if (showHeading) {
            addHeading(tooltip);
        }
        int firstReading = tooltip.size();
        appendReadings.accept(tooltip);
        if (tooltip.size() > firstReading) {
            return true;
        }

        if (showHeading) {
            tooltip.removeLast();
        }
        return false;
    }

    public static void startContents(List<Component> tooltip, boolean hasReadings) {
        if (hasReadings) {
            tooltip.add(CommonComponents.EMPTY);
            return;
        }

        addHeading(tooltip);
    }

    public static void addContents(List<Component> tooltip, Component name, long amountGu, boolean belowOneGu) {
        CCBLang.builder().add(name.copy()).style(ChatFormatting.GRAY).forGoggles(tooltip, 1);
        LangBuilder amount = amount(amountGu, belowOneGu);
        if (amount == null) {
            return;
        }

        tooltip.add(CommonComponents.EMPTY);
        addAmountLabel(tooltip);
        amount.forGoggles(tooltip, 2);
    }

    public static void addAmountLabel(List<Component> tooltip) {
        CCBLang.translate("gui.gas_container.amount").style(ChatFormatting.GRAY).forGoggles(tooltip, 1);
    }

    public static @Nullable LangBuilder amount(long amountGu, boolean belowOneGu) {
        if (belowOneGu) {
            return CCBLang.text("<1").add(CCBLang.translate("gui.unit.gas_units")).style(ChatFormatting.GOLD);
        }

        if (amountGu == 0) {
            return null;
        }

        return GasUnitFormat.amount(amountGu).style(ChatFormatting.GOLD);
    }

    public static void addStressImpact(List<Component> tooltip, float stressAtBase, float theoreticalSpeed) {
        int indent = GoggleTooltip.isVisible(tooltip, Section.PIPE_TELEMETRY) ? 1 : 0;
        float stress = stressAtBase * Math.abs(theoreticalSpeed);
        CreateLang.translate("tooltip.stressImpact").style(ChatFormatting.GRAY).forGoggles(tooltip, indent);
        CreateLang.number(stress).translate("generic.unit.stress").style(ChatFormatting.AQUA).space().add(CreateLang.translate("gui.goggles.at_current_speed").style(ChatFormatting.DARK_GRAY)).forGoggles(tooltip, indent + 1);
    }

    public static void addOutletSetPressure(List<Component> tooltip, long pressurePa) {
        CCBLang.translate("gui.airtight_regulator_pump.outlet_set_pressure").style(ChatFormatting.GRAY).forGoggles(tooltip, 1);
        ChatFormatting color = GasPressureLimits.isOverpressure(pressurePa) ? ChatFormatting.RED : ChatFormatting.GOLD;
        CCBLang.text(GasPressure.formatAtm(pressurePa)).style(color).forGoggles(tooltip, 2);
    }

    private static void addHeading(List<Component> tooltip) {
        CCBLang.translate("gui.airtight_pipe.contents").forGoggles(tooltip);
    }
}
