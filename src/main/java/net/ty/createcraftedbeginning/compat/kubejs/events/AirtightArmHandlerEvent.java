package net.ty.createcraftedbeginning.compat.kubejs.events;

import dev.latvian.mods.kubejs.event.KubeEvent;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.resources.ResourceLocation;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.armhandlers.AirtightArmHandlers;
import net.ty.createcraftedbeginning.api.gas.pressure.GameplayPressureProfiles;
import net.ty.createcraftedbeginning.compat.kubejs.KubeJSToolHandlerPatches;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirtightArmHandlerEvent implements KubeEvent {
    public void add(ResourceLocation gasId, @Nullable Object settings) {
        AirtightArmHandlers.register(gasId, GameplayPressureProfiles.NORMAL, KubeJSToolHandlerPatches.readArmSettings(settings));
    }

    public void modify(ResourceLocation gasId, @Nullable Object changes) {
        try {
            AirtightArmHandlers.modify(gasId, GameplayPressureProfiles.NORMAL, KubeJSToolHandlerPatches.readArm(changes));
        }
        catch (IllegalArgumentException | IllegalStateException failure) {
            CCBAPI.LOGGER.error("Failed to modify airtight arm handler for gas '{}': {}", gasId, failure.getMessage());
        }
    }
}
