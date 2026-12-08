package net.ty.createcraftedbeginning.api.optics;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.ParametersAreNonnullByDefault;

/** An optical element described in block-local coordinates. */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public sealed interface LaserOptic permits LaserOptic.Mirror, LaserOptic.Lens {
    OpticSurface surface();

    /** Block-fixed opaque mount, excluding the glass and any co-rotating plate geometry. */
    VoxelShape frame();

    sealed interface Mirror extends LaserOptic permits PlanarMirror, MirrorPlate {
    }

    sealed interface Lens extends LaserOptic permits ThinLens, AxialLens {
        double slopeChange(double signedWidth);
    }
}
