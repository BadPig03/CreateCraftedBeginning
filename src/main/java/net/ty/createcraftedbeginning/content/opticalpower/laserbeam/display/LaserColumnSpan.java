package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.createmod.catnip.net.base.ClientboundPacketPayload;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import javax.annotation.ParametersAreNonnullByDefault;

@FunctionalInterface
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
interface LaserColumnSpan {
    ClientboundPacketPayload packet(ServerLevel level, long column, BlockPos source, boolean remove);
}
