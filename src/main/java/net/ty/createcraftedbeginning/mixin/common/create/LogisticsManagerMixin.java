package net.ty.createcraftedbeginning.mixin.common.create;

import com.google.common.collect.Multimap;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.simibubi.create.api.packager.InventoryIdentifier;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import com.simibubi.create.content.logistics.packager.PackagingRequest;
import com.simibubi.create.content.logistics.packagerLink.LogisticsManager;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.GasPackageDispatch;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.GasPackagerBlockEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = LogisticsManager.class, remap = false)
public abstract class LogisticsManagerMixin {
    @Inject(method = "performPackageRequests", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/logistics/packager/PackagerBlockEntity;flashLink()V"))
    private static void ccb$performPackageRequests$begin(CallbackInfo callback, @Local PackagerBlockEntity machine, @Share("gasDispatch") LocalRef<GasPackageDispatch> dispatch) {
        if (machine instanceof GasPackagerBlockEntity gasPackager) {
            dispatch.set(new GasPackageDispatch(gasPackager));
        }
    }

    @Inject(method = "performPackageRequests", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/logistics/packager/PackagerBlockEntity;triggerStockCheck()V"))
    private static void ccb$performPackageRequests$finish(Multimap<PackagerBlockEntity, PackagingRequest> requests, CallbackInfo callback, @Local PackagerBlockEntity machine, @Share("gasDispatch") LocalRef<GasPackageDispatch> dispatch) {
        if (dispatch.get() != null) {
            dispatch.get().finish(requests.get(machine));
            dispatch.set(null);
        }
    }

    @Inject(method = "getInventoryIdentifierFromLink", at = @At(value = "INVOKE_ASSIGN", target = "Lcom/simibubi/create/content/logistics/packagerLink/PackagerLinkBlockEntity;getPackager()Lcom/simibubi/create/content/logistics/packager/PackagerBlockEntity;"), cancellable = true)
    private static void ccb$getInventoryIdentifierFromLink(CallbackInfoReturnable<InventoryIdentifier> callback, @Local @Nullable PackagerBlockEntity packager) {
        if (!(packager instanceof GasPackagerBlockEntity gasPackager)) {
            return;
        }

        callback.setReturnValue(gasPackager.getGasInventoryIdentifier());
    }
}
