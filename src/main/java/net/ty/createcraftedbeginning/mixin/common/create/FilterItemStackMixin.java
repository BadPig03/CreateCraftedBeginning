package net.ty.createcraftedbeginning.mixin.common.create;

import com.simibubi.create.content.logistics.filter.FilterItemStack;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.ty.createcraftedbeginning.content.fluids.testpaper.FluidSamples;
import net.ty.createcraftedbeginning.registry.CCBItems;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = FilterItemStack.class, remap = false)
public abstract class FilterItemStackMixin {
    @Shadow
    private FluidStack filterFluidStack;

    @Shadow
    public abstract ItemStack item();

    @Inject(method = "resolveFluid", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/fluids/transfer/GenericItemEmptying;canItemBeEmptied(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;)Z"), cancellable = true)
    private void ccb$resolveFluid(Level level, CallbackInfo callback) {
        ItemStack filter = item();
        if (!filter.is(CCBItems.TEST_PAPER)) {
            return;
        }

        filterFluidStack = FluidSamples.copySample(filter);
        callback.cancel();
    }
}
