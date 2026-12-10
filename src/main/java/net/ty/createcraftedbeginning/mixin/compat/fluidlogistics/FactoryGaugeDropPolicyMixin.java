package net.ty.createcraftedbeginning.mixin.compat.fluidlogistics;

import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
import net.ty.createcraftedbeginning.content.airtights.gasfactorygauge.GasFactoryGaugeBehaviour;
import net.ty.createcraftedbeginning.registry.CCBItems;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Pseudo
@Mixin(targets = "com.yision.fluidlogistics.content.logistics.factoryGauge.FactoryGaugeDropPolicy", remap = false)
public abstract class FactoryGaugeDropPolicyMixin {
    @Inject(method = "stackFor", at = @At("HEAD"), cancellable = true)
    private static void ccb$stackFor(FactoryPanelBehaviour panel, CallbackInfoReturnable<ItemStack> callback) {
        if (!(panel instanceof GasFactoryGaugeBehaviour)) {
            return;
        }

        callback.setReturnValue(CCBItems.GAS_FACTORY_GAUGE.asStack());
    }
}
