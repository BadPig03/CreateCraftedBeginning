package net.ty.createcraftedbeginning.api.atmosphere;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.api.gas.GasPressure;

import javax.annotation.ParametersAreNonnullByDefault;

/** Atmospheric gas and pressure in pascals. Construction clamps negative pressure to zero but imposes no upper limit. */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record AtmosphereState(Gas gas, long pressurePa) {
    public AtmosphereState {
        pressurePa = Math.max(GasPressure.VACUUM_PA, pressurePa);
    }
}
