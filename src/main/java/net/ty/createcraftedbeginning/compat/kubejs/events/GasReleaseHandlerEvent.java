package net.ty.createcraftedbeginning.compat.kubejs.events;

import dev.latvian.mods.kubejs.event.KubeEvent;
import dev.latvian.mods.rhino.Context;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.resources.ResourceLocation;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseContext;
import net.ty.createcraftedbeginning.compat.kubejs.KubeJSHandlerAdapters;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasReleaseHandlerEvent implements KubeEvent {
    public void add(Context context, ResourceLocation gasId, @Nullable Object settings) {
        try {
            KubeJSHandlerAdapters.registerGasRelease(context, gasId, settings);
        }
        catch (IllegalArgumentException | IllegalStateException failure) {
            CCBAPI.LOGGER.error("Failed to register configured gas release handler for gas '{}': {}", gasId, failure.getMessage());
        }
    }

    @FunctionalInterface
    public interface ReleaseHandler {
        void apply(GasReleaseContext context);
    }
}
