package net.ty.createcraftedbeginning.platform.client;

import com.simibubi.create.content.kinetics.base.IRotate.SpeedLevel;
import com.simibubi.create.foundation.item.TooltipHelper;
import com.simibubi.create.foundation.utility.CreateLang;
import net.createmod.catnip.lang.FontHelper.Palette;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GoggleTooltip extends ArrayList<Component> {
    private final Set<Section> hiddenSections;
    private final Map<Integer, Section> storageValues = new HashMap<>();

    public GoggleTooltip(Set<Section> hiddenSections) {
        this.hiddenSections = Set.copyOf(hiddenSections);
    }

    public static void addBlockHeader(List<Component> tooltip, String key, Object... args) {
        if (!isVisible(tooltip, Section.BLOCK_NAME)) {
            return;
        }

        CCBLang.translate(key, args).forGoggles(tooltip);
    }

    public static boolean addKineticWarning(List<Component> tooltip, boolean overstressed, float speed, SpeedLevel minimum, Block block) {
        Component hint;
        if (overstressed && ClientContextBridge.isOverstressedTooltipEnabled()) {
            CreateLang.translate("gui.stressometer.overstressed").style(ChatFormatting.GOLD).forGoggles(tooltip);
            hint = CreateLang.translateDirect("gui.contraptions.network_overstressed");
        } else if (speed != 0 && Mth.abs(speed) < minimum.getSpeedValue()) {
            CreateLang.translate("tooltip.speedRequirement").style(ChatFormatting.GOLD).forGoggles(tooltip);
            String blockName = Component.translatable(block.getDescriptionId()).getString();
            hint = CreateLang.translateDirect("gui.contraptions.not_fast_enough", blockName);
        } else {
            return false;
        }

        for (Component line : TooltipHelper.cutTextComponent(hint, Palette.GRAY_AND_WHITE)) {
            CreateLang.builder().add(line.copy()).forGoggles(tooltip);
        }
        return true;
    }

    public static boolean isVisible(List<Component> tooltip, Section section) {
        return !(tooltip instanceof GoggleTooltip filtered) || !filtered.hiddenSections.contains(section);
    }

    static void markStorageValue(List<Component> tooltip, Section section) {
        if (!(tooltip instanceof GoggleTooltip lines)) {
            return;
        }

        lines.storageValues.put(lines.size(), section);
    }

    public @Nullable Section getStorageValue(int line) {
        return storageValues.get(line);
    }

    public enum Section {
        BLOCK_NAME,
        GAS_STORAGE,
        OVERPRESSURE,
        PIPE_TELEMETRY,
        BREEZE_TIME,
        ITEM_STORAGE,
        FLUID_STORAGE,
        PRESS_HEAD,
        PROCESSING_MATERIAL
    }
}
