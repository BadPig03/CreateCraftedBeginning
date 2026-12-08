package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record CrystalLight(double receivedFluxLm, double qualifiedFluxLm) {
    static final CrystalLight DARK = new CrystalLight(0, 0);
}
