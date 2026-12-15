package net.ty.createcraftedbeginning.content.opticalpower.amethystcollectorpanel;

import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AmethystCollectorPanelTooltip {
    static void addToGoggleTooltip(List<Component> tooltip, AmethystCollectorPanelOutput output) {
        GoggleTooltip.addBlockHeader(tooltip, "gui.amethyst_collector_panel.header");
        CCBLang.translate("gui.amethyst_collector_panel.power").style(ChatFormatting.GRAY).forGoggles(tooltip);
        CCBLang.number(output.fluxLm()).space().translate("gui.unit.luminous_flux").style(ChatFormatting.AQUA).forGoggles(tooltip, 1);
    }

    static boolean addToTooltip(List<Component> tooltip, AmethystCollectorPanelOutput output) {
        String reason = switch (output.limitation()) {
            case NONE -> null;
            case OVERSIZED -> "gui.amethyst_collector_panel.oversized";
            case NO_SKYLIGHT -> "gui.amethyst_collector_panel.no_skylight";
            case NIGHT -> "gui.amethyst_collector_panel.night";
            case OBSTRUCTED -> "gui.amethyst_collector_panel.obstructed";
            case RAIN -> "gui.amethyst_collector_panel.rain";
        };
        if (reason == null) {
            return false;
        }

        CCBLang.translate("gui.warning").style(ChatFormatting.GOLD).forGoggles(tooltip);
        CCBLang.addToGoggles(tooltip, reason);
        return true;
    }
}
