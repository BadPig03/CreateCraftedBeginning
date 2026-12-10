package net.ty.createcraftedbeginning.api.optics;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.api.optics.LaserOptic.Lens;

import javax.annotation.ParametersAreNonnullByDefault;

/**
 * Changes the beam's width slope without changing its direction. The full beam cross-section must fit through
 * the aperture. Both converging and diverging lenses take a positive focal length of at least one block.
 */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class ThinLens implements Lens {
    private final OpticSurface surface;
    private final VoxelShape frame;
    private final int signedFocalLength;

    private ThinLens(OpticSurface surface, VoxelShape frame, int focalLength, boolean converging) {
        if (focalLength < 1) {
            throw new IllegalArgumentException("Expected a positive focal length in blocks, got " + focalLength + '.');
        }

        this.surface = surface;
        this.frame = frame;
        signedFocalLength = converging ? -focalLength : focalLength;
    }

    public static ThinLens converging(OpticSurface surface, VoxelShape frame, int focalLength) {
        return new ThinLens(surface, frame, focalLength, true);
    }

    public static ThinLens diverging(OpticSurface surface, VoxelShape frame, int focalLength) {
        return new ThinLens(surface, frame, focalLength, false);
    }

    @Override
    public OpticSurface surface() {
        return surface;
    }

    @Override
    public VoxelShape frame() {
        return frame;
    }

    @Override
    public double slopeChange(double signedWidth) {
        return signedWidth / signedFocalLength;
    }
}
