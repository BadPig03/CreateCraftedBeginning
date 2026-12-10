package net.ty.createcraftedbeginning.api.optics;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.api.optics.LaserOptic.Lens;
import net.ty.createcraftedbeginning.api.optics.LaserOptic.Mirror;

import javax.annotation.ParametersAreNonnullByDefault;

/** An optical element described in block-local coordinates. */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public sealed interface LaserOptic permits Mirror, Lens {
    OpticSurface surface();

    /** Block-fixed opaque mount, excluding the glass and any geometry that rotates with it. Use an empty shape for no fixed mount. */
    VoxelShape frame();

    sealed interface Mirror extends LaserOptic permits PlanarMirror, MirrorPlate {
    }

    sealed interface Lens extends LaserOptic permits ThinLens, AxialLens {
        /** Returns the increment to the incoming width slope, using the signed beam width at the lens surface. */
        double slopeChange(double signedWidth);
    }
}
