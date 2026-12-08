package net.ty.createcraftedbeginning.api.optics;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.ParametersAreNonnullByDefault;

/** Reflects a beam that fits on the surface; its frame stops light. */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record PlanarMirror(OpticSurface surface, VoxelShape frame) implements LaserOptic.Mirror {
}
