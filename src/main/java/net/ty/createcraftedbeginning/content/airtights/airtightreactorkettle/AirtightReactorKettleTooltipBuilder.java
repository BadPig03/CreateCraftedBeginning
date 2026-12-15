package net.ty.createcraftedbeginning.content.airtights.airtightreactorkettle;

import com.simibubi.create.content.kinetics.base.IRotate.SpeedLevel;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.gas.visual.OverpressureTooltips;
import net.ty.createcraftedbeginning.platform.client.GoggleStorageContents;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip;
import net.ty.createcraftedbeginning.recipe.temperature.TemperatureCondition;
import net.ty.createcraftedbeginning.registry.CCBBlocks;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
class AirtightReactorKettleTooltipBuilder {
    private final AirtightReactorKettleCore core;
    private final AirtightReactorKettleBlockEntity kettle;

    AirtightReactorKettleTooltipBuilder(AirtightReactorKettleCore core, AirtightReactorKettleBlockEntity kettle) {
        this.core = core;
        this.kettle = kettle;
    }

    void addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        GoggleTooltip.addBlockHeader(tooltip, "gui.airtight_reactor_kettle");
        boolean hasStoredInfo = GoggleStorageContents.append(tooltip, "gui.airtight_reactor_kettle", kettle.getAvailableItems(), kettle.getAvailableFluids(), kettle.getAvailableGases(), kettle.getGasStorageReadout());
        boolean hasOverpressureInfo = OverpressureTooltips.addStatus(tooltip, kettle.getOverpressureBehaviour(), kettle.getAvailableGases());
        if (hasStoredInfo || hasOverpressureInfo) {
            tooltip.add(CommonComponents.EMPTY);
        }

        addTemperatureInfo(tooltip);
        addKineticInfo(tooltip, isPlayerSneaking);
    }

    boolean addToTooltip(List<Component> tooltip) {
        AirtightReactorKettleStructureManager structureManager = core.getStructureManager();
        return GoggleTooltip.addKineticWarning(tooltip, structureManager.getOverstressed(), structureManager.getSpeed(), SpeedLevel.FAST, CCBBlocks.AIRTIGHT_REACTOR_KETTLE_STRUCTURAL_BLOCK.get());
    }

    private void addTemperatureInfo(List<Component> tooltip) {
        AirtightReactorKettleStructureManager structureManager = core.getStructureManager();
        TemperatureCondition condition = TemperatureCondition.getConditionByTemperature(structureManager.getTemperature());
        CCBLang.translate("gui.airtight_reactor_kettle.temperature_state").style(ChatFormatting.GRAY).forGoggles(tooltip);
        CCBLang.translate(condition.getTranslationKey()).color(condition.getColor()).forGoggles(tooltip, 1);
    }

    private void addKineticInfo(List<Component> tooltip, boolean isPlayerSneaking) {
        AirtightReactorKettleStructuralCogBlockEntity cog = core.getStructureManager().getKineticTooltipSource();
        if (cog == null) {
            return;
        }

        List<Component> kineticTooltip = new ArrayList<>();
        if (!cog.addToGoggleTooltip(kineticTooltip, isPlayerSneaking)) {
            return;
        }

        tooltip.add(CommonComponents.EMPTY);
        tooltip.addAll(kineticTooltip);
    }
}
