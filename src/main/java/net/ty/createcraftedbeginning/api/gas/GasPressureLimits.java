package net.ty.createcraftedbeginning.api.gas;

import net.minecraft.MethodsReturnNonnullByDefault;

import javax.annotation.ParametersAreNonnullByDefault;

/**
 * The rated pressure ({@value #SAFE_PRESSURE_ATM} atm) is the upper limit for normal operation.
 * The hard limit ({@value #HARD_PRESSURE_ATM} atm) caps storage and transport pressure without adding a recipe pressure tier.
 */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasPressureLimits {
    public static final int SAFE_PRESSURE_ATM = 16;
    public static final int HARD_PRESSURE_ATM = 24;

    public static final long SAFE_PRESSURE_PA = SAFE_PRESSURE_ATM * GasPressure.REFERENCE_PRESSURE_PA;
    public static final long HARD_PRESSURE_PA = HARD_PRESSURE_ATM * GasPressure.REFERENCE_PRESSURE_PA;

    private GasPressureLimits() {
    }

    public static long clampToHardLimit(long pressurePa) {
        return Math.clamp(pressurePa, GasPressure.VACUUM_PA, HARD_PRESSURE_PA);
    }

    public static double clampToHardLimit(double pressurePa) {
        if (Double.isNaN(pressurePa) || pressurePa <= GasPressure.VACUUM_PA) {
            return GasPressure.VACUUM_PA;
        }

        return Math.min(HARD_PRESSURE_PA, pressurePa);
    }

    public static boolean isOverpressure(long pressurePa) {
        return pressurePa > SAFE_PRESSURE_PA;
    }
}
