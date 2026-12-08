package net.ty.createcraftedbeginning.api.optics;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserSectionChanges;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@FunctionalInterface
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public interface LaserOpticBlock {
    static void opticsChanged(ServerLevel level, BlockPos pos) {
        StraightLaserSectionChanges.opticsChanged(level, pos);
    }

    @Nullable LaserOptic findLaserOptic(BlockGetter level, BlockPos pos, BlockState state);

    interface Framed extends LaserOpticBlock {
        LaserOptic mountedOptic(BlockState state, @Nullable CompoundTag tag);
    }
}
