package net.ty.createcraftedbeginning.gas.visual;

import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;
import net.ty.createcraftedbeginning.api.gas.handler.GasStorageHandler;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.gas.behaviour.OverpressureBehaviour;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip.Section;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class OverpressureTooltips {
    private OverpressureTooltips() {
    }

    public static boolean addStatus(List<Component> tooltip, OverpressureBehaviour overpressure, GasStorageHandler gasHandler) {
        return GoggleTooltip.isVisible(tooltip, Section.OVERPRESSURE) && addStatus(tooltip, snapshot(overpressure, gasHandler));
    }

    public static boolean addStatus(List<Component> tooltip, @Nullable Snapshot snapshot) {
        if (!GoggleTooltip.isVisible(tooltip, Section.OVERPRESSURE) || snapshot == null) {
            return false;
        }

        tooltip.add(CommonComponents.EMPTY);
        appendStatus(tooltip, snapshot, 0);
        return true;
    }

    public static void addContainerStatus(List<Component> tooltip, OverpressureBehaviour overpressure, GasStorageHandler gasHandler) {
        if (!GoggleTooltip.isVisible(tooltip, Section.OVERPRESSURE)) {
            return;
        }

        Snapshot snapshot = snapshot(overpressure, gasHandler);
        if (snapshot == null) {
            return;
        }

        appendStatus(tooltip, snapshot, 1);
    }

    public static @Nullable Snapshot snapshot(OverpressureBehaviour overpressure, GasStorageHandler gasHandler) {
        int trackedChannels = Math.min(overpressure.getChannelCount(), gasHandler.getTanks());
        boolean overpressureActive = false;
        boolean critical = false;
        for (int channel = 0; channel < trackedChannels; channel++) {
            boolean channelOverpressure = GasPressureLimits.isOverpressure(gasHandler.getTankPressurePa(channel));
            overpressureActive |= channelOverpressure;
            critical |= channelOverpressure && overpressure.isAtFailureThreshold(channel);
        }

        float stress = overpressure.getStressFraction();
        if (!overpressureActive && stress <= 0) {
            return null;
        }

        Status status;
        if (critical) {
            status = Status.CRITICAL;
        }
        else if (overpressureActive) {
            status = Status.OVERPRESSURE;
        }
        else {
            status = Status.RECOVERING;
        }

        return new Snapshot(stress, status);
    }

    private static void appendStatus(List<Component> tooltip, Snapshot snapshot, int indent) {
        CCBLang.translate("gui.overpressure.structural_stress").style(ChatFormatting.GRAY).forGoggles(tooltip, indent);
        CCBLang.text(String.valueOf(snapshot.stressPercent()) + '%').style(snapshot.stressColor()).forGoggles(tooltip, indent + 1);
        if (snapshot.status() != Status.RECOVERING) {
            return;
        }

        CCBLang.translate("gui.overpressure.status").style(ChatFormatting.GRAY).forGoggles(tooltip, indent);
        CCBLang.translate("gui.overpressure.status.recovering").style(ChatFormatting.GREEN).forGoggles(tooltip, indent + 1);
    }

    public enum Status {
        CRITICAL,
        OVERPRESSURE,
        RECOVERING
    }

    public record Snapshot(float stress, Status status) {
        public Snapshot {
            stress = Mth.clamp(stress, 0, 1);
        }

        public int stressPercent() {
            return Mth.clamp(Math.round(stress * 100), 0, 100);
        }

        public ChatFormatting stressColor() {
            if (stress >= 1) {
                return ChatFormatting.DARK_RED;
            }

            if (stress >= 0.75F) {
                return ChatFormatting.RED;
            }

            if (stress >= 0.5F) {
                return ChatFormatting.GOLD;
            }

            if (status == Status.RECOVERING) {
                return ChatFormatting.GREEN;
            }

            return ChatFormatting.YELLOW;
        }
    }
}
