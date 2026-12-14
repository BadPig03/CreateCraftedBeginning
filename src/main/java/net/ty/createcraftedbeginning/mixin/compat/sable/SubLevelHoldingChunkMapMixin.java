package net.ty.createcraftedbeginning.mixin.compat.sable;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.HoldingSubLevel;
import dev.ryanhcode.sable.sublevel.storage.holding.GlobalSavedSubLevelPointer;
import dev.ryanhcode.sable.sublevel.storage.holding.SubLevelHoldingChunk;
import dev.ryanhcode.sable.sublevel.storage.serialization.SubLevelData;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.ty.createcraftedbeginning.compat.sable.SableLoadingNetworkControl;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.sublevel.storage.holding.SubLevelHoldingChunkMap", remap = false)
public abstract class SubLevelHoldingChunkMapMixin {
    @Shadow
    @Final
    private ServerLevel level;

    @SuppressWarnings("UnstableApiUsage")
    @WrapOperation(method = {"processUnload", "moveToUnloaded", "getOrLoadHoldingChunk"}, at = @At(value = "INVOKE", target = "Ldev/ryanhcode/sable/sublevel/storage/holding/SubLevelHoldingChunk;acceptHoldingSubLevel(Ldev/ryanhcode/sable/sublevel/storage/HoldingSubLevel;)V"))
    private void ccb$processUnload$moveToUnloaded$getOrLoadHoldingChunk(SubLevelHoldingChunk chunk, HoldingSubLevel holding, Operation<Void> original) {
        original.call(chunk, holding);
        SableLoadingNetworkControl.remember(level, holding.data().uuid(), chunk.getChunkPos());
    }

    @Inject(method = "moveAndSaveSubLevel(Ldev/ryanhcode/sable/sublevel/ServerSubLevel;Ldev/ryanhcode/sable/sublevel/storage/serialization/SubLevelData;Ldev/ryanhcode/sable/sublevel/storage/holding/GlobalSavedSubLevelPointer;Lnet/minecraft/world/level/ChunkPos;)Ldev/ryanhcode/sable/sublevel/storage/holding/GlobalSavedSubLevelPointer;", at = @At("RETURN"))
    private void ccb$moveAndSaveSubLevel(@Nullable ServerSubLevel subLevel, SubLevelData data, @Nullable GlobalSavedSubLevelPointer previous, ChunkPos chunk, CallbackInfoReturnable<GlobalSavedSubLevelPointer> callback) {
        GlobalSavedSubLevelPointer pointer = callback.getReturnValue();
        if (pointer == null) {
            return;
        }

        SableLoadingNetworkControl.remember(level, data.uuid(), pointer.chunkPos());
    }
}
