package net.ty.createcraftedbeginning.mixin.compat.fluidlogistics;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.content.airtights.balloon.GasPackageCargo;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Pseudo
@Mixin(targets = "com.yision.fluidlogistics.content.logistics.fluidPackager.repackager.FluidRepackagerBlockEntity", remap = false)
public abstract class FluidRepackagerBlockEntityMixin {
    @SuppressWarnings("MethodMayBeStatic")
    @Inject(method = "deliverSinglePackage", at = @At("HEAD"), cancellable = true, require = 0)
    private void ccb$deliverSinglePackage(ItemStack box, BlockPos pos, BlockState state, @Nullable BlockEntity target, Direction facing, CallbackInfoReturnable<Boolean> callback) {
        if (!GasPackageCargo.containsGas(box)) {
            return;
        }

        callback.setReturnValue(false);
    }
}
