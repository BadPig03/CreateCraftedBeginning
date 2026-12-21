package net.ty.createcraftedbeginning.compat.kubejs;

import dev.latvian.mods.rhino.Wrapper;
import net.minecraft.MethodsReturnNonnullByDefault;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.math.BigDecimal;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class KubeJSIntegers {
    public static final long MAX_SAFE_INTEGER = 9007199254740991L;

    private KubeJSIntegers() {
    }

    public static long requireInRange(@Nullable Object from, String parameter, long minimum, long maximum) {
        Object value = Wrapper.unwrapped(from);
        if (!(value instanceof Number number)) {
            throw invalidInteger(value, parameter, minimum, maximum, null);
        }

        long integer;
        if (number instanceof Double || number instanceof Float) {
            double numeric = number.doubleValue();
            if (!(numeric >= Long.MIN_VALUE && numeric < 0x1.0P63 && numeric % 1.0 == 0.0)) {
                throw invalidInteger(value, parameter, minimum, maximum, null);
            }

            integer = (long) numeric;
        }
        else if (number instanceof Long || number instanceof Integer || number instanceof Short || number instanceof Byte) {
            integer = number.longValue();
        }
        else {
            try {
                integer = new BigDecimal(number.toString()).longValueExact();
            }
            catch (ArithmeticException | NumberFormatException exception) {
                throw invalidInteger(value, parameter, minimum, maximum, exception);
            }
        }

        if (integer < minimum || integer > maximum) {
            throw invalidInteger(value, parameter, minimum, maximum, null);
        }

        return integer;
    }

    private static IllegalArgumentException invalidInteger(@Nullable Object value, String parameter, long minimum, long maximum, @Nullable RuntimeException cause) {
        Object argument = value instanceof CharSequence ? "'" + value + '\'' : value;
        return new IllegalArgumentException(parameter + " must be an integer in [" + minimum + ", " + maximum + "]; got " + argument + '.', cause);
    }
}
