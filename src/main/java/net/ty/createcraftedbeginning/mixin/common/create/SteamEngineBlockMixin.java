package net.ty.createcraftedbeginning.mixin.common.create;

import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlock;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.content.airtights.airtighttank.AirtightTankBlock;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = SteamEngineBlock.class, remap = false)
public abstract class SteamEngineBlockMixin {
    @SuppressWarnings("MethodMayBeStatic")
    @Inject(method = "getStateForPlacement", at = @At("HEAD"), cancellable = true)
    private void ccb$getStateForPlacement(BlockPlaceContext context, CallbackInfoReturnable<BlockState> callback) {
        BlockPos support = context.getClickedPos().relative(context.getClickedFace().getOpposite());
        if (!(context.getLevel().getBlockState(support).getBlock() instanceof AirtightTankBlock)) {
            return;
        }

        callback.setReturnValue(CCBBlocks.TANK_STEAM_ENGINE.get().getStateForPlacement(context));
    }
}
