package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamBoundary.Path;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record BeamTip(Path path, byte rangeTip) {
    static final byte NONE = 0;
    static final byte IMPACT = -1;

    static BeamTip of(StraightLaserBeam beam) {
        Stop stop = beam.hit().terminal().reason();
        byte range = (byte) beam.range();
        Path path = new Path(range, stop == Stop.BLOCK || stop == Stop.MOVING_BLOCK);
        return new BeamTip(path, stop == Stop.RANGE ? range : NONE);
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
