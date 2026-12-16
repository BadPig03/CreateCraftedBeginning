package net.ty.createcraftedbeginning.mixin.compat.sable;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.physics.chunk.VoxelNeighborhoodState;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.util.LevelAccelerator;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.ty.createcraftedbeginning.compat.sable.AmethystMirrorCollisionWorld;
import net.ty.createcraftedbeginning.compat.sable.AmethystMirrorRapierAccess;
import net.ty.createcraftedbeginning.compat.sable.LoadedVoxelView;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.physics.impl.rapier.RapierPhysicsPipeline", remap = false)
public abstract class RapierPhysicsPipelineMixin implements PhysicsPipeline {
    @Shadow
    @Final
    private ServerLevel level;
    @Unique
    private @Nullable AmethystMirrorCollisionWorld ccb$mirrors;
    @Unique
    private LoadedVoxelView ccb$loadedVoxels;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void ccb$init(ServerLevel level, CallbackInfo callback) {
        ccb$mirrors = new AmethystMirrorCollisionWorld(level);
        ccb$loadedVoxels = new LoadedVoxelView(level);
    }

    @ModifyExpressionValue(method = "handleBlockChange", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/Direction;values()[Lnet/minecraft/core/Direction;"))
    private Direction[] ccb$handleBlockChange$loadedNeighbors(Direction[] directions, @Local(ordinal = 0) BlockPos pos) {
        if (!LoadedVoxelView.atBorder(pos)) {
            return directions;
        }

        int count = 0;
        for (Direction direction : directions) {
            if (direction.getAxis().isHorizontal() && !level.isLoaded(pos.relative(direction))) {
                continue;
            }

            directions[count++] = direction;
        }

        return count == directions.length ? directions : Arrays.copyOf(directions, count);
    }

    @WrapOperation(method = "handleBlockChange", at = @At(value = "INVOKE", target = "Ldev/ryanhcode/sable/physics/chunk/VoxelNeighborhoodState;getState(Ldev/ryanhcode/sable/util/LevelAccelerator;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/chunk/LevelChunk;)Ldev/ryanhcode/sable/physics/chunk/VoxelNeighborhoodState;"))
    private VoxelNeighborhoodState ccb$handleBlockChange$neighborhood(LevelAccelerator accelerator, BlockPos pos, @Nullable LevelChunk chunk, Operation<VoxelNeighborhoodState> original) {
        return original.call(LoadedVoxelView.atBorder(pos) ? ccb$loadedVoxels : accelerator, pos, chunk);
    }

    @Inject(method = "prePhysicsTicks", at = @At("HEAD"))
    private void ccb$prePhysicsTicks(CallbackInfo callback) {
        AmethystMirrorCollisionWorld mirrors = ccb$mirrors;
        if (mirrors == null) {
            return;
        }

        Set<BlockPos> affected = mirrors.refresh();
        if (affected.isEmpty()) {
            return;
        }

        Set<ServerSubLevel> bodies = new HashSet<>();
        for (BlockPos pos : affected) {
            if (!level.isLoaded(pos)) {
                continue;
            }

            if (SableCompanion.INSTANCE.getContaining(level, pos) instanceof ServerSubLevel body) {
                bodies.add(body);
            }
            int y = pos.getY();
            LevelChunk chunk = level.getChunkAt(pos);
            LevelChunkSection section = chunk.getSection(level.getSectionIndex(y));
            BlockState state = level.getBlockState(pos);
            handleBlockChange(SectionPos.of(pos), section, pos.getX() & 15, y & 15, pos.getZ() & 15, state, state);
        }
        for (ServerSubLevel body : bodies) {
            AmethystMirrorRapierAccess.refreshBody(this, body);
        }
    }

    @Inject(method = "dispose", at = @At("HEAD"))
    private void ccb$dispose(CallbackInfo callback) {
        AmethystMirrorCollisionWorld mirrors = ccb$mirrors;
        if (mirrors == null) {
            return;
        }

        mirrors.close();
        ccb$mirrors = null;
    }

    @WrapOperation(method = "onStatsChanged", at = @At(value = "INVOKE", target = "Ldev/ryanhcode/sable/physics/impl/rapier/Rapier3D;setLocalBounds(JIIIIIII)V"))
    private void ccb$onStatsChanged(long scene, int body, int minX, int minY, int minZ, int maxX, int maxY, int maxZ, Operation<Void> original, ServerSubLevel subLevel) {
        int[] bounds = {minX, minY, minZ, maxX, maxY, maxZ};
        AmethystMirrorCollisionWorld mirrors = ccb$mirrors;
        if (mirrors != null) {
            mirrors.expandBounds(subLevel, bounds);
        }
        original.call(scene, body, bounds[0], bounds[1], bounds[2], bounds[3], bounds[4], bounds[5]);
    }

    @WrapOperation(method = "handleBlockChange", at = @At(value = "INVOKE", target = "Ldev/ryanhcode/sable/physics/impl/rapier/Rapier3D;changeBlock(JIIII)V"))
    private void ccb$handleBlockChange(long scene, int x, int y, int z, int packed, Operation<Void> original) {
        AmethystMirrorCollisionWorld mirrors = ccb$mirrors;
        if (mirrors != null) {
            packed = mirrors.pack(new BlockPos(x, y, z), packed);
        }
        original.call(scene, x, y, z, packed);
    }

    @WrapOperation(method = "handleChunkSectionAddition", at = @At(value = "INVOKE", target = "Ldev/ryanhcode/sable/physics/impl/rapier/Rapier3D;addChunk(JIII[IZI)V"))
    private void ccb$handleChunkSectionAddition(long scene, int x, int y, int z, int[] data, boolean global, int body, Operation<Void> original) {
        AmethystMirrorCollisionWorld mirrors = ccb$mirrors;
        if (mirrors != null) {
            mirrors.packSection(x, y, z, data);
        }
        original.call(scene, x, y, z, data, global, body);
    }
}
