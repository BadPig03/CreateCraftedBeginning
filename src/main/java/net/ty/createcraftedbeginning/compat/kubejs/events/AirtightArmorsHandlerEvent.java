package net.ty.createcraftedbeginning.compat.kubejs.events;

import dev.latvian.mods.kubejs.event.KubeEvent;
import dev.latvian.mods.rhino.Context;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.compat.kubejs.KubeJSHandlerAdapters;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirtightArmorsHandlerEvent implements KubeEvent {
    public void add(Context context, ResourceLocation gasId, @Nullable Object settings) {
        try {
            KubeJSHandlerAdapters.registerArmors(context, gasId, settings);
        }
        catch (IllegalArgumentException | IllegalStateException failure) {
            CCBAPI.LOGGER.error("Failed to register airtight armor handler for gas '{}': {}", gasId, failure.getMessage());
        }
    }

    public void modify(Context context, ResourceLocation gasId, @Nullable Object changes) {
        try {
            KubeJSHandlerAdapters.modifyArmors(context, gasId, changes);
        }
        catch (IllegalArgumentException | IllegalStateException failure) {
            CCBAPI.LOGGER.error("Failed to modify airtight armor handler for gas '{}': {}", gasId, failure.getMessage());
        }
    }

    @FunctionalInterface
    public interface ArmorsHandler {
        boolean apply(MobEffectInstance effectInstance);
    }
}
