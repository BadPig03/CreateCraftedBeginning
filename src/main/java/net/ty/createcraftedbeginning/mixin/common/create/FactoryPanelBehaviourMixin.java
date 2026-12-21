package net.ty.createcraftedbeginning.mixin.common.create;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlockEntity;
import com.simibubi.create.content.logistics.packager.InventorySummary;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.ty.createcraftedbeginning.content.airtights.gasfactorygauge.GasFactoryGaugeBehaviour;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.gasunpackager.GasUnpackagerBlockEntity;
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

    @SuppressWarnings("DataFlowIssue")
    @WrapOperation(method = "getUnloadedLinks", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/logistics/factoryBoard/FactoryPanelBlockEntity;getRestockedPackager()Lcom/simibubi/create/content/logistics/packager/PackagerBlockEntity;"))
    private @Nullable PackagerBlockEntity ccb$getUnloadedLinks(FactoryPanelBlockEntity host, Operation<PackagerBlockEntity> original) {
        FactoryPanelBehaviour panel = (FactoryPanelBehaviour) (Object) this;
        PackagerBlockEntity target = panel instanceof GasFactoryGaugeBehaviour gas ? gas.getGasPackager() : original.call(host);
        if (target instanceof GasUnpackagerBlockEntity unpackager && panel.isActive() && !panel.getFilter().isEmpty() && !unpackager.hasRestockInput(panel)) {
            return null;
        }

        return target;
    }

    @SuppressWarnings("DataFlowIssue")
    @WrapOperation(method = "getRelevantSummary", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/logistics/packager/PackagerBlockEntity;getAvailableItems()Lcom/simibubi/create/content/logistics/packager/InventorySummary;"))
    private InventorySummary ccb$getRelevantSummary$input(PackagerBlockEntity packager, Operation<InventorySummary> original) {
        if (packager instanceof GasUnpackagerBlockEntity unpackager) {
            return unpackager.getRestockSummary((FactoryPanelBehaviour) (Object) this);
        }

        return original.call(packager);
    }

    @SuppressWarnings("ConstantValue")
    @WrapOperation(method = {"getRelevantSummary", "getFrogAddress"}, at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/logistics/factoryBoard/FactoryPanelBlockEntity;getRestockedPackager()Lcom/simibubi/create/content/logistics/packager/PackagerBlockEntity;"))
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
