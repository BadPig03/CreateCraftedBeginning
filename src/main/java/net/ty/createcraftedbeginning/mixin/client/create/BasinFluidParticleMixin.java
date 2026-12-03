package net.ty.createcraftedbeginning.mixin.client.create;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.fluids.particle.BasinFluidParticle;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightbasin.AirtightBasinBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = BasinFluidParticle.class, remap = false)
public abstract class BasinFluidParticleMixin {
    @SuppressWarnings("MethodMayBeStatic")
    @ModifyExpressionValue(method = "tick", at = @At(value = "CONSTANT", args = "floatValue=2000.0"))
    private float ccb$tick(float capacity, @Local BlockEntity basin) {
        return AirtightBasinBlockEntity.getFluidSurfaceCapacity(basin, capacity);
    }
}
