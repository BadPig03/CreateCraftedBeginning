package net.ty.createcraftedbeginning.api.enginehandlers;

import net.minecraft.MethodsReturnNonnullByDefault;

import javax.annotation.ParametersAreNonnullByDefault;

/**
 * The work factor is the work supplied by one gas unit (GU). Each engine level requires
 * {@value #WORK_PER_LEVEL_PER_TICK} work units per tick, so a higher factor means less gas is needed
 * to sustain the same level. The maximum level caps what this fuel can support; actual output also
 * depends on gas supply and wind charge.
 */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@FunctionalInterface
public interface AirtightEngineHandler {
    int MAX_LEVEL = 8;
    int WORK_PER_LEVEL_PER_TICK = 250;

    double getWorkFactor();

    default int getMaxLevel() {
        return MAX_LEVEL;
    }
}
