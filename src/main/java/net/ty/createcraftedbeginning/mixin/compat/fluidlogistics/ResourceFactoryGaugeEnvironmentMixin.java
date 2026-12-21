package net.ty.createcraftedbeginning.mixin.compat.fluidlogistics;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.logistics.packager.InventorySummary;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import com.simibubi.create.foundation.blockEntity.IMultiBlockEntityContainer.Fluid;
import com.yision.fluidlogistics.content.logistics.factoryGauge.ResourceFactoryPanelBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities.FluidHandler;
import net.ty.createcraftedbeginning.compat.fluidlogistics.FluidLogisticsGaugeCompat;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.gasunpackager.GasUnpackagerBlockEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Pseudo
@Mixin(targets = "com.yision.fluidlogistics.content.logistics.factoryGauge.ResourceFactoryGaugeEnvironment", remap = false)
public abstract class ResourceFactoryGaugeEnvironmentMixin {
    @SuppressWarnings("MethodMayBeStatic")
    @WrapOperation(method = "relevantSummary", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/logistics/packager/PackagerBlockEntity;getAvailableItems()Lcom/simibubi/create/content/logistics/packager/InventorySummary;", ordinal = 0))
    private InventorySummary ccb$relevantSummary(PackagerBlockEntity owner, Operation<InventorySummary> original, @Local(argsOnly = true) ResourceFactoryPanelBehaviour panel) {
        if (owner instanceof GasUnpackagerBlockEntity unpackager && FluidLogisticsGaugeCompat.isFluidGauge(panel)) {
            return unpackager.getRestockSummary(panel);
        }

        return original.call(owner);
    }

    @SuppressWarnings("MethodMayBeStatic")
    @ModifyVariable(method = "captureRestock", at = @At("STORE"), ordinal = 0)
    private @Nullable Object ccb$captureRestock(@Nullable Object identity, ResourceFactoryPanelBehaviour panel, @Local @Nullable PackagerBlockEntity owner) {
        if (!(owner instanceof GasUnpackagerBlockEntity unpackager) || !FluidLogisticsGaugeCompat.isFluidGauge(panel) || panel.getFilter().isEmpty()) {
            return identity;
        }

        BlockEntity target = unpackager.getFluidRestockTarget();
        Level level = unpackager.getLevel();
        if (!(target instanceof Fluid multiblock) || level == null) {
            return target;
        }

        BlockEntity controller = multiblock.getControllerBE();
        if (controller == null || !level.isLoaded(controller.getBlockPos()) || level.getCapability(FluidHandler.BLOCK, controller.getBlockPos(), null) == null) {
            return target;
        }

        return controller;
    }
}
