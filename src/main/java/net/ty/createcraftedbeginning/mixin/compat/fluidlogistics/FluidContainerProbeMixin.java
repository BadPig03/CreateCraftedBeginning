package net.ty.createcraftedbeginning.mixin.compat.fluidlogistics;

import com.yision.fluidlogistics.api.packager.PackageResourceTypes;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
import net.ty.createcraftedbeginning.content.fluids.testpaper.FluidSamples;
import net.ty.createcraftedbeginning.registry.CCBItems;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Pseudo
@Mixin(targets = "com.yision.fluidlogistics.content.logistics.factoryGauge.builtin.FluidContainerProbe", remap = false)
public abstract class FluidContainerProbeMixin {
    @SuppressWarnings("MethodMayBeStatic")
    @ModifyVariable(method = "resolve", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private @Nullable ItemStack ccb$resolve(@Nullable ItemStack candidate) {
        if (candidate == null || !candidate.is(CCBItems.TEST_PAPER)) {
            return candidate;
        }

        return PackageResourceTypes.createFluidKey(FluidSamples.copySample(candidate));
    }
}
