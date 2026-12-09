package net.ty.createcraftedbeginning.mixin.common.create;

import com.simibubi.create.content.logistics.packager.IdentifiedInventory;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
import net.ty.createcraftedbeginning.content.airtights.balloon.GasPackageCargo;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.GasInventorySource;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = PackagerBlockEntity.class, remap = false)
public abstract class PackagerBlockEntityMixin {
    @SuppressWarnings({"DataFlowIssue", "ConstantValue"})
    @Inject(method = "isTargetingSameInventory", at = @At("HEAD"), cancellable = true)
    private void ccb$checkInventoryDimension(@Nullable IdentifiedInventory inventory, CallbackInfoReturnable<Boolean> callback) {
        if (inventory != null && inventory.identifier() instanceof GasInventorySource source && !source.isIn(((PackagerBlockEntity) (Object) this).getLevel())) {
            callback.setReturnValue(false);
        }
    }

    @SuppressWarnings("MethodMayBeStatic")
    @Inject(method = "unwrapBox", at = @At("HEAD"), cancellable = true)
    private void ccb$unwrapBox(ItemStack box, boolean simulate, CallbackInfoReturnable<Boolean> callback) {
        if (!GasPackageCargo.containsGas(box)) {
            return;
        }

        callback.setReturnValue(false);
    }
}
