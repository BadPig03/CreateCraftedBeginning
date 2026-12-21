package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.minecraft.MethodsReturnNonnullByDefault;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
sealed interface LaserPiece permits AxialLaserPacket, FoldedLaserPacket, LensLaserPacket, MirrorLaserPacket, StraightLaserSpanPacket {
}
