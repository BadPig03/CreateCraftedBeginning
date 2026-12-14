package net.ty.createcraftedbeginning.content.airtights.airtightbasin;

import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.simibubi.create.content.processing.recipe.HeatCondition;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.ty.createcraftedbeginning.content.breezes.breezecooler.BreezeCoolerBasinCooling;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.platform.client.GoggleStorageContents;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip;
import net.ty.createcraftedbeginning.recipe.temperature.TemperatureCondition;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@Internal
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirtightBasinDisplay {
    private static final String KEY = "gui.airtight_basin";

    private AirtightBasinDisplay() {
    }

    public static TemperatureCondition getTemperature(AirtightBasinBlockEntity basin) {
        if (BreezeCoolerBasinCooling.hasChilledSource(basin)) {
            return TemperatureCondition.CHILLED;
        }

        Level level = basin.getLevel();
        if (level == null) {
            return TemperatureCondition.NONE;
        }

        BlockPos sourcePos = basin.getBlockPos().below();
        if (!level.isLoaded(sourcePos)) {
            return TemperatureCondition.NONE;
        }

        HeatLevel heat = BasinBlockEntity.getHeatLevelOf(level.getBlockState(sourcePos));
        if (HeatCondition.SUPERHEATED.testBlazeBurner(heat)) {
            return TemperatureCondition.SUPERHEATED;
        }

        if (HeatCondition.HEATED.testBlazeBurner(heat)) {
            return TemperatureCondition.HEATED;
        }

        return TemperatureCondition.NONE;
    }

    static void append(List<Component> tooltip, AirtightBasinBlockEntity basin, @Nullable IItemHandler items, @Nullable IFluidHandler fluids) {
        GoggleTooltip.addBlockHeader(tooltip, KEY);
        if (GoggleStorageContents.append(tooltip, KEY, items, fluids, basin.findGasPortHandler(), basin.getGasStorageReadout())) {
            tooltip.add(CommonComponents.EMPTY);
        }

        TemperatureCondition temperature = getTemperature(basin);
        CCBLang.translate(KEY + ".temperature_state").style(ChatFormatting.GRAY).forGoggles(tooltip);
        CCBLang.translate(temperature.getTranslationKey()).color(temperature.getColor()).forGoggles(tooltip, 1);
    }
}
