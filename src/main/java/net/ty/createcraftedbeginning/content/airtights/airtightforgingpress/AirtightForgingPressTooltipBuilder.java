package net.ty.createcraftedbeginning.content.airtights.airtightforgingpress;

import com.simibubi.create.content.kinetics.base.IRotate.SpeedLevel;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.gas.visual.OverpressureTooltips;
import net.ty.createcraftedbeginning.platform.client.GoggleStorageContents;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip.Section;
import net.ty.createcraftedbeginning.registry.CCBBlocks;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
class AirtightForgingPressTooltipBuilder {
    private final AirtightForgingPressCore core;
    private final AirtightForgingPressBlockEntity press;

    AirtightForgingPressTooltipBuilder(AirtightForgingPressCore core, AirtightForgingPressBlockEntity press) {
        this.core = core;
        this.press = press;
    }

    void addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        addStoredInfo(tooltip);
        OverpressureTooltips.addStatus(tooltip, press.getOverpressureBehaviour(), press.getGasCapability());
        addKineticInfo(tooltip, isPlayerSneaking);
    }

    boolean addToTooltip(List<Component> tooltip) {
        AirtightForgingPressStructureManager structureManager = core.getStructureManager();
        return GoggleTooltip.addKineticWarning(tooltip, structureManager.getOverstressed(), structureManager.getSpeed(), SpeedLevel.FAST, CCBBlocks.AIRTIGHT_FORGING_PRESS_STRUCTURAL_BLOCK.get());
    }

    private void addKineticInfo(List<Component> tooltip, boolean isPlayerSneaking) {
        AirtightForgingPressStructuralShaftBlockEntity shaft = core.getStructureManager().getKineticTooltipSource();
        if (shaft == null) {
            return;
        }

        if (tooltip.isEmpty() || tooltip.size() == 1 && GoggleTooltip.isVisible(tooltip, Section.BLOCK_NAME)) {
            shaft.appendStressImpact(tooltip);
            return;
        }

        List<Component> kineticTooltip = new ArrayList<>();
        if (!shaft.addToGoggleTooltip(kineticTooltip, isPlayerSneaking) || kineticTooltip.isEmpty()) {
            return;
        }

        if (!tooltip.isEmpty()) {
            tooltip.add(CommonComponents.EMPTY);
        }
        tooltip.addAll(kineticTooltip);
    }

    private void addStoredInfo(List<Component> tooltip) {
        GoggleTooltip.addBlockHeader(tooltip, "gui.airtight_forging_press");
        ItemStack pressHeadStack = press.getPressHeadInventory().getStackInSlot(0);
        if (!pressHeadStack.isEmpty() && GoggleTooltip.isVisible(tooltip, Section.PRESS_HEAD)) {
            CCBLang.translate("gui.airtight_forging_press.press_head_tool").style(ChatFormatting.GRAY).forGoggles(tooltip);
            CCBLang.itemName(pressHeadStack).style(ChatFormatting.GRAY).forGoggles(tooltip, 1);
        }

        ItemStack processingStack = press.getAdditionInventory().getStackInSlot(0);
        if (!processingStack.isEmpty() && GoggleTooltip.isVisible(tooltip, Section.PROCESSING_MATERIAL)) {
            CCBLang.translate("gui.airtight_forging_press.processing_material").style(ChatFormatting.GRAY).forGoggles(tooltip);
            CCBLang.itemName(processingStack).style(ChatFormatting.GRAY).add(CCBLang.text(" x" + processingStack.getCount()).style(ChatFormatting.GREEN)).forGoggles(tooltip, 1);
        }

        GoggleStorageContents.append(tooltip, "gui.airtight_forging_press", press.getInputOutputCapability(), press.getFluidCapability(), press.getGasCapability(), press.getGasStorageReadout());
    }
}
