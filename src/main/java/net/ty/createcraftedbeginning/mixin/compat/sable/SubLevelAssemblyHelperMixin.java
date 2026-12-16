package net.ty.createcraftedbeginning.mixin.compat.sable;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper.AssemblyTransform;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.ty.createcraftedbeginning.compat.sable.MultiblockAssemblyCompat;
import net.ty.createcraftedbeginning.compat.sable.OpticalFiberAssemblyCompat;
import net.ty.createcraftedbeginning.compat.sable.SableLoadingNetwork;
import net.ty.createcraftedbeginning.compat.sable.SableLoadingNetwork.Move;
import net.ty.createcraftedbeginning.content.airtights.airtightfractionationtower.AirtightFractionationTowerBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airvents.AirVentBlockEntity;
import net.ty.createcraftedbeginning.content.opticalpower.amethystmirror.AmethystMirrorSerialization;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.api.SubLevelAssemblyHelper", remap = false)
public abstract class SubLevelAssemblyHelperMixin {
    private static final String COMPOUND_KEY_ID = "id";

    @WrapMethod(method = "moveBlocks")
    private static void ccb$moveBlocks$network(ServerLevel level, AssemblyTransform transform, Iterable<BlockPos> positions, Operation<Void> original) {
        List<Move> moves = SableLoadingNetwork.prepareMove(level, transform, positions);
        ServerLevel destination = transform.getLevel();
        boolean capturing = destination.captureBlockSnapshots;
        int firstSnapshot = destination.capturedBlockSnapshots.size();
        try {
            original.call(level, transform, positions);
        }
        finally {
            destination.captureBlockSnapshots = capturing;
            int end = destination.capturedBlockSnapshots.size();
            if (!capturing && end > firstSnapshot) {
                destination.capturedBlockSnapshots.subList(firstSnapshot, end).clear();
            }
            SableLoadingNetwork.finishMove(level, destination, moves);
        }
    }

    @Inject(method = "moveBlocks", at = @At("HEAD"), require = 1)
    private static void ccb$moveBlocks$splitPartialTanks(ServerLevel level, AssemblyTransform transform, Iterable<BlockPos> positions, CallbackInfo callback) {
        MultiblockAssemblyCompat.splitPartiallyMovedTanks(level, positions);
    }

    @Inject(method = "moveBlocks", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/BlockEntity;loadWithComponents(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/core/HolderLookup$Provider;)V"), require = 1)
    private static void ccb$moveBlocks$loadWithComponents(ServerLevel level, AssemblyTransform transform, Iterable<BlockPos> positions, CallbackInfo callback, @Local CompoundTag compoundTag) {
        String type = compoundTag.getString(COMPOUND_KEY_ID);
        if (CCBBlockEntities.AMETHYST_MIRROR.getId().toString().equals(type)) {
            AmethystMirrorSerialization.transformMirrorNbt(compoundTag, transform::apply);
            return;
        }

        if (CCBBlockEntities.AIRTIGHT_FRACTIONATION_TOWER.getId().toString().equals(type)) {
            AirtightFractionationTowerBlockEntity.transformStructureNbt(compoundTag, transform::apply);
            return;
        }

        if (!CCBBlockEntities.AIR_VENT.getId().toString().equals(type)) {
            return;
        }

        AirVentBlockEntity.transformLouverNbt(compoundTag, transform::apply);
    }

    @Inject(method = "moveBlocks", at = @At("TAIL"), require = 1)
    private static void ccb$moveBlocks$tail(ServerLevel level, AssemblyTransform transform, Iterable<BlockPos> positions, CallbackInfo callback) {
        OpticalFiberAssemblyCompat.refreshAfterMove(level, transform.getLevel(), positions, transform::apply);
    }
}
