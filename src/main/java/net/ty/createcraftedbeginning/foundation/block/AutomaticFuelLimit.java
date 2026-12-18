package net.ty.createcraftedbeginning.foundation.block;

import net.minecraft.MethodsReturnNonnullByDefault;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AutomaticFuelLimit {
    private AutomaticFuelLimit() {
    }

    public static boolean accepts(int remaining, long after, int maximum) {
        return 4L * remaining < 3L * maximum && after <= maximum;
    }
}
