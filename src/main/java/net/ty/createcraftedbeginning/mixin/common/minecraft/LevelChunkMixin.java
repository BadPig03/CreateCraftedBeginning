package net.ty.createcraftedbeginning.mixin.common.minecraft;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.ty.createcraftedbeginning.content.airtights.schematic.SchematicBlockWrite;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserRuntime;
import net.ty.createcraftedbeginning.foundation.block.WrenchRemoval;
import net.ty.createcraftedbeginning.gas.network.segment.SegmentGasNetworkRuntime;
import org.jetbrains.annotations.Nullable;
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

    @ModifyExpressionValue(method = "setBlockState", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/LevelChunkSection;setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState ccb$recordSchematicWrite(BlockState previous, BlockPos pos, BlockState state, boolean moving) {
        SchematicBlockWrite.onStateWritten(getLevel(), pos, previous, state);
        return previous;
    }

    @ModifyExpressionValue(method = {"setBlockState", "createBlockEntity"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/EntityBlock;newBlockEntity(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/level/block/entity/BlockEntity;"))
    private @Nullable BlockEntity ccb$recordSchematicEntity(@Nullable BlockEntity entity) {
        if (entity != null) {
            SchematicBlockWrite.onEntityCreated(getLevel(), entity);
        }
        return entity;
    }

    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void ccb$setBlockState(BlockPos pos, BlockState state, boolean moving, CallbackInfoReturnable<BlockState> callback) {
        BlockState previous = callback.getReturnValue();
        if (previous == null || !(getLevel() instanceof ServerLevel level)) {
            return;
        }

        StraightLaserRuntime.bodyBlockChanged(level, pos);
        WrenchRemoval removal = WrenchRemoval.capturingAt(level, pos);
        if (removal != null) {
            BlockPos removedPos = pos.immutable();
            removal.blockChanged(state, () -> SegmentGasNetworkRuntime.blockChanged(level, removedPos, previous, state));
            return;
        }

        SegmentGasNetworkRuntime.blockChanged(level, pos, previous, state);
    }
}
