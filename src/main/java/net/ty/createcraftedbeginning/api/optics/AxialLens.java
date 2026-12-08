package net.ty.createcraftedbeginning.api.optics;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.api.optics.LaserOptic.Lens;
import net.ty.createcraftedbeginning.api.optics.LaserOpticBlock.Framed;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

/** A thin lens with a two-part mount. The forward half lies on the facing side, regardless of beam direction. */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record AxialLens(ThinLens lens, Direction facing, VoxelShape forwardFrame, VoxelShape backwardFrame) implements Lens {
    @Override
    public OpticSurface surface() {
        return lens.surface();
    }

    @Override
    public VoxelShape frame() {
        return lens.frame();
    }

    @Override
    public double slopeChange(double signedWidth) {
        return lens.slopeChange(signedWidth);
    }

    public VoxelShape halfFrame(Direction side) {
        if (side == facing) {
            return forwardFrame;
        }

        return backwardFrame;
    }

    public interface Block extends Framed {
        @Override
        @Nullable AxialLens findLaserOptic(BlockGetter level, BlockPos pos, BlockState state);
    }
}
