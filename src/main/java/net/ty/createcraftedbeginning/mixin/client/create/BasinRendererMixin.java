package net.ty.createcraftedbeginning.mixin.client.create;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinRenderer;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.content.airtights.airtightbasin.AirtightBasinBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = BasinRenderer.class, remap = false)
public abstract class BasinRendererMixin {
    @SuppressWarnings("MethodMayBeStatic")
    @ModifyExpressionValue(method = "renderFluids", at = @At(value = "CONSTANT", args = "floatValue=2000.0"))
    private float ccb$renderFluids(float capacity, @Local(argsOnly = true) BasinBlockEntity basin) {
        return AirtightBasinBlockEntity.getFluidSurfaceCapacity(basin, capacity);
    }
}
