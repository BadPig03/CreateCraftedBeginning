package net.ty.createcraftedbeginning.api.canister;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.foundation.BoundedMath;

import javax.annotation.ParametersAreNonnullByDefault;
import java.math.BigDecimal;
import java.math.RoundingMode;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasConsumptionMath {
    private static final double INTEGER_TOLERANCE = 1.0E-9;
    private static final long MAX_SAFE_GAS_COST = 92233720368547757L;
    private static final int DISPLAY_SCALE = 2;

    private GasConsumptionMath() {
    }

    /**
     * Rounds the base cost times the decimal value of the multiplier up to whole GU.
     * Zero is a valid cost. Returns {@code -1} for invalid inputs or a cost above the supported limit.
     */
    public static long roundUp(int baseAmount, float multiplier) {
        if (baseAmount < 0 || !isNonNegativeFinite(multiplier)) {
            return -1;
        }

        if (baseAmount == 0 || multiplier == 0) {
            return 0;
        }

        if (multiplier == 1) {
            return baseAmount;
        }

        BigDecimal charge = BigDecimal.valueOf(baseAmount).multiply(new BigDecimal(Float.toString(multiplier))).setScale(0, RoundingMode.CEILING);
        if (charge.compareTo(BigDecimal.valueOf(MAX_SAFE_GAS_COST)) > 0) {
            return -1;
        }

        return charge.longValueExact();
    }

    /**
     * Rounds a non-negative cost up to whole GU, treating values within floating-point tolerance of a positive
     * integer as that integer. Zero is a valid cost; negative, non-finite or excessive costs return {@code -1}.
     */
    public static long roundUp(double rawAmount) {
        if (!isNonNegativeFinite(rawAmount)) {
            return -1;
        }

        if (rawAmount == 0) {
            return 0;
        }

        double nearestInteger = Math.rint(rawAmount);
        double tolerance = INTEGER_TOLERANCE * Math.max(1, Math.abs(rawAmount));
        if (nearestInteger >= 1 && Math.abs(rawAmount - nearestInteger) <= tolerance) {
            rawAmount = nearestInteger;
        }
        if (rawAmount > MAX_SAFE_GAS_COST) {
            return -1;
        }

        return (long) Math.ceil(rawAmount);
    }

    /** Returns {@link #roundUp(double)} as an int, preserving {@code -1} and capping valid costs at {@link Integer#MAX_VALUE}. */
    @SuppressWarnings("unused")
    public static int roundUpToInt(double rawAmount) {
        long rounded = roundUp(rawAmount);
        if (rounded < 0) {
            return -1;
        }

        return BoundedMath.clampToNonNegativeInt(rounded);
    }

    public static boolean isFinite(float value) {
        return Float.isFinite(value);
    }

    public static boolean isFinite(double value) {
        return Double.isFinite(value);
    }

    public static boolean isNonNegativeFinite(double value) {
        return isFinite(value) && value >= 0;
    }

    public static boolean isNonNegative(int value) {
        return value >= 0;
    }

    public static String format(double value) {
        if (!isFinite(value)) {
            return Double.toString(value);
        }

        return BigDecimal.valueOf(value).setScale(DISPLAY_SCALE, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    public static String formatPercent(double multiplier) {
        return format(multiplier * 100);
    }
}
