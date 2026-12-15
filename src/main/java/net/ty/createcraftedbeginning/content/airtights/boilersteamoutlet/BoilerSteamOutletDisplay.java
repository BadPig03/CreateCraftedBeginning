package net.ty.createcraftedbeginning.content.airtights.boilersteamoutlet;

import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.api.gas.handler.GasStorageHandler;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.gas.visual.GasUnitsTooltips;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip.Section;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class BoilerSteamOutletDisplay {
    private static final int GENERATION_BAR_SEGMENTS = 20;
    private static final int REQUEST_INTERVAL_TICKS = 10;

    private final BoilerSteamOutletBlockEntity outlet;
    private long nextRequestTick;

    BoilerSteamOutletDisplay(BoilerSteamOutletBlockEntity outlet) {
        this.outlet = outlet;
    }

    void appendGoggleTooltip(List<Component> tooltip, double generationRatio, GasStorageHandler storage) {
        GoggleTooltip.addBlockHeader(tooltip, "gui.boiler_steam_outlet.header");
        int filledSegments = Mth.ceil(generationRatio * GENERATION_BAR_SEGMENTS);
        MutableComponent bar = Component.empty();
        for (int segment = 1; segment <= GENERATION_BAR_SEGMENTS; segment++) {
            ChatFormatting color;
            if (segment > filledSegments) {
                color = ChatFormatting.DARK_RED;
            }
            else if (segment == filledSegments) {
                color = ChatFormatting.GREEN;
            }
            else {
                color = ChatFormatting.DARK_GREEN;
            }
            bar.append(Component.literal("|").withStyle(color));
        }

        CCBLang.translate("gui.boiler_steam_outlet.steam_generation").style(ChatFormatting.GRAY).forGoggles(tooltip);
        CCBLang.builder().add(bar).forGoggles(tooltip, 1);
        if (!GoggleTooltip.isVisible(tooltip, Section.GAS_STORAGE)) {
            return;
        }

        Level level = outlet.getLevel();
        if (level != null && level.isClientSide && !outlet.isVirtual()) {
            long now = level.getGameTime();
            if (now >= nextRequestTick) {
                nextRequestTick = now + REQUEST_INTERVAL_TICKS;
                CatnipServices.NETWORK.sendToServer(new BoilerSteamOutletContentsRequest(level.dimension().location(), outlet.getBlockPos()));
            }
        }

        tooltip.add(CommonComponents.EMPTY);
        GasUnitsTooltips.addContainer(tooltip, storage, false, outlet.getGasStorageReadout());
    }
}
