package net.ty.createcraftedbeginning.content.magmacubeburner;

import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import net.createmod.catnip.lang.LangBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip.Section;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class MagmaCubeBurnerDisplay {
    private MagmaCubeBurnerDisplay() {
    }

    static void addToGoggleTooltip(List<Component> tooltip, Level level, HeatLevel heat, MagmaCubeBurnerBlockEntity burner, MagmaCubeBurnerTank tank) {
        LangBuilder state = switch (heat) {
            case KINDLED -> CCBLang.translate("gui.magma_cube_burner.burning").style(ChatFormatting.GOLD);
            case SEETHING -> CCBLang.translate("gui.magma_cube_burner.blazing").style(ChatFormatting.AQUA);
            default -> CCBLang.translate("gui.magma_cube_burner.unlit").style(ChatFormatting.GRAY);
        };
        if (GoggleTooltip.isVisible(tooltip, Section.BLOCK_NAME)) {
            CCBLang.translate("gui.magma_cube_burner").forGoggles(tooltip);
            CCBLang.translate("gui.magma_cube_burner.current_state").style(ChatFormatting.GRAY).forGoggles(tooltip);
            state.forGoggles(tooltip, 1);
        }
        else {
            CCBLang.translate("gui.breeze.current_state_inline", state).style(ChatFormatting.GRAY).forGoggles(tooltip);
        }

        boolean blazing = heat == HeatLevel.SEETHING;
        int burningTicks = burner.getRemainingTime(false);
        int blazingTicks = burner.getRemainingTime(true);
        int remaining = blazing ? blazingTicks : burningTicks;
        boolean creative = burner.isCreative();
        if ((creative || remaining > 0) && GoggleTooltip.isVisible(tooltip, Section.BREEZE_TIME)) {
            float rate = level.tickRateManager().tickrate();
            CCBLang.translate("gui.magma_cube_burner.remaining_time").style(ChatFormatting.GRAY).forGoggles(tooltip);
            LangBuilder time = creative ? CCBLang.translate("gui.fluid_container.infinity") : CCBLang.seconds(remaining, rate);
            time.style(ChatFormatting.GREEN).forGoggles(tooltip, 1);
            if (creative && blazingTicks > 0) {
                CCBLang.translate("gui.magma_cube_burner.blazing_time", CCBLang.seconds(blazingTicks, rate)).style(ChatFormatting.GRAY).forGoggles(tooltip, 1);
            }
            if ((creative || blazing) && burningTicks > 0) {
                CCBLang.translate("gui.magma_cube_burner.burning_time", CCBLang.seconds(burningTicks, rate)).style(ChatFormatting.GRAY).forGoggles(tooltip, 1);
            }
        }

        if (!GoggleTooltip.isVisible(tooltip, Section.FLUID_STORAGE)) {
            return;
        }

        GoggleTooltip.addFluidCapacity(tooltip, tank.getFluid(), tank.getCapacity());
    }
}
