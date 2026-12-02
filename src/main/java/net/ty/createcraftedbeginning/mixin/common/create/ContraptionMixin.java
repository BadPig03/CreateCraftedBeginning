package net.ty.createcraftedbeginning.mixin.common.create;

import com.google.common.collect.Multimap;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.MountedStorageManager;
import com.simibubi.create.content.contraptions.StructureTransform;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.ty.createcraftedbeginning.content.airtights.airtighttank.AirtightTankContraption;
import net.ty.createcraftedbeginning.content.crates.CrateBlock;
import net.ty.createcraftedbeginning.content.crates.CrateDrops;
import net.ty.createcraftedbeginning.content.crates.FilteredCrateMountedItemStorage;
import net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork.LoadingNetworkContraptions;
import net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork.LoadingNetworkSavedData.Node;
import net.ty.createcraftedbeginning.gas.mounted.MountedGasStorage;
import net.ty.createcraftedbeginning.gas.mounted.MountedGasStorageAccess;
import net.ty.createcraftedbeginning.gas.mounted.MountedGasStorageState;
import net.ty.createcraftedbeginning.gas.network.segment.SegmentGasNetworkRuntime;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(Contraption.class)
public abstract class ContraptionMixin {
    @Shadow
    protected MountedStorageManager storage;

    @Shadow
    protected Map<BlockPos, StructureBlockInfo> blocks;
    @Shadow
    protected Map<BlockPos, CompoundTag> updateTags;
    @Shadow
    protected Multimap<BlockPos, StructureBlockInfo> capturedMultiblocks;

    @Shadow
    protected abstract @Nullable CompoundTag getBlockEntityNBT(Level world, BlockPos pos);

    @Shadow
    protected abstract void captureMultiblock(BlockPos localPos, StructureBlockInfo info, BlockEntity entity);

    @Inject(method = "readNBT", at = @At("RETURN"))
    private void ccb$readNBT(Level world, CompoundTag nbt, boolean spawnData, CallbackInfo callback) {
        FilteredCrateMountedItemStorage.bindLevel(storage, world);
    }

    @SuppressWarnings("MethodMayBeStatic")
    @Inject(method = "getBlockEntityNBT", at = @At("RETURN"), remap = false)
    private void ccb$getBlockEntityNBT$clearPortReceipt(Level world, BlockPos pos, CallbackInfoReturnable<CompoundTag> callback) {
        CompoundTag capturedData = callback.getReturnValue();
        if (!(world instanceof ServerLevel level) || capturedData == null) {
            return;
        }

        SegmentGasNetworkRuntime.clearCapturedPortReceipt(level, pos, capturedData);
    }

    @Inject(method = "removeBlocksFromWorld", at = @At("HEAD"))
    @SuppressWarnings("DataFlowIssue")
    private void ccb$removeBlocksFromWorld(Level world, BlockPos offset, CallbackInfo callback) {
        if (!(world instanceof ServerLevel level)) {
            return;
        }

        Contraption contraption = (Contraption) (Object) this;
        BlockPos origin = contraption.anchor.offset(offset);
        Map<BlockPos, MountedGasStorage> replacements = AirtightTankContraption.splitPartialCaptures(level, origin, capturedMultiblocks, (localPos, tank) -> {
            StructureBlockInfo info = new StructureBlockInfo(localPos, level.getBlockState(tank.getBlockPos()), getBlockEntityNBT(level, tank.getBlockPos()));
            blocks.put(localPos, info);
            updateTags.put(localPos, tank.getUpdateTag(level.registryAccess()));
            captureMultiblock(localPos, info, tank);
        });
        ((MountedGasStorageAccess) storage).ccb$getGasStorageState().replaceCaptured(replacements);
        LoadingNetworkContraptions.assemble(level, contraption, offset);
    }

    @WrapMethod(method = "addBlocksToWorld")
    @SuppressWarnings("DataFlowIssue")
    private void ccb$addBlocksToWorld$placement(Level world, StructureTransform transform, Operation<Void> original) {
        if (!(world instanceof ServerLevel level)) {
            original.call(world, transform);
            return;
        }

        Map<GlobalPos, Node> placements = LoadingNetworkContraptions.preparePlacement(level, (Contraption) (Object) this, transform);
        MountedGasStorageState gasState = ((MountedGasStorageAccess) storage).ccb$getGasStorageState();
        Map<BlockPos, BlockPos> previousSources = gasState.setLandingSources(Map.of());
        try {
            original.call(world, transform);
        }
        finally {
            gasState.setLandingSources(previousSources);
            LoadingNetworkContraptions.finishPlacement(level, placements);
        }
    }

    @WrapOperation(method = "addBlocksToWorld", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;)V"))
    private void ccb$addBlocksToWorld$blockedCrate(BlockState state, LevelAccessor world, BlockPos pos, @Nullable BlockEntity blockEntity, Operation<Void> original, @Local StructureBlockInfo info) {
        if (state.getBlock() instanceof CrateBlock<?> && world instanceof ServerLevel level && CrateDrops.dropMounted(storage, info.pos(), state, level, pos)) {
            return;
        }

        original.call(state, world, pos, blockEntity);
    }

    @Inject(method = "translateMultiblockControllers", at = @At("RETURN"))
    private void ccb$translateMultiblockControllers(StructureTransform transform, CallbackInfo callback) {
        ((MountedGasStorageAccess) storage).ccb$getGasStorageState().setLandingSources(AirtightTankContraption.landingSources(transform, capturedMultiblocks, blocks));
    }
}
