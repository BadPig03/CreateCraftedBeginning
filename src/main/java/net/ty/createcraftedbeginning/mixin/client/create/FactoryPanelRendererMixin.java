package net.ty.createcraftedbeginning.mixin.client.create;

import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.client.render.CCBPartialModels;
import net.ty.createcraftedbeginning.content.airtights.gasfactorygauge.GasFactoryGaugeBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = FactoryPanelRenderer.class, remap = false)
public abstract class FactoryPanelRendererMixin {
    @ModifyVariable(method = "renderBulb", at = @At("STORE"), ordinal = 0)
    private static PartialModel ccb$renderBulb(PartialModel original, @Local(argsOnly = true) FactoryPanelBehaviour panel) {
        if (!(panel instanceof GasFactoryGaugeBehaviour)) {
            return original;
        }

        if (panel.redstonePowered || panel.isMissingAddress()) {
            return CCBPartialModels.GAS_FACTORY_GAUGE_BULB_RED;
        }

        return CCBPartialModels.GAS_FACTORY_GAUGE_BULB_LIGHT;
    }
}
