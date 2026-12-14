package net.ty.createcraftedbeginning.content.airtights.gasexchangechamber;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.nbt.CompoundTag;
import net.ty.createcraftedbeginning.foundation.NbtValues;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasExchangeChamberVisualState {
    private static final String COMPOUND_KEY_CLOUD = "Cloud";
    private static final String COMPOUND_KEY_CLOUD_COLOR = "CloudColor";
    private static final String COMPOUND_KEY_INWARD = "CloudInward";

    private int cloudColor = 0xFFFFFFFF;
    private boolean sendCloud;
    private boolean inward;

    void queueCloud(int color, boolean inward) {
        this.inward = inward;
        cloudColor = color;
        sendCloud = true;
    }

    void writeCloud(CompoundTag compoundTag, boolean clientPacket) {
        if (!sendCloud || !clientPacket) {
            return;
        }

        compoundTag.putBoolean(COMPOUND_KEY_CLOUD, true);
        compoundTag.putInt(COMPOUND_KEY_CLOUD_COLOR, cloudColor);
        if (inward) {
            compoundTag.putBoolean(COMPOUND_KEY_INWARD, true);
        }
        sendCloud = false;
    }

    void readCloud(CompoundTag compoundTag, boolean clientPacket, GasExchangeChamberDisplay display) {
        if (!clientPacket || !compoundTag.contains(COMPOUND_KEY_CLOUD)) {
            return;
        }

        int color = NbtValues.getIntOrDefault(compoundTag, COMPOUND_KEY_CLOUD_COLOR, 0xFFFFFFFF);
        display.spawnCloud(color, compoundTag.getBoolean(COMPOUND_KEY_INWARD));
    }
}
