package net.ty.createcraftedbeginning.content.airtights.steampiston;

import com.simibubi.create.content.kinetics.base.IRotate.StressImpact;
import com.simibubi.create.foundation.utility.CreateLang;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class TankSteamEngineTooltip {
    private TankSteamEngineTooltip() {
    }

    static boolean addCapacity(List<Component> tooltip) {
        float capacity = SteamPowerCycle.getEngineCapacity();
        if (!StressImpact.isEnabled() || capacity <= 0) {
            return false;
        }

        CreateLang.translate("gui.goggles.generator_stats").forGoggles(tooltip);
        CreateLang.translate("tooltip.capacityProvided").style(ChatFormatting.GRAY).forGoggles(tooltip);
        CreateLang.number(capacity).translate("generic.unit.stress").style(ChatFormatting.AQUA).space().add(CreateLang.translate("gui.goggles.at_current_speed").style(ChatFormatting.DARK_GRAY)).forGoggles(tooltip, 1);
        return true;
    }
}
