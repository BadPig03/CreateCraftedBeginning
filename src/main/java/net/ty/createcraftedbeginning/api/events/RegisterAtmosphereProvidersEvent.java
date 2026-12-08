package net.ty.createcraftedbeginning.api.events;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.Event;
import net.neoforged.fml.event.IModBusEvent;
import net.ty.createcraftedbeginning.api.atmosphere.AtmosphereProvider;
import net.ty.createcraftedbeginning.api.atmosphere.AtmosphereProviderRegistry;

import javax.annotation.ParametersAreNonnullByDefault;

/**
 * Register atmosphere providers directly in the synchronous callback on your mod event bus during common setup.
 * Built-in providers are already registered, and {@link RegisterAirtightHandlersEvent} has finished.
 * See {@link AtmosphereProviderRegistry} for provider priorities and lookup order.
 */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class RegisterAtmosphereProvidersEvent extends Event implements IModBusEvent {
    public void register(ResourceLocation id, AtmosphereProvider provider) {
        AtmosphereProviderRegistry.register(id, provider);
    }

    public void register(ResourceLocation id, int priority, AtmosphereProvider provider) {
        AtmosphereProviderRegistry.register(id, priority, provider);
    }
}
