package net.ty.createcraftedbeginning.gas.visual;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;
import net.ty.createcraftedbeginning.api.gas.handler.GasStorageHandler;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public enum GasStorageReadout {
    AMOUNT_ONLY(false, false),
    PRESSURE_ONLY(false, true),
    FULL(true, true);

    private final boolean capacity;
    private final boolean pressure;

    GasStorageReadout(boolean capacity, boolean pressure) {
        this.capacity = capacity;
        this.pressure = pressure;
    }

    public static long ratedCapacity(GasStorageHandler handler, int tank) {
        long ratedAmount = GasPressure.amount(handler.getTankVolume(tank), GasPressureLimits.SAFE_PRESSURE_PA);
        return Math.min(handler.getTankMaxAmount(tank), ratedAmount);
    }

    public static boolean exceedsRatedCapacity(long amount, long ratedCapacity) {
        return ratedCapacity > 0 && amount > ratedCapacity;
    }

    public boolean capacity() {
        return capacity;
    }

    public boolean pressure() {
        return pressure;
    }
}
