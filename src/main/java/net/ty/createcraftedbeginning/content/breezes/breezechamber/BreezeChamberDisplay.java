package net.ty.createcraftedbeginning.content.breezes.breezechamber;

import com.simibubi.create.foundation.fluid.SmartFluidTank;
import net.createmod.catnip.lang.LangBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.api.gas.handler.GasStorageHandler;
import net.ty.createcraftedbeginning.content.breezes.breezechamber.BreezeChamberBlock.WindLevel;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.gas.visual.GasUnitsTooltips;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip.Section;
import net.ty.createcraftedbeginning.recipe.WindChargingFluidIndex.Effect;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class BreezeChamberDisplay {
    private final BreezeChamberBlockEntity chamber;

    BreezeChamberDisplay(BreezeChamberBlockEntity chamber) {
        this.chamber = chamber;
    }

    boolean addToGoggleTooltip(List<Component> tooltip) {
        Level level = chamber.getLevel();
        if (level == null) {
            return false;
        }

        WindLevel windLevel = chamber.getWindLevel();
        boolean compact = !GoggleTooltip.isVisible(tooltip, Section.BLOCK_NAME);
        if (compact) {
            CCBLang.translate("gui.breeze.current_state_inline", CCBLang.translate(windLevel.getTranslatable()).style(windLevel.getChatFormatting())).style(ChatFormatting.GRAY).forGoggles(tooltip);
        }
        else {
            CCBLang.translate("gui.breeze_chamber").forGoggles(tooltip);
            CCBLang.translate("gui.breeze_chamber.current_state").style(ChatFormatting.GRAY).forGoggles(tooltip);
            CCBLang.translate(windLevel.getTranslatable()).style(windLevel.getChatFormatting()).forGoggles(tooltip, 1);
        }

        BreezeChamberGasProcessor gasProcessor = chamber.getGasProcessorInternal();
        boolean isControllerActive = gasProcessor.isControllerActive();
        int remainingTime = chamber.getWindRemainingTime();
        if (windLevel != WindLevel.CALM) {
            if (GoggleTooltip.isVisible(tooltip, Section.BREEZE_TIME)) {
                CCBLang.translate("gui.breeze_chamber.remaining_time").style(ChatFormatting.GRAY).forGoggles(tooltip);
                ChatFormatting timeColor = remainingTime > 0 ? ChatFormatting.GREEN : ChatFormatting.RED;
                if (chamber.isCreative()) {
                    CCBLang.translate("gui.gas_container.infinity").style(timeColor).forGoggles(tooltip, 1);
                }
                else {
                    CCBLang.seconds(remainingTime, level.tickRateManager().tickrate()).style(timeColor).forGoggles(tooltip, 1);
                }
            }
            if (isControllerActive && compact) {
                CCBLang.translate("gui.breeze_chamber.energization_level_inline", CCBLang.number(chamber.getWindRemainingLevel()).style(ChatFormatting.BLUE)).style(ChatFormatting.GRAY).forGoggles(tooltip);
            }
            else if (isControllerActive) {
                CCBLang.translate("gui.breeze_chamber.energization_level").style(ChatFormatting.GRAY).forGoggles(tooltip);
                CCBLang.translate("gui.breeze_chamber.current_level", CCBLang.number(chamber.getWindRemainingLevel())).style(ChatFormatting.BLUE).forGoggles(tooltip, 1);
            }
        }

        if (GoggleTooltip.isVisible(tooltip, Section.FLUID_STORAGE)) {
            SmartFluidTank tank = chamber.getFluidTankInternal().getPrimaryHandler();
            FluidStack fluid = tank.getFluid();
            tooltip.add(CommonComponents.EMPTY);
            LangBuilder unit = CCBLang.translate("gui.unit.milli_buckets");
            CCBLang.translate("gui.fluid_container.capacity").style(ChatFormatting.GRAY).forGoggles(tooltip);
            if (fluid.isEmpty()) {
                CCBLang.number(tank.getCapacity()).space().add(unit).style(ChatFormatting.GOLD).forGoggles(tooltip, 1);
            }
            else {
                CCBLang.fluidName(fluid).style(ChatFormatting.WHITE).forGoggles(tooltip, 1);
                CCBLang.number(fluid.getAmount()).space().add(unit).style(ChatFormatting.GOLD).text(ChatFormatting.GRAY, " / ").add(CCBLang.number(tank.getCapacity()).space().add(unit).style(ChatFormatting.DARK_GRAY)).forGoggles(tooltip, 1);
            }
        }

        if (isControllerActive) {
            return true;
        }

        tooltip.add(CommonComponents.EMPTY);
        GasStorageHandler outputHandler = chamber.getTankBehaviourInternal().getPrimaryHandler();
        GasUnitsTooltips.addContainer(tooltip, outputHandler, false, chamber.getGasStorageReadout());
        return true;
    }

    boolean addToTooltip(List<Component> tooltip) {
        Level level = chamber.getLevel();
        if (level == null) {
            return false;
        }

        BreezeChamberGasProcessor gasProcessor = chamber.getGasProcessorInternal();
        boolean active = gasProcessor.isControllerActive();
        boolean hasInvalidInput = !active && gasProcessor.isInputInvalid();
        boolean hasOutputFailure = !active && gasProcessor.isOutputBlocked();
        BreezeChamberFluidTank tank = chamber.getFluidTankInternal();
        Effect effect = tank.getEffect(level);
        boolean hasInvalidFluid = !tank.isEmpty() && effect.amount() <= 0;
        if (!hasInvalidInput && !hasOutputFailure && !hasInvalidFluid) {
            return false;
        }

        CCBLang.translate("gui.warning").style(ChatFormatting.GOLD).forGoggles(tooltip);
        if (hasInvalidFluid) {
            String key = effect == Effect.CONFLICT ? "gui.breeze_chamber.conflicting_fluid" : "gui.breeze_chamber.invalid_fluid";
            CCBLang.addToGoggles(tooltip, key);
        }
        if (hasInvalidInput) {
            Gas tankGasType = gasProcessor.getTankGasType();
            CCBLang.addToGoggles(tooltip, "gui.breeze_chamber.invalid_gas", Component.translatable(tankGasType.getTranslationKey()));
        }
        if (hasOutputFailure) {
            CCBLang.addToGoggles(tooltip, "gui.breeze_chamber.output_failed");
        }
        return true;
    }
}
