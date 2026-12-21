package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.minecraft.MethodsReturnNonnullByDefault;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class BeamBrightness {
    static final short FULL = 256;

    private BeamBrightness() {
    }

    static short of(double fluxLm) {
        double gain = Math.sqrt(fluxLm <= 1 ? fluxLm : 1 + (fluxLm - 1) / 15);
        return (short) Math.min(Short.MAX_VALUE, Math.round(gain * FULL));
    }

    static short standard(short brightness) {
        return (short) Math.min(brightness, FULL);
    }
}
