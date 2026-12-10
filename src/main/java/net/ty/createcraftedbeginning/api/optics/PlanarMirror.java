package net.ty.createcraftedbeginning.api.optics;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.api.optics.LaserOptic.Mirror;

import javax.annotation.ParametersAreNonnullByDefault;

/** Reflects from either face when the full beam cross-section fits. A partial hit or a hit on the frame stops the beam. */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record PlanarMirror(OpticSurface surface, VoxelShape frame) implements Mirror {
}
