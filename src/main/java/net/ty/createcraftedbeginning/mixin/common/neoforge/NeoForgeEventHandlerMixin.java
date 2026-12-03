package net.ty.createcraftedbeginning.mixin.common.neoforge;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.neoforge.common.NeoForgeEventHandler;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.ty.createcraftedbeginning.content.airtights.weatherflares.projectile.WeatherFlareRefund;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@SuppressWarnings("UnstableApiUsage")
@Mixin(value = NeoForgeEventHandler.class, remap = false)
public abstract class NeoForgeEventHandlerMixin {
    @SuppressWarnings("MethodMayBeStatic")
    @Inject(method = "onEntityJoinWorld", at = @At("HEAD"), cancellable = true)
    private void ccb$onEntityJoinWorld(EntityJoinLevelEvent event, CallbackInfo callback) {
        if (!(event.getEntity() instanceof ItemEntity drop) || !WeatherFlareRefund.isResolvedDrop(drop)) {
            return;
        }

        callback.cancel();
    }
}
