package net.ty.createcraftedbeginning.mixin.common.create;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlockEntity;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.ty.createcraftedbeginning.content.airtights.gasfactorygauge.GasFactoryGaugeBehaviour;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = FactoryPanelBehaviour.class, remap = false)
public abstract class FactoryPanelBehaviourMixin {
    @SuppressWarnings("DataFlowIssue")
    @Inject(method = "tryRestock", at = @At("HEAD"), cancellable = true)
    private void ccb$tryRestock(CallbackInfo callback) {
        FactoryPanelBehaviour behaviour = (FactoryPanelBehaviour) (Object) this;
        if (!(behaviour instanceof GasFactoryGaugeBehaviour gasBehaviour)) {
            return;
        }

        gasBehaviour.performGasRestock();
        callback.cancel();
    }

    @SuppressWarnings("ConstantValue")
    @WrapOperation(method = {"tickStorageMonitor", "tickRequests", "getUnloadedLinks", "getRelevantSummary", "getPromised", "writeSafe", "write", "addConnection"}, at = @At(value = "FIELD", target = "Lcom/simibubi/create/content/logistics/factoryBoard/FactoryPanelBlockEntity;restocker:Z"))
    private boolean ccb$getRelevantSummary$slotMode(FactoryPanelBlockEntity host, Operation<Boolean> original) {
        if ((Object) this instanceof GasFactoryGaugeBehaviour gas) {
            return gas.isGasRestocker();
        }

        return original.call(host);
    }

    @SuppressWarnings("ConstantValue")
    @WrapOperation(method = {"getUnloadedLinks", "getRelevantSummary", "getFrogAddress"}, at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/logistics/factoryBoard/FactoryPanelBlockEntity;getRestockedPackager()Lcom/simibubi/create/content/logistics/packager/PackagerBlockEntity;"))
    private @Nullable PackagerBlockEntity ccb$getRelevantSummary$packager(FactoryPanelBlockEntity host, Operation<PackagerBlockEntity> original) {
        if ((Object) this instanceof GasFactoryGaugeBehaviour gas) {
            return gas.getGasPackager();
        }

        return original.call(host);
    }

    @SuppressWarnings("ConstantValue")
    @ModifyExpressionValue(method = "read", slice = @Slice(from = @At(value = "CONSTANT", args = "stringValue=Restocker")), at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/CompoundTag;getBoolean(Ljava/lang/String;)Z"), require = 1, allow = 1)
    private boolean ccb$read$hasSavedPromises(boolean hostRestocker, CompoundTag data) {
        if ((Object) this instanceof GasFactoryGaugeBehaviour gas) {
            return data.getCompound(gas.slot.getSerializedName()).contains("Promises", Tag.TAG_COMPOUND);
        }

        return hostRestocker;
    }
}
