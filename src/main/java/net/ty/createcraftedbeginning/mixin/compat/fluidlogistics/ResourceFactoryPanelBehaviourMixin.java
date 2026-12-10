package net.ty.createcraftedbeginning.mixin.compat.fluidlogistics;

import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.resources.ResourceLocation;
import net.ty.createcraftedbeginning.compat.fluidlogistics.FluidLogisticsGaugeCompat;
import net.ty.createcraftedbeginning.content.airtights.gasfactorygauge.GasGaugeSlots;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Pseudo
@Mixin(targets = "com.yision.fluidlogistics.content.logistics.factoryGauge.ResourceFactoryPanelBehaviour", remap = false)
public abstract class ResourceFactoryPanelBehaviourMixin {
    @SuppressWarnings("DataFlowIssue")
    @Inject(method = "setGaugeTypeId", at = @At("TAIL"))
    private void ccb$setGaugeTypeId(ResourceLocation type, CallbackInfo callback) {
        FactoryPanelBehaviour panel = (FactoryPanelBehaviour) (Object) this;
        if (!FluidLogisticsGaugeCompat.GAUGE_ID.equals(type) || !panel.isActive()) {
            return;
        }

        GasGaugeSlots.adoptPlacedSlot(panel);
    }
}
