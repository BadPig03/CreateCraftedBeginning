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
    /**
     * Invalidates affected beams when the optic changes without a block state change, including when it
     * becomes active or inactive. Call on the server thread at the position of the block that owns the optic.
     */
    static void opticsChanged(ServerLevel level, BlockPos pos) {
        StraightLaserSectionChanges.opticsChanged(level, pos);
    }

    /**
     * Returns the active optic, or {@code null} if none is active. Returning {@code null} does not make the block transparent.
     * Read any block entity from the supplied view: on a contraption, the view and position refer to the captured
     * structure rather than the surrounding world. Do not retain the view or position.
     */
    @Nullable LaserOptic findLaserOptic(BlockGetter level, BlockPos pos, BlockState state);

    interface Framed extends LaserOpticBlock {
        /** Builds the mounted optic from the captured block state and block entity data. The tag may be absent. */
        LaserOptic mountedOptic(BlockState state, @Nullable CompoundTag tag);
    }
}
