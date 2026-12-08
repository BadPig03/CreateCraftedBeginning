package net.ty.createcraftedbeginning.api.gas;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.util.Mth;
import net.ty.createcraftedbeginning.foundation.BoundedMath;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Locale;

/**
 * Converts between gas amount (GU), volume (L) and pressure (Pa). For a positive volume, pressure is
 * the amount divided by the volume, times the reference pressure ({@value #REFERENCE_PRESSURE_PA} Pa per in-game atmosphere).
 */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasPressure {
    public static final long REFERENCE_PRESSURE_PA = 100000;
    public static final long VACUUM_PA = 0;

    private static final long PA_PER_KPA = 1000;
    private static final long PA_PER_MPA = 1000000;
    private static final long PA_PER_GPA = 1000000000;

    private GasPressure() {
    }

    public static String format(long pressurePa) {
        if (pressurePa < PA_PER_KPA) {
            return pressurePa + " Pa";
        }

        if (pressurePa < PA_PER_MPA) {
            return String.format(Locale.ROOT, "%.2f kPa", pressurePa / (double) PA_PER_KPA);
        }

        if (pressurePa < PA_PER_GPA) {
            return String.format(Locale.ROOT, "%.2f MPa", pressurePa / (double) PA_PER_MPA);
        }

        return String.format(Locale.ROOT, "%.2f GPa", pressurePa / (double) PA_PER_GPA);
    }

    public static String formatAtm(long pressurePa) {
        return String.format(Locale.ROOT, "%.2f atm", atmospheres(pressurePa));
    }

    public static long pressure(long gasAmount, long volumeLiters) {
        if (gasAmount <= 0) {
            return VACUUM_PA;
        }

        if (volumeLiters <= 0) {
            return Long.MAX_VALUE;
        }

        return BoundedMath.saturatedMultiplyDivideNonNegative(gasAmount, REFERENCE_PRESSURE_PA, volumeLiters);
    }

    public static double pressureExact(long gasAmount, long volumeLiters) {
        if (gasAmount <= 0) {
            return VACUUM_PA;
        }

        if (volumeLiters <= 0) {
            return Double.POSITIVE_INFINITY;
        }

        return (double) gasAmount * REFERENCE_PRESSURE_PA / volumeLiters;
    }

    /**
     * Returns whole GU at the given volume and pressure, rounded down. For the amount needed to reach
     * a pressure threshold, use {@link #minimumAmountForPressure(long, long)} instead.
     */
    public static long amount(long volumeLiters, long pressurePa) {
        if (volumeLiters <= 0 || pressurePa <= 0) {
            return 0;
        }

        return BoundedMath.saturatedMultiplyDivideNonNegative(volumeLiters, pressurePa, REFERENCE_PRESSURE_PA);
    }

    public static double amount(long volumeLiters, double pressurePa) {
        if (pressurePa <= 0 || Double.isNaN(pressurePa)) {
            return 0;
        }

        double gasAmount = pressurePa * Math.max(0, volumeLiters) / REFERENCE_PRESSURE_PA;
        if (!Double.isFinite(gasAmount)) {
            return Double.POSITIVE_INFINITY;
        }

        return gasAmount;
    }

    /**
     * Rounds up to the whole GU required to reach the given pressure. For example, at 1 L and 50,000 Pa,
     * {@link #amount(long, long)} returns 0 GU, but reaching that pressure requires 1 GU.
     */
    public static long minimumAmountForPressure(long volumeLiters, long pressurePa) {
        if (volumeLiters <= 0 || pressurePa <= VACUUM_PA) {
            return 0;
        }

        return BoundedMath.saturatedMultiplyDivideCeilNonNegative(volumeLiters, pressurePa, REFERENCE_PRESSURE_PA);
    }

    /** Returns the GU available to drain after reserving enough gas to maintain the minimum pressure. */
    public static long amountAbovePressureFloor(long storedAmount, long volumeLiters, long minimumPressurePa) {
        if (storedAmount <= 0) {
            return 0;
        }

        long reservedAmount = minimumAmountForPressure(volumeLiters, minimumPressurePa);
        if (storedAmount <= reservedAmount) {
            return 0;
        }

        return storedAmount - reservedAmount;
    }

    public static double atmospheres(long pressurePa) {
        if (pressurePa <= 0) {
            return 0;
        }

        return (double) pressurePa / REFERENCE_PRESSURE_PA;
    }

    public static long pascals(double atmospheres) {
        if (atmospheres <= 0) {
            return VACUUM_PA;
        }

        if (!Double.isFinite(atmospheres) || atmospheres >= (double) Long.MAX_VALUE / REFERENCE_PRESSURE_PA) {
            return Long.MAX_VALUE;
        }

        return Math.max(0, Math.round(atmospheres * REFERENCE_PRESSURE_PA));
    }

    public static long floor(double pressurePa) {
        if (Double.isNaN(pressurePa) || pressurePa <= VACUUM_PA) {
            return VACUUM_PA;
        }

        if (pressurePa >= Long.MAX_VALUE) {
            return Long.MAX_VALUE;
        }

        return Mth.lfloor(pressurePa);
    }

    public static long ceil(double pressurePa) {
        if (pressurePa <= VACUUM_PA) {
            return VACUUM_PA;
        }

        if (Double.isNaN(pressurePa) || pressurePa >= Long.MAX_VALUE) {
            return Long.MAX_VALUE;
        }

        return (long) Math.ceil(pressurePa);
    }

    public static long round(double pressurePa) {
        if (Double.isNaN(pressurePa) || pressurePa <= VACUUM_PA) {
            return VACUUM_PA;
        }

        if (pressurePa >= Long.MAX_VALUE) {
            return Long.MAX_VALUE;
        }

        return Math.round(pressurePa);
    }
}
