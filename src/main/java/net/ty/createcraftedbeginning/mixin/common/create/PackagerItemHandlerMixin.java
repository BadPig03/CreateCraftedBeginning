package net.ty.createcraftedbeginning.mixin.common.create;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Cancellable;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import com.simibubi.create.content.logistics.packager.PackagerItemHandler;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
import net.ty.createcraftedbeginning.content.airtights.balloon.GasPackageCargo;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.GasPackageMachineBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = PackagerItemHandler.class, remap = false)
public abstract class PackagerItemHandlerMixin {
    @SuppressWarnings("MethodMayBeStatic")
    @WrapOperation(method = "insertItem", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/logistics/packager/PackagerBlockEntity;unwrapBox(Lnet/minecraft/world/item/ItemStack;Z)Z"))
    private boolean ccb$insertItem$keepRejectedPackage(PackagerBlockEntity machine, ItemStack stack, boolean simulate, Operation<Boolean> original, @Cancellable CallbackInfoReturnable<ItemStack> callback) {
        boolean accepted = original.call(machine, stack, simulate);
        if (!simulate && !accepted && (machine.getBlockState().getBlock() instanceof GasPackageMachineBlock || GasPackageCargo.containsGas(stack))) {
            callback.setReturnValue(stack);
        }
        return accepted;
    }
}
