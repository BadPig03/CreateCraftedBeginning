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

    public long amount(long volume, double pressure) {
        long wholePa = (long) pressure;
        if (pressure != wholePa) {
            if (this == FILL) {
                return GasPressureTransferMath.maximumAmountAtOrBelowPressure(volume, pressure);
            }

            return GasPressureTransferMath.minimumAmountAtOrAbovePressure(volume, pressure);
        }

        if (this == FILL) {
            return GasPressure.amount(volume, wholePa);
        }

        return GasPressure.minimumAmountForPressure(volume, wholePa);
    }

    public boolean canRelay(long stored, long volume, double pressure) {
        long offset = stored - amount(volume, pressure);
        if (this == FILL) {
            return offset == 0 || offset == 1;
        }

        return offset == 0 || offset == -1;
    }

    public boolean hasTail(long stored, long volume, long adjacentStored, long adjacentVolume, double pressure, long pressureRisePa) {
        long expected = amount(volume, pressure);
        long adjacent = pressureRisePa > 0 ? adjacentStored : amount(adjacentVolume, pressure);
        if (this == FILL) {
            return stored < expected && adjacent > 0 && GasPressureTransferMath.pressureWithOffset(adjacent - 1, adjacentVolume, pressureRisePa) < GasPressure.pressureExact(stored + 1, volume);
        }

        return stored > expected && adjacent < Long.MAX_VALUE && GasPressureTransferMath.pressureWithOffset(stored - 1, volume, pressureRisePa) < GasPressure.pressureExact(adjacent + 1, adjacentVolume);
    }
}
