package net.ty.createcraftedbeginning.mixin.common.minecraft;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.ty.createcraftedbeginning.foundation.block.WrenchRemoval;
import net.ty.createcraftedbeginning.gas.network.segment.SegmentGasNetworkRuntime;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(LevelChunk.class)
abstract class LevelChunkMixin {
    @Shadow
    public abstract Level getLevel();

    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void ccb$setBlockState(BlockPos pos, BlockState state, boolean moving, CallbackInfoReturnable<BlockState> callback) {
        BlockState previous = callback.getReturnValue();
        if (previous == null || !(getLevel() instanceof ServerLevel level)) {
            return;
        }

        WrenchRemoval removal = WrenchRemoval.capturingAt(level, pos);
        if (removal != null) {
            BlockPos removedPos = pos.immutable();
            removal.blockChanged(state, () -> SegmentGasNetworkRuntime.blockChanged(level, removedPos, previous, state));
            return;
        }

        SegmentGasNetworkRuntime.blockChanged(level, pos, previous, state);
    }
}
