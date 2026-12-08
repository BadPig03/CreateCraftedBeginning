package net.ty.createcraftedbeginning.content.opticalpower.laseremitter;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.nbt.CompoundTag;
import net.ty.createcraftedbeginning.foundation.NbtValues;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class LaserEmitterSerialization {
    private static final String COMPOUND_KEY_OPTICAL_FLUX_LM = "OpticalFluxLm";

    private LaserEmitterSerialization() {
    }

    static void writeClientFlux(CompoundTag tag, double fluxLm) {
        tag.putDouble(COMPOUND_KEY_OPTICAL_FLUX_LM, fluxLm);
    }

    static boolean tryReadClient(CompoundTag tag, LaserEmitterController controller) {
        double fluxLm = 0;
        if (tag.contains(COMPOUND_KEY_OPTICAL_FLUX_LM)) {
            fluxLm = NbtValues.getDoubleOrDefault(tag, COMPOUND_KEY_OPTICAL_FLUX_LM, Double.NaN);
        }
        if (!Double.isFinite(fluxLm)) {
            return false;
        }

        String rangeKey = LaserEmitterRangeBehaviour.COMPOUND_KEY_LASER_RANGE;
        if (tag.contains(rangeKey) && !Double.isFinite(NbtValues.getDoubleOrDefault(tag, rangeKey, Double.NaN))) {
            return false;
        }

        controller.restoreAllocation(fluxLm);
        return true;
    }
}
