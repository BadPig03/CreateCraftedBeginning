package net.ty.createcraftedbeginning.api.cannonhandlers;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.resources.ResourceLocation;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.canister.GasConsumptionMath;
import net.ty.createcraftedbeginning.api.cannonhandlers.visual.AirtightCannonVisualHandler;
import net.ty.createcraftedbeginning.api.cannonhandlers.visual.AirtightCannonVisualHandlers;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.pressure.GameplayPressureHandlerRegistry;
import net.ty.createcraftedbeginning.api.gas.pressure.GameplayPressureProfile;
import net.ty.createcraftedbeginning.api.gas.pressure.GameplayPressureProfiles;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirtightCannonHandlers {
    private static final GameplayPressureHandlerRegistry<AirtightCannonHandler> HANDLERS = GameplayPressureHandlerRegistry.create();

    private AirtightCannonHandlers() {
    }

    /**
     * Selects the {@link GameplayPressureProfiles#NORMAL} handler for an equipped cannon. The shot context
     * still carries the source pressure. Use {@link #resolve(Gas, long)} for a pressure-dependent lookup.
     */
    public static AirtightCannonHandler resolveForEquipment(Gas gasType) {
        return resolve(gasType, GameplayPressureProfiles.NORMAL);
    }

    public static AirtightCannonHandler resolve(GasStack gasStack, long sourcePressurePa) {
        return resolve(gasStack.getGasType(), GameplayPressureProfiles.resolve(sourcePressurePa));
    }

    public static AirtightCannonHandler resolve(GasStack gasStack, GameplayPressureProfile profile) {
        return resolve(gasStack.getGasType(), profile);
    }

    public static AirtightCannonHandler resolve(Gas gasType, long sourcePressurePa) {
        return resolve(gasType, GameplayPressureProfiles.resolve(sourcePressurePa));
    }

    /**
     * Looks up this gas at the requested profile, then at successively lower profiles.
     * Returns {@link DefaultCannonHandler#INSTANCE} for empty gas or when no matching handler is found.
     *
     * @throws IllegalArgumentException if the gas is non-empty and the profile is not registered
     */
    public static AirtightCannonHandler resolve(Gas gasType, GameplayPressureProfile profile) {
        if (gasType.isEmpty()) {
            return DefaultCannonHandler.INSTANCE;
        }

        AirtightCannonHandler cannonHandler = HANDLERS.get(gasType, profile);
        if (cannonHandler == null) {
            return DefaultCannonHandler.INSTANCE;
        }

        return cannonHandler;
    }

    /**
     * Registers gameplay behavior for one gas and profile. A duplicate gameplay registration logs an error
     * and leaves the existing handler in place. If the new handler also implements {@link AirtightCannonVisualHandler},
     * a successful gameplay registration also registers it for visuals unless that entry is already taken.
     */
    public static void register(ResourceLocation location, GameplayPressureProfile profile, AirtightCannonHandler handler) {
        Gas gasType = Gas.findById(location);
        if (gasType.isEmpty()) {
            CCBAPI.LOGGER.error("Failed to register airtight cannon handler: gas '{}' does not exist.", location);
            return;
        }

        if (HANDLERS.containsExact(gasType, profile)) {
            CCBAPI.LOGGER.error("Failed to register airtight cannon handler for gas '{}' and gameplay pressure profile '{}': a handler is already registered.", location, profile.id());
            return;
        }

        double consumptionMultiplier = handler.getGasConsumptionMultiplier();
        if (!GasConsumptionMath.isNonNegativeFinite(consumptionMultiplier)) {
            CCBAPI.LOGGER.error("Failed to register airtight cannon handler for gas '{}': consumption multiplier must be finite and non-negative, got {}.", location, consumptionMultiplier);
            return;
        }

        if (handler instanceof AirtightCannonVisualHandler visualHandler) {
            float rotationSpeed = visualHandler.getRotationSpeed();
            if (!GasConsumptionMath.isFinite(rotationSpeed)) {
                CCBAPI.LOGGER.error("Failed to register airtight cannon handler for gas '{}': rotation speed must be finite, got {}.", location, rotationSpeed);
                return;
            }
        }

        HANDLERS.register(gasType, profile, handler);
        if (!(handler instanceof AirtightCannonVisualHandler visualHandler)) {
            return;
        }

        AirtightCannonVisualHandlers.register(location, profile, visualHandler);
    }

    /**
     * Changes the consumption multiplier of an exact gameplay registration. Neither a lower-profile fallback
     * nor the separate visual registration is modified.
     *
     * @throws IllegalArgumentException if the gas is unknown or empty, or the profile is not registered
     * @throws IllegalStateException if the gas has no gameplay registration at the specified profile
     */
    public static void modify(ResourceLocation location, GameplayPressureProfile profile, AirtightCannonHandlerPatch patch) {
        Gas gasType = Gas.findById(location);
        if (gasType.isEmpty()) {
            throw new IllegalArgumentException("Gas '" + location + "' does not exist.");
        }

        AirtightCannonHandler original = HANDLERS.findExact(gasType, profile);
        if (original == null) {
            throw new IllegalStateException("No airtight cannon handler is registered for gas '" + location + "' and gameplay pressure profile '" + profile.id() + "'.");
        }

        AirtightCannonHandler modified = patch.applyTo(original);
        HANDLERS.replaceExact(gasType, profile, modified);
    }
}
