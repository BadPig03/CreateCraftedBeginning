package net.ty.createcraftedbeginning.gas.transfer;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import org.jetbrains.annotations.ApiStatus.Internal;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public enum GasBoundaryFlow {
    FILL, DRAIN;

    public long amount(long volume, long pressure) {
        if (this == FILL) {
            return GasPressure.amount(volume, pressure);
        }

        return GasPressure.minimumAmountForPressure(volume, pressure);
    }

    public boolean canRelay(long stored, long volume, long pressure) {
        long offset = stored - amount(volume, pressure);
        if (this == FILL) {
            return offset == 0 || offset == 1;
        }

        return offset == 0 || offset == -1;
    }

    public boolean hasTail(long stored, long volume, long adjacentVolume, long pressure) {
        long expected = amount(volume, pressure);
        long adjacent = amount(adjacentVolume, pressure);
        if (this == FILL) {
            return stored < expected && adjacent > 0 && GasPressure.pressureExact(adjacent - 1, adjacentVolume) < GasPressure.pressureExact(stored + 1, volume);
        }

        return stored > expected && adjacent < Long.MAX_VALUE && GasPressure.pressureExact(stored - 1, volume) < GasPressure.pressureExact(adjacent + 1, adjacentVolume);
    }
}
