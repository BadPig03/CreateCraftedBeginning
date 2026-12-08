package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class BeamTip {
    static final byte NONE = 0;
    static final byte IMPACT = -1;

    private BeamTip() {
    }

    static byte range(StraightLaserBeam beam) {
        if (beam.hit().terminal().reason() != Stop.RANGE) {
            return NONE;
        }

        return (byte) beam.range();
    }

    static byte at(byte range, double travel, boolean impact) {
        if (impact) {
            return IMPACT;
        }

        if (range > 0 && travel > range - 1) {
            return range;
        }

        return NONE;
    }
}
