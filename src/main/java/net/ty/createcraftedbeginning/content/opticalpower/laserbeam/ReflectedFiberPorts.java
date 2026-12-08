package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.opticalfiber.OpticalFiberBlock;
import net.ty.createcraftedbeginning.foundation.block.CCBShapes;
import net.ty.createcraftedbeginning.registry.CCBBlocks;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class ReflectedFiberPorts {
    private ReflectedFiberPorts() {
    }

    static double firstContact(BlockGetter blocks, BlockPos owner, BlockState state, Vec3 start, double distance, double nearest, Sweep sweep) {
        double x = owner.getX() - start.x;
        double y = owner.getY() - start.y;
        double z = owner.getZ() - start.z;
        for (Direction side : Iterate.directions) {
            if (!OpticalFiberBlock.isConnected(state, side)) {
                continue;
            }

            AABB port = CCBShapes.OPTICAL_FIBER_DEVICE_PORT.get(side).bounds();
            double entry = sweep.firstContact(x + port.minX, y + port.minY, z + port.minZ, x + port.maxX, y + port.maxY, z + port.maxZ, false);
            if (entry > distance || entry >= nearest) {
                continue;
            }

            BlockState neighbor = blocks.getBlockState(owner.relative(side));
            if (neighbor.isAir() || neighbor.is(CCBBlocks.OPTICAL_FIBER_BLOCK.get())) {
                continue;
            }

            nearest = entry;
        }
        return nearest;
    }

    @FunctionalInterface
    interface Sweep {
        double firstContact(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, boolean forwardOnly);
    }
}
